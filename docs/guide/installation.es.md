# Instalación

Taxilane se distribuye como una app de escritorio con el comando `taxilane` incluido. No necesitas JDK ni herramientas de desarrollo: cada instalador trae su propio runtime.

## macOS (Homebrew)

```bash
brew install --cask CiroFeliu/taxilane/taxilane
```

Homebrew añade el tap, elige automáticamente el instalador para la arquitectura de tu Mac (Apple Silicon o Intel) y enlaza el comando `taxilane`. Homebrew solo carga casks de taps no oficiales en los que confías, e instalar con el nombre completo confía en este, así que después `brew upgrade --cask taxilane` funciona. La app está firmada y notarizada por Apple, así que macOS la abre sin avisos.

## Windows (winget)

```powershell
winget install CiroFeliu.Taxilane
```

`winget upgrade CiroFeliu.Taxilane` lo actualiza a cada nueva release. Esto instala solo la app; para el comando `taxilane` consulta más abajo.

## Windows (Scoop)

```powershell
scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane
scoop install taxilane
```

Scoop instala la app sin permisos de administrador, añade un acceso directo al menú Inicio y proporciona el comando `taxilane`, que usa el runtime incluido en la app (no necesita Java). `scoop update taxilane` actualiza ambos.

## Descarga manual

