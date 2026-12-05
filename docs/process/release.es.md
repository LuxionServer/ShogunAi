# Proceso de release

Cómo se corta y publica una nueva versión del instalador de escritorio (`.dmg`/`.msi`/`.deb`).

## Flujo

```mermaid
graph LR
    A["Crear rama release/X.X.X"] --> B["Push a release/X.X.X"]
    B --> C["Tests + Release candidate"]
    C --> D["PR release/X.X.X → main + ensayo"]
    D --> E["Merge"]
    E --> F["Release: tests + build + smoke test + tag + publish"]
```

1. **Crear la rama** `release/X.X.X` (donde `X.X.X` es la versión a publicar) desde `develop`, escribir la feature principal de la release en `.github/release-title` (ver [Título de la release](#titulo-de-la-release)) y sus notas en `.github/release-notes/X.X.X.md` y `X.X.X.es.md` (ver [Notas de la release](#notas-de-la-release)).
2. **Validar** — cada push a `release/**` dispara dos workflows, que sirven para iterar y corregir antes de abrir la PR:
      - `Tests` (`.github/workflows/tests.yml`), que corre `./gradlew test` y, en macOS, `./gradlew koverVerify`. Cuando falla `koverVerify`, el run sube los informes XML y HTML de Kover de todos los módulos como el artefacto `kover-reports-macos-latest` (se guarda 14 días), para encontrar las líneas sin cubrir. El mismo workflow corre también en cada pull request hacia `develop` o una rama `epic/**` y en cada push a `develop`, así que las regresiones se detectan antes de llegar a una rama de release.
      - `Release candidate` (`.github/workflows/release-candidate.yml`), que compila los instaladores de la versión del nombre de la rama y les pasa el [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada). Nunca crea un tag, una release ni un manifiesto de paquete. También se puede lanzar a mano desde la pestaña Actions en cualquier rama, indicando la versión a empaquetar.
3. **Abrir la PR** de `release/X.X.X` a `main` y revisarla como cualquier otra. Mientras está abierta, hacer el [ensayo en una cuenta limpia](clean-account-rehearsal.md) con el `.dmg` compilado desde la rama: el artefacto `installer-macos-latest` (Apple Silicon) o `installer-macos-26-intel` de su último run de `Release candidate`, firmado y notarizado como el publicado.
4. **Mergear** — al mergearse una PR cuya rama de origen matchea `release/*`, el workflow `Release` (`.github/workflows/release.yml`):
      1. valida la versión tomada del nombre de la rama (o del tag): debe ser `X.Y.Z` solo con dígitos; si no, el run falla antes de compilar nada,
      2. ejecuta la suite completa de tests sobre el commit de la release en Linux, macOS y Windows (`.github/workflows/test-suite.yml`, el mismo que usa `Tests`). Nada más corre hasta que pasa,
      3. compila los instaladores en macOS Apple Silicon, macOS Intel, Windows y Linux (`packageReleaseDmg`/`Msi`/`Deb`) pasando esa versión, con un token de solo lectura, y en paralelo, una vez en Linux, la herramienta de línea de comandos independiente (`:cli:distZip`, ver [Línea de comandos](../architecture/cli.md)), todo en `.github/workflows/package.yml`, el mismo que usa `Release candidate`. Los instaladores de macOS los compila `.github/workflows/macos-installer.yml`, que firma la app con el certificado Developer ID, renombra cada `.dmg` `Taxilane-X.X.X-<arch>.dmg` (`arm64`/`x64`, tomado de la arquitectura del propio runner), lo firma, lo notariza con Apple, le grapa el ticket y lo comprueba con Gatekeeper (ver [Firma y notarización en macOS](#firma-y-notarizacion-en-macos)). Cada instalador y `taxilane-X.X.X.zip` se guardan como artefactos del workflow,
      4. pasa el [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada) a cada instalador (`.github/workflows/smoke-test.yml`). Todavía no existe nada público, y nada más corre hasta que pasa en todos los sistemas operativos,
      5. crea y pushea el tag `vX.X.X` sobre el commit de merge (la versión sale del nombre de la rama, no hay que escribirla dos veces) y crea el GitHub Release en modo **draft** con las notas de la release como cuerpo (ver [Notas de la release](#notas-de-la-release)) y el título `vX.X.X — <feature>` (la feature se lee de `.github/release-title`, ver [Título de la release](#titulo-de-la-release)); una sola vez,
      6. un job que solo tiene los permisos para firmar atestaciones (no hace checkout del repositorio ni ejecuta la build) genera una atestación de procedencia de build firmada para cada instalador y el zip (`actions/attest`). La release no se publica hasta que existen todas,
      7. con todas las atestaciones creadas, el único job con permiso de escritura en el repositorio genera `SHA256SUMS` con el checksum de cada asset, lo sube todo al draft y publica la release (saca el draft),
      8. regenera el Cask de Homebrew a partir de `.github/homebrew/taxilane.rb` con `.github/homebrew/render-cask.sh`, el mismo renderizado que instaló el smoke test, con la nueva versión y los checksums de los `.dmg` leídos de `SHA256SUMS`, y lo pushea al tap `CiroFeliu/homebrew-taxilane`. El Cask instala la app y enlaza su lanzador como el comando `taxilane`,
      9. regenera `bucket/taxilane.json` en el bucket `CiroFeliu/scoop-taxilane` a partir de `.github/scoop/taxilane.json` con `.github/scoop/render-manifest.sh`, el mismo renderizado que instaló el smoke test, con la nueva versión y el checksum del `.msi` leído de `SHA256SUMS`, y lo pushea,
      10. abre un pull request a `microsoft/winget-pkgs` que actualiza `CiroFeliu.Taxilane` al nuevo `.msi` (acción `winget-releaser`). Mientras el paquete aún no está en `winget-pkgs`, el job deja un aviso y se lo salta en vez de fallar.

Los pasos 8, 9 y 10 se ejecutan en paralelo y son independientes: si uno falla, la release sigue publicada y los demás se ejecutan igualmente.

Todo el flujo desde el paso 4 ocurre en un único run de CI, sin intervención manual. La release se crea en draft y recién se publica al final porque una release ya publicada es inmutable para GitHub (rechaza nuevos assets) y porque escribir las notas una sola vez evita que se dupliquen si cada build del matrix las escribiera por su cuenta.

## Smoke test de la app empaquetada

La suite de tests ejecuta el código desde Gradle en una máquina configurada como la del desarrollador; el smoke test comprueba en cambio lo que descarga un usuario, instalado en un runner recién creado y arrancado como lo arranca el escritorio. Cada sistema operativo tiene su propio job y su script en `.github/smoke/`:

| Runner | Instala | Arranca la app | Después comprueba |
|---|---|---|---|
| macOS Apple Silicon e Intel | el `.dmg` en `/Applications` | con `open`, así que recibe el `PATH` mínimo del Dock | `taxilane` enlazado en el `bin` de Homebrew, los hooks instalados, el tour arrancado, y luego `taxilane new` desde una shell de login |
| Windows | el `.msi`, en silencio | con el `PATH` que una sesión nueva lee del registro | `taxilane.cmd` instalado y su carpeta añadida al `PATH` del usuario, los hooks instalados, y luego `taxilane new` con `taxilane.cmd` desde una sesión nueva |
| Linux | el `.deb`, en un runner sin la carpeta de menús del sistema `/etc/xdg/menus`, como en un servidor | como un usuario nuevo sin `~/.local/bin`, dos veces | el paquete instalado del todo; primero `taxilane` instalado en `~/.local/bin` pero fuera del `PATH`; tras reiniciar, disponible y con los hooks instalados; luego `taxilane new` desde una shell de login; después el paquete desinstalado, e instalado y desinstalado otra vez con las carpetas de menús que tiene un escritorio, añadiendo y quitando su entrada del menú de aplicaciones |

La app hace el trabajo en su modo smoke test: arrancada con `TAXILANE_SMOKE_TEST_REPORT=<fichero>`, no abre ninguna ventana y, con los mismos objetos que usan sus botones, instala el comando y los hooks de Claude Code, recorre el inicio del tour guiado y lo termina, añade el repositorio de ejemplo (`TAXILANE_SMOKE_TEST_REPOSITORY`) como proyecto con sus ficheros locales (`TAXILANE_SMOKE_TEST_LOCAL_FILES`), crea un worktree y comprueba los ficheros copiados. Escribe un informe JSON con cada paso y termina con un código distinto de cero si algún paso falló. Después, cada script compara el informe con lo que su máquina debería mostrar y comprueba los ficheros que copió `taxilane new` (un `.env.local` listado en el proyecto y un `config/local.json` declarado en el `.taxilane.json` del repositorio).

Otros dos jobs instalan los manifiestos de los gestores de paquetes que la release va a publicar, renderizados por los mismos scripts a partir de los instaladores recién compilados, antes de publicar nada:

| Runner | Instala | Y comprueba |
|---|---|---|
| macOS Apple Silicon e Intel | el Cask de Homebrew, desde un tap local, con `brew install --cask` | que el Cask descarga el `.dmg` que la release publica para esa arquitectura, con su checksum; la app en `/Applications`; `taxilane --version` desde una shell de login; que `brew uninstall --cask` quita la app y el enlace `taxilane` |
| Windows | el manifiesto de Scoop, con `scoop install` desde el fichero local, tras instalar Scoop | que el manifiesto descarga el `.msi` que la release publica, con su checksum; el acceso directo del menú Inicio; `taxilane --version` desde una sesión nueva sin Java en el `PATH`; que `scoop uninstall` quita la app, el comando y el acceso directo |

Las URLs de descarga de la release aún no existen, así que cada script copia el instalador compilado en la caché de descargas del gestor de paquetes, donde este busca esa URL (`brew --cache --cask`, el `cache_path` de Scoop), y el gestor comprueba su checksum como haría con una descarga. winget no tiene smoke test: su manifiesto se genera a partir de la release publicada, e instala el mismo `.msi`.

Un fallo hace fallar su job con el paso o el fichero que falló. Cada job sube un artefacto `smoke-test-<runner>` (`smoke-test-homebrew-<runner>` y `smoke-test-scoop` para los manifiestos) con el informe, el log de la app y el del instalador o del gestor de paquetes, para diagnosticarlo. En el workflow `Release`, un fallo significa que no hay tag, ni release, ni atestación, ni manifiesto actualizado: se corrige en una nueva rama `release/` (o en la misma, antes de mergear) y se vuelve a lanzar la release.

Para probar el modo smoke test en local sin tocar tus propios ajustes, compila la app (`./gradlew :desktopApp:createReleaseDistributable -PappVersion=1.0.0`), prepara un repositorio con `.github/smoke/prepare-repository.sh <carpeta>` y ejecuta el lanzador con un home aislado: `JAVA_TOOL_OPTIONS=-Duser.home=<carpeta vacía>`, más las tres variables de arriba.

## Título de la release {#titulo-de-la-release}

Cada release lee su título de `.github/release-title`: la primera línea de ese fichero es la feature principal, y el workflow titula la release `vX.X.X — <feature>`. Por ejemplo, si la 0.9.0 trae soporte multirepo, se publica como `v0.9.0 — Multi-repo support`.

Escríbelo al crear la rama de release, en el mismo commit que sube la versión. Si el fichero está vacío o falta, el workflow vuelve al título simple `vX.X.X` y registra un warning, así que un título olvidado nunca bloquea una release — pero siempre merece una entrada en las notas de la release.

## Notas de la release

Cada release tiene unas notas escritas a mano para quien la usa, en inglés y en español, en dos ficheros con el nombre de la versión: `.github/release-notes/X.X.X.md` y `.github/release-notes/X.X.X.es.md`. Escríbelas en la rama de release, en el mismo commit que `.github/release-title`, y revísalas en la pull request de la release. Que lleven el nombre de la versión evita que un olvido republique las notas de la release anterior, y la carpeta guarda el historial de todas las releases.

Los mismos ficheros construyen el [Historial de cambios](../changelog.md) del sitio de documentación, de la release más nueva a la más antigua, en el idioma de quien lo lee (en inglés cuando una release no tiene fichero en español). Se regenera en cada `mkdocs build` y `mkdocs serve` con el hook de `scripts/mkdocs/changelog_hook.py`, así que no hay página que actualizar a mano: `docs/changelog.md` y `docs/changelog.es.md` son generados y Git los ignora. Sus tests se ejecutan con `python3 -m unittest discover -s scripts/mkdocs`.

El workflow `Docs` (`.github/workflows/docs.yml`) ejecuta esos tests y `mkdocs build --strict` en cada pull request que toque `docs/`, `mkdocs.yml`, `requirements-docs.txt`, `scripts/mkdocs/` o `.github/release-notes/`, incluidas las de release, así que un hook roto o un enlace roto hace fallar el check.

Cómo escribirlas:

- Describe qué cambia para quien usa Taxilane, en lenguaje llano: qué puede hacer ahora, qué funciona mejor, qué se ha corregido.
- Sin números de pull request, autores, nombres de ramas, nombres de clases internas ni nombres de cambios de OpenSpec.
- Breves: un encabezado por grupo (por ejemplo «What's new» y «Fixes»), una viñeta por cambio, la feature en negrita seguida de una o dos frases.
- El fichero en español dice lo mismo que el inglés; no es un resumen.
- Solo encabezados (`#` a `###`), viñetas (un nivel de anidamiento), párrafos, `**negrita**`, `` `código` ``, enlaces y URLs `https://` sueltas: la app pinta eso y muestra lo demás como texto plano.

Por ejemplo:

```markdown
## Novedades

- **Notas de la versión dentro de la app.** Pulsa el icono ⓘ del aviso de actualización para leer lo que trae una versión nueva, en tu idioma.

## Correcciones

- Eliminar un worktree en Windows ya no falla con rutas muy largas.
```

### Formato del cuerpo de la release

El workflow construye el cuerpo del GitHub Release con los dos ficheros: las notas en inglés visibles y las españolas en una sección «Español» plegada. Cada idioma va entre comentarios HTML, que GitHub no muestra:

```markdown
<!-- taxilane:notes:en -->

…contenido de X.X.X.md…

<!-- /taxilane:notes:en -->

<details>
<summary>Español</summary>

<!-- taxilane:notes:es -->

…contenido de X.X.X.es.md…

<!-- /taxilane:notes:es -->

</details>
```

La app de escritorio lee cada idioma entre sus marcadores para mostrar las notas en el aviso de actualización (ver [App de escritorio](../guide/desktop-app.md)), así que no cambies los marcadores sin cambiar la app. Las releases publicadas antes de este formato solo tienen las notas que genera GitHub; la app las muestra sin autores, enlaces a pull requests ni la línea «Full Changelog».

Si falta `X.X.X.md`, el workflow publica la release con las notas generadas por GitHub y registra un warning que nombra los ficheros que faltan, así que unas notas olvidadas nunca bloquean una release. Si solo falta `X.X.X.es.md`, el cuerpo lleva solo la sección en inglés y el workflow registra un warning; la app muestra entonces las notas en inglés a quien la use en español.

## Firma y notarización en macOS

Cada `.dmg` de macOS se firma con el certificado Developer ID Application del proyecto bajo el hardened runtime (permisos en `desktopApp/macos/entitlements.plist`), se notariza con `notarytool` usando una clave de API de App Store Connect y se le grapa el ticket, así que Gatekeeper lo abre sin avisos. Si falta un secreto o Apple rechaza la notarización, falla la build de macOS antes de crear ningún tag ni release: nunca se publica un instalador sin firmar. El run de `Release candidate` de una rama de release los compila igual, así que un problema de firma aparece antes del merge. Cuando Apple rechaza un envío, el job muestra el log de la notarización.

La build solo firma cuando recibe una identidad (`-PmacSigningIdentity=<nombre sin el prefijo "Developer ID Application: ">`, y `-PmacSigningKeychain=<ruta>` si el certificado no está en el llavero por defecto). Las builds locales y los tests siguen sin firmar y no necesitan nada.

El workflow lee cinco secretos de Actions:

- `MACOS_CERTIFICATE_P12`: el certificado con su clave privada, exportado desde Acceso a Llaveros como `.p12` y codificado en base64 (`base64 -i <fichero>.p12 | gh secret set MACOS_CERTIFICATE_P12 -R CiroFeliu/Taxilane`).
- `MACOS_CERTIFICATE_PASSWORD`: la contraseña elegida al exportar el `.p12`.
- `MACOS_NOTARY_KEY`: el contenido del fichero `.p8` de la clave de API de equipo de App Store Connect, creada con el rol Developer (`gh secret set MACOS_NOTARY_KEY -R CiroFeliu/Taxilane < AuthKey_<id>.p8`).
- `MACOS_NOTARY_KEY_ID` y `MACOS_NOTARY_ISSUER_ID`: el ID de la clave y el ID del emisor que muestra la página de claves de API de App Store Connect.

La identidad de firma se lee del certificado, así que el repositorio no guarda ningún nombre ni Team ID. Borra el `.p12` y el `.p8` locales en cuanto estén puestos los secretos.

Para comprobar la configuración sin publicar, lanza a mano el workflow `macOS installer` (`gh workflow run macos-installer.yml -R CiroFeliu/Taxilane -f version=X.Y.Z`): sube los dos `.dmg` firmados y notarizados como artefactos del workflow y no toca ninguna release, tag ni gestor de paquetes.

- **Renovar el certificado**: los certificados Developer ID duran cinco años. Antes de que caduque, crea uno nuevo en developer.apple.com a partir de un CSR de Acceso a Llaveros, expórtalo como `.p12` y sustituye `MACOS_CERTIFICATE_P12` y `MACOS_CERTIFICATE_PASSWORD`. Los instaladores ya publicados siguen abriéndose, porque sus firmas llevan sello de tiempo.
- **Rotar la clave de API**: crea una clave de equipo nueva en App Store Connect, sustituye `MACOS_NOTARY_KEY` y `MACOS_NOTARY_KEY_ID`, compruébalo con un run manual y después revoca la clave antigua.

## Gestores de paquetes de Windows

Preparación única por parte del mantenedor, antes de la primera release que ejecute los pasos 8 y 9 (hasta entonces esos jobs fallan sin afectar a la release):

1. Crear el repositorio público `CiroFeliu/scoop-taxilane` con una carpeta `bucket/` y un README con los comandos de instalación.
2. Crear un token fine-grained con `Contents: read and write` solo sobre ese repositorio y guardarlo como secreto `SCOOP_BUCKET_TOKEN`.
3. Enviar a mano la primera versión a winget con `wingetcreate new https://github.com/CiroFeliu/Taxilane/releases/download/v<versión>/Taxilane-<versión>.msi`, con el identificador `CiroFeliu.Taxilane` y `https://taxilane.dev/` como URL del paquete, y esperar a que se fusione (la acción solo puede actualizar un paquete existente; hasta entonces el job de la release se salta winget con un aviso).
4. Crear un token clásico con `public_repo` en la cuenta `CiroFeliu`, dueña del fork de `winget-pkgs` al que sube la acción, y guardarlo como secreto `WINGET_TOKEN`.

El `.msi` declara un código de actualización fijo (`upgradeUuid` en `desktopApp/build.gradle.kts`), así que un `.msi` más nuevo reemplaza la versión instalada; no lo cambies. jpackage elimina `java.exe` del runtime incluido, así que `desktopApp/build.gradle.kts` lo copia de vuelta desde el JDK de la compilación tras `createRuntimeImage`: el comando `taxilane` de Scoop lo ejecuta.

El job de Scoop del [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada) comprueba en cada release candidate que la estructura del `.msi` sigue coincidiendo con el manifiesto, así que una actualización de Compose Desktop o jpackage que la cambie falla ahí.

## Paquete de Linux

Los scripts de mantenimiento del `.deb` de jpackage añaden y quitan la entrada del menú de aplicaciones con `xdg-desktop-menu`, que falla en una máquina sin un `/etc/xdg/menus` escribible (servidores, contenedores mínimos). Compose no deja que la compilación le pase a jpackage sus propios scripts, así que las tareas de empaquetado Debian de `desktopApp/build.gradle.kts` reescriben el `.deb` compilado: cada línea de `xdg-desktop-menu` de `postinst` y `prerm` imprime un aviso en vez de hacer fallar la instalación o la desinstalación. La compilación falla si los scripts de jpackage dejan de tener esas líneas, así que una actualización de jpackage que los cambie no pasa desapercibida. La reescritura necesita `dpkg-deb`, que tienen Debian y Ubuntu.

## Checksums de la release

Cada release incluye un archivo `SHA256SUMS`. Para verificar una descarga: `shasum -a 256 -c SHA256SUMS --ignore-missing`.

## Procedencia de la build

Cada instalador y el zip del CLI tienen una atestación de procedencia de build firmada que los vincula al run del workflow de release y al commit desde el que se compilaron. Para verificar una descarga: `gh attestation verify Taxilane-X.X.X-arm64.dmg --repo CiroFeliu/Taxilane`. Las releases publicadas antes del cambio `release-provenance-strict-warnings` no tienen atestación.

## Acciones fijadas

Las acciones ajenas a `actions/*` y `gradle/*` se referencian por SHA de commit, porque reciben secretos. Dependabot (`.github/dependabot.yml`) propone actualizaciones cada semana.

| Acción | Tag | Commit |
|---|---|---|
| `vedantmgoyal9/winget-releaser` | `v2` | `b7370d4d152efdce803a26cc6ca9eee58cb2ad54` |

## Versión del instalador

`compose.desktop.application.nativeDistributions.packageVersion` (en `desktopApp/build.gradle.kts`) lee la propiedad de Gradle `appVersion`:

```kotlin
packageVersion = (findProperty("appVersion") as String?) ?: "0.0.0"
```

- En CI siempre se pasa `-PappVersion=X.X.X` (extraído del tag o del nombre de la rama `release/X.X.X`), así que el instalador publicado siempre coincide con el tag.
- En builds locales (sin esa propiedad) cae al default `0.0.0`, que es también la versión que muestra la app (`BuildInfo.VERSION`, generado por la tarea `generateBuildInfo`, que se vuelve a ejecutar cada vez que cambia `appVersion`).
- La versión del bundle de macOS se deriva de ella con una única regla, `macBundleVersion` en `desktopApp/build.gradle.kts`: mayor + 1 (`0.9.0` → `1.9.0`, `1.4.0` → `2.4.0`). Siempre es válida para macOS, crece con la versión de la release y nunca colisiona. Los `.dmg` se nombran con la versión de la release, nunca con la del bundle.
- jpackage exige versiones estrictamente numéricas (`MAJOR.MINOR.PATCH`), no acepta sufijos como `-dev`. En macOS además el primer número tiene que ser mayor que cero, así que empaquetar en local (`packageDmg`, `createDistributable`) necesita una versión explícita, p. ej. `./gradlew :desktopApp:packageDmg -PappVersion=1.0.0`; `./gradlew :desktopApp:run` funciona con el default.

## Runbook del día de la release 1.0.0 (ShogunAi pasa a ser Taxilane)

El código de la 1.0.0 ya apunta a los nombres nuevos de los repositorios, así que tienen que existir antes de que se ejecute el workflow de release:

1. Mergea el cambio en `develop` y crea `release/1.0.0` como siempre.
2. Antes de mergear el pull request de la release, renombra en GitHub `CiroFeliu/ShogunAi` a `CiroFeliu/Taxilane`, `CiroFeliu/homebrew-shogunai` a `CiroFeliu/homebrew-taxilane` y `CiroFeliu/scoop-shogunai` a `CiroFeliu/scoop-taxilane`. Comprueba que `HOMEBREW_TAP_TOKEN` y `SCOOP_BUCKET_TOKEN` siguen incluyendo los repositorios renombrados.
3. Actualiza los remotos de los clones locales (`git remote set-url`) y, si hace falta, los ajustes de GitHub Pages.
4. Mergea el pull request de la release. Después, comprueba que el tap tiene `Casks/taxilane.rb` y `cask_renames.json` y no tiene `Casks/shogunai.rb`, y que el bucket tiene `taxilane.json` y `shogunai.json`.
5. Ensaya una actualización desde la ShogunAi anterior en una cuenta limpia con Homebrew, el `.dmg`, Scoop y el `.msi`: la carpeta se mueve, el comando `shogun` avisa y ejecuta `taxilane`, y `taxilane migrate` no deja nada.
6. Cuando se resuelva el envío pendiente de `CiroFeliu.ShogunAi` a winget, envía `CiroFeliu.Taxilane`.

Vuelta atrás: la release anterior de ShogunAi sigue funcionando por su cuenta, porque sus datos no se tocan hasta que Taxilane se ejecuta por primera vez. Quien vuelva atrás después del movimiento renombra `~/.taxilane` a `~/.shogunai`.

## Vía manual (escape hatch)

El workflow `Release` también se dispara con un push de tag directo (`git tag vX.X.X && git push origin vX.X.X`), sin pasar por una rama `release/`. Útil para hotfixes puntuales, pero el flujo normal es el de ramas `release/*` descrito arriba.

## Por qué el tag no dispara el workflow por sí solo en el caso del merge

Si el job de merge pusheara el tag usando el `GITHUB_TOKEN` por defecto, GitHub **no** dispararía el `on: push: tags` del mismo workflow (restricción para evitar loops). Por eso el build y la publicación no dependen de ese re-trigger: corren en el mismo run que crea el tag, usando `needs` entre jobs.