Descarga el instalador para tu sistema operativo desde la [última release](https://github.com/CiroFeliu/Taxilane/releases/latest):

| Sistema operativo | Instalador |
|---|---|
| macOS (Apple Silicon) | `-arm64.dmg` |
| macOS (Intel) | `-x64.dmg` |
| Windows | `.msi` |
| Linux | `.deb` |

Instálala como cualquier otra app de escritorio y ábrela.

## Actualizaciones

La app de escritorio te avisa cuando hay una versión nueva y te recuerda cómo actualizarla según cómo la instalaste; consulta [Actualizaciones](desktop-app.es.md#actualizaciones) para ver qué comprueba y cómo desactivarlo. Con Homebrew, Scoop y winget también puedes actualizar cuando quieras: `brew upgrade --cask taxilane`, `scoop update taxilane` o `winget upgrade CiroFeliu.Taxilane`. Una versión nueva puede tardar unos minutos en llegar a esos gestores de paquetes tras publicarse.

## El comando `taxilane`

La app de escritorio puede instalarlo por ti, sea cual sea la forma en que instalaste Taxilane: abre Preferencias, busca Claude Code y activa "Instalar herramienta de línea de comandos". Usa el runtime que incluye la propia app, así que no necesita Java ni descargas, y el mismo botón aparece junto al "Instalar" de los hooks cuando falta el comando (los hooks no se pueden instalar hasta que esté disponible). En macOS y Linux enlaza el lanzador de la app como `taxilane` en una carpeta escribible por tu usuario que ya esté en el `PATH`, o en `~/.local/bin` (la app muestra la línea que añadir al perfil de tu shell si esa carpeta no está en el `PATH`). Ahí, «el `PATH`» es el de tu shell de login: una app abierta desde el Dock o el Finder recibe un `PATH` mínimo, así que al arrancar la app le pide el suyo a tu shell (`$SHELL -l -i`) y, si el shell no responde en unos segundos, usa su propio `PATH` más `/opt/homebrew/bin`, `/usr/local/bin`, `~/.local/bin` y `~/.cargo/bin`. La app lo lee una vez, así que reiníciala después de cambiar el perfil de tu shell. Todo lo que arranca la app recibe ese mismo `PATH`: Git, los comandos posteriores a la creación, un servidor de Herdr y sus paneles, así que ahí también se encuentran `taxilane` y tus demás herramientas. El comando `taxilane` usa el `PATH` con el que se arrancó, seguido de esas mismas carpetas habituales. En Windows escribe `taxilane.cmd` en `%USERPROFILE%\.taxilane\bin` y añade esa carpeta al `PATH` de tu usuario, sin permisos de administrador; reinicia el terminal y Claude Code después. "Quitar herramienta de línea de comandos" deshace solo lo que creó la app. Una compilación de desarrollo (`./gradlew run`) no tiene lanzador que exponer y muestra los pasos manuales.

A mano:

| Cómo instalaste Taxilane | Cómo obtener `taxilane` |
|---|---|
| Homebrew | Ya se instala con el Cask; `taxilane --version` funciona en un terminal nuevo. |
| Scoop | Ya se instala con la app; `taxilane --version` funciona en un terminal nuevo, sin necesitar Java. |
| Linux (`.deb`) | El lanzador de la app es el comando. Enlázalo una vez: `sudo ln -s /opt/taxilane/bin/Taxilane /usr/local/bin/taxilane`. |
| Windows (winget o `.msi`), o sin instalar la app | Descarga `taxilane-<versión>.zip` de la release, descomprímelo y añade su carpeta `bin` al `PATH`. Necesita Java 21 o posterior. |

El lanzador del `.msi` de Windows no tiene consola, así que con winget o el `.msi` usa el zip para el comando, o instala con Scoop. Consulta la [referencia de la línea de comandos](cli.md) para ver qué hace.

## Pasar de ShogunAi

ShogunAi ahora se llama Taxilane. La primera vez que se ejecuta, Taxilane mueve `~/.shogunai` a `~/.taxilane` y, hasta el 10 de enero de 2027, sigue leyendo los nombres antiguos de todos los ficheros que usa. Después de esa fecha los nombres antiguos dejan de funcionar.

- Homebrew pasa del cask `shogunai` a `taxilane` cuando confías en el cask nuevo: `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai`. Sin ese paso, `brew upgrade` deja ShogunAi como está.
  Si tu Homebrew sigue mostrando el tap como `cirofeliu/shogunai` y la actualización lo sigue ignorando, instala Taxilane con su nombre completo: `brew uninstall --cask shogunai && brew install --cask CiroFeliu/taxilane/taxilane`.
- Scoop necesita el manifiesto nuevo: `scoop uninstall shogunai; scoop install taxilane`.
- winget: `winget install CiroFeliu.Taxilane`. El `.msi` sustituye a ShogunAi se instalara como se instalara.
- Durante la transición sigue funcionando un comando `shogun`: imprime un aviso en la salida de error y ejecuta `taxilane`.

Mientras ShogunAi haya dejado algo (su carpeta, el `.shogunai.json` de un repositorio, hooks, el plugin de Herdr, scripts de init, su lanzador o `ShogunAi.app`), todos los comandos y la app de escritorio lo avisan. [`taxilane migrate`](cli.md#migrate), o «Migrar» en la app, lo limpia. En macOS, Taxilane es una app nueva para el sistema, así que vuelve a pedir permiso para controlar otras apps y para enviar notificaciones.

## Herramientas opcionales

Taxilane solo necesita Git. Algunas funciones usan otras herramientas cuando están disponibles, y se ocultan o dan un error claro cuando no:

| Herramienta | Para qué |
|---|---|
| Git LFS | Repositorios que usan LFS: sin él, crear un worktree falla y pide instalarlo. |
| `ps`, `lsof` (macOS, Linux) | Detectar los agentes que se ejecutan en un worktree y listar los daemons de Gradle. |
| Android SDK (`emulator`, `adb`) | El [provider de emulador de Android](providers.md#emulador-de-android). |
| El [CLI `android`](https://developer.android.com/tools/agents/android-cli) de Google | Los agentes de repositorios con el provider de emulador lo usan con el emulador de su worktree; consulta [Providers › El CLI de Android de Google](providers.md#el-cli-de-android-de-google). La comprobación de la instalación lo muestra como opcional y avisa cuando su skill `android-cli` está instalada. |
| Xcode y `simctl` (macOS) | Los providers de [simulador de iOS](providers.md#simulador-de-ios) y de [Xcode](providers.md#xcode). |
| [Herdr](https://herdr.dev) | "Abrir en Herdr" y el plugin de Herdr; consulta [Uso con agentes](../agents.md#herdr). |
| [Orca](https://onorca.dev) 1.4.243 o posterior | "Abrir en Orca", los estados de los agentes de Orca y los hooks de `orca.yaml`; consulta [Uso con agentes](../agents.md#orca). Taxilane busca `orca` (y, en Linux, solo `orca-ide`, porque allí `orca` suele ser el lector de pantalla de GNOME). Abrir un worktree puede hacer que su repositorio muestre en Orca los worktrees ajenos a Orca. Los estados de los agentes de Orca vienen de sus propios hooks de Claude Code; `orca agent hooks off` los quita si usas Orca sin sus estados, y Taxilane recurre entonces al registro de sesiones de Claude Code. |
