# Providers

Un provider añade soporte para un tipo de herramienta a los worktrees de un repositorio. Un repositorio activa providers en su [`.taxilane.json`](configuration.md#configuracion-del-repositorio-taxilanejson), bajo `providers`; los repositorios sin un provider nunca ven sus secciones, botones ni comandos, y ninguna de sus herramientas se ejecuta.

```json
{ "providers": { "gradle": {}, "emulator": {}, "ios-simulator": {}, "xcode": {}, "maven": {}, "docker-compose": {}, "desktop-app": { "module": ":desktopApp" } } }
```

| Provider | Para | Plataformas |
|---|---|---|
| [`gradle`](#gradle) | Repositorios Android, KMP y JVM: los daemons de Gradle y su memoria. | Todas; la lista de daemons necesita `ps` (macOS, Linux) |
| [`emulator`](#emulador-de-android) | Un emulador de Android por worktree. | Todas, con el Android SDK |
| [`ios-simulator`](#simulador-de-ios) | Un simulador de iOS por worktree. | macOS |
| [`xcode`](#xcode) | Los DerivedData de Xcode, la caché de compilación compartida, los paquetes Swift y los pods de CocoaPods. | macOS |
| [`maven`](#maven) | Compilaciones de Maven: un límite de memoria y los daemons de Maven. | Todas; la lista de daemons necesita `ps` (macOS, Linux) |
| [`docker-compose`](#docker-compose) | Un proyecto de Docker Compose y puertos por worktree. | Todas, con la CLI de Docker |
| [`desktop-app`](#app-de-compose-desktop) | Una app de Compose Desktop por worktree, ejecutada en segundo plano sin ocupar el escritorio. | macOS |
| [`flutter`](#flutter) | Apps Flutter: `flutter pub get` en cada worktree nuevo, y agentes que ejecutan Flutter en los dispositivos de su worktree. | Todas, con Flutter |
| [`node`](#node) | Repositorios Node: `node_modules` clonado de la base o instalado en cada worktree nuevo. | Todas, con Node; el clon en macOS |
| [`python`](#python) | Repositorios Python: un entorno virtual en `.venv` creado con uv, Poetry o pip en cada worktree nuevo. | Todas, con Python |

Para un recurso que ninguno cubre, un repositorio puede declarar sus propios [pools](#pools-propios).

## Detección de stacks

No hace falta saber qué providers existen. Taxilane mira los archivos de la carpeta principal del repositorio y de sus subcarpetas directas (nunca las ocultas, `build`, `node_modules` ni `Pods`) y reconoce ocho stacks:

| Stack | Lo delatan | Sugiere |
|---|---|---|
| Gradle | `gradlew`, `settings.gradle` o `settings.gradle.kts` en la carpeta principal o, si no, `settings.gradle(.kts)` en una subcarpeta directa como `android/` | `gradle` |
| Android | `com.android.` en un `build.gradle(.kts)` o `settings.gradle(.kts)` de esas carpetas, o en `gradle/libs.versions.toml` | `emulator` |
| Xcode | una carpeta `.xcodeproj`, o `Package.swift` en la carpeta principal | `ios-simulator` y `xcode` (solo macOS) |
| Maven | `pom.xml` o `mvnw` en la carpeta principal | `maven` |
| Docker Compose | `compose.yaml`, `compose.yml`, `docker-compose.yaml` o `docker-compose.yml` en la carpeta principal | `docker-compose` |
| Flutter | un `pubspec.yaml` en la carpeta principal que depende del SDK de Flutter (`sdk: flutter`) | `flutter` |
| Node | un `package.json` en la carpeta principal, con sus lockfiles como evidencia adicional | `node` |
| Python | un `pyproject.toml` o `requirements.txt` en la carpeta principal, con `uv.lock` y `poetry.lock` como evidencia adicional | `python` |

En los ajustes del proyecto, "Configuración del repositorio" lista los providers que el repositorio podría usar y aún no declara, con los archivos que los delataron, y "Activar" enciende el provider como un cambio sin guardar: no se escribe nada hasta que guardas y confirmas la vista previa. `taxilane stacks` imprime lo mismo desde un terminal y no cambia nada. Una sugerencia es solo una pista (un `pom.xml` en una carpeta de pruebas también cuenta), por eso siempre se muestra la evidencia.

Taxilane también busca, a cualquier profundidad fuera de las carpetas de compilación y de herramientas (`build`, `.gradle`, `.dart_tool`, `node_modules`, `Pods`, `DerivedData`), los archivos sin versionar sin los que un worktree móvil recién creado no compila: `local.properties`, `keystore.properties`, `key.properties`, `*.jks`, `*.keystore`, `google-services.json`, `GoogleService-Info.plist` y el `firebase_options.dart` de FlutterFire. Cada uno que todavía no provisiona nada (archivos locales, `copy`, `link` o `.worktreeinclude`) se sugiere como un patrón `link` anclado, como `/app/google-services.json`, para que al rotarlo en el repositorio base se actualicen todos los worktrees. También lee las claves `storeFile` de esos ficheros de propiedades (cualquier clave que termine en `storeFile`, como `RELEASE_STORE_FILE`): un keystore que nombren dentro del repositorio también se sugiere, y una ruta relativa que sale del repositorio se avisa, porque no se resolverá desde un worktree que vive en otra carpeta. Un `local.properties` que define `flutter.sdk` no se sugiere, porque Flutter lo reescribe en cada worktree y un enlace escribiría en el fichero del repositorio base; sus claves `storeFile` se siguen leyendo. Los ajustes del proyecto los listan en "Archivos del worktree" y `taxilane stacks` los imprime; no se escribe nada hasta que aceptas y guardas.

## Gradle

```json
{ "copy": ["/local.properties"], "providers": { "gradle": {} } }
```

Cada build en un worktree arranca un daemon de Gradle (y normalmente un daemon de compilación de Kotlin) cuando no hay uno ocioso que reutilizar, y cada daemon conserva su memoria durante horas después de la build. En un repositorio Gradle, la pantalla de worktrees muestra una sección "Daemons de Gradle" con todos los daemons de la máquina: su memoria, si están ocupados u ociosos y el worktree de su última build. Desde ahí puedes parar los ociosos, y "Limpiar" ofrece parar los daemons ociosos de los worktrees que elimina. Un daemon ocupado nunca se para.

Si el repositorio no activa la caché de build de Gradle (`org.gradle.caching=true` en `gradle.properties`), Taxilane te lo dice: con ella activada, la primera build de un worktree nuevo reutiliza lo que otros worktrees ya compilaron.

Cuando la carpeta principal no es una build de Gradle pero sí lo es una subcarpeta directa, como `android/` en una app Flutter o React Native, Taxilane también la encuentra: lee su `gradle.properties` para la caché de build y para los argumentos de la JVM que conserva `daemonMaxHeap`.

```bash
taxilane gradle                      # lista los daemons, su memoria, estado y worktree
taxilane gradle stop                 # para todos los daemons ociosos (o solo los ids de proceso indicados)
taxilane clean --yes --stop-gradle-daemons  # para también los daemons ociosos de los worktrees eliminados
```

Inspeccionar los daemons necesita `ps` (macOS y Linux).

### Memoria y vida de los daemons por worktree

Las builds en paralelo no pueden compartir un daemon ocupado, así que tres agentes compilando a la vez arrancan tres daemons, cada uno con el heap que pide tu `gradle.properties`, y siguen vivos tres horas. El provider puede acotar los daemons que arrancan las builds de los worktrees:

```json
{ "providers": { "gradle": { "daemonMaxHeap": "2g", "idleTimeoutMinutes": 30, "kotlinDaemonMaxHeap": "1g" } } }
```

Todos los ajustes son opcionales. Los tamaños de memoria son un número seguido de `k`, `m` o `g`; el timeout va en minutos. Con al menos uno, el entorno de cada worktree (el principal incluido) recibe el mismo `GRADLE_OPTS`, que se impone a `gradle.properties` en las builds lanzadas desde esa shell. `daemonMaxHeap` solo sustituye `-Xmx`: se conservan los demás `org.gradle.jvmargs` de tu `gradle.properties` de usuario o, si no hay, los del repositorio. La sección "Daemons de Gradle" muestra los ajustes en vigor.

- Llega a los agentes como cualquier [variable por worktree](../agents.md#entorno-por-worktree). Un `GRADLE_OPTS` que pongas tú en esa shell se sustituye; decláralo en `env` y tendrá prioridad sobre el del provider.
- Las builds lanzadas desde Android Studio o IntelliJ no heredan la shell del agente: siguen usando `gradle.properties` y no comparten daemons con las builds de los agentes. Pon también los límites en `gradle.properties` si los quieres en todas partes.
- Los ajustes nuevos se aplican a daemons nuevos; los daemons ociosos arrancados con otros argumentos no se reutilizan y caducan solos, o puedes pararlos desde la sección.
- El entrecomillado está pensado también para `gradlew.bat` de Windows, pero solo se ha verificado en macOS.

## Maven

```json
{ "providers": { "maven": { "mavenMaxHeap": "1g" } } }
```

Las compilaciones en paralelo en varios worktrees arrancan cada una una JVM con el heap por defecto de Maven, y los daemons de Maven (mvnd) siguen vivos tras la compilación. `mavenMaxHeap` es opcional, un tamaño como `512m` o `1g`: con él, el entorno de cada worktree (el principal incluido) recibe `MAVEN_OPTS=-Xmx<tamaño>`. Un `MAVEN_OPTS` declarado en `env` tiene prioridad, uno que pongas tú en ese shell se reemplaza, y las compilaciones lanzadas desde un IDE no lo heredan.

Para un repositorio Maven la app muestra una sección "Daemons de Maven" con cada daemon mvnd de la máquina: su memoria, si está ocupado u ocioso, y el worktree de su última build (mvnd mueve el directorio de trabajo del daemon a la carpeta de cada build: el worktree más profundo que la contiene, "worktree eliminado" si la carpeta ya no existe dentro de la carpeta de worktrees, "otro proyecto" en otro caso, nada si no se puede leer). Las compilaciones con `mvn` a secas y los IDE no aparecen.

El estado sale del propio log del daemon, cuya ubicación pone mvnd en la línea de comandos del daemon; funciona con mvnd 1.x y 2.x y con cualquier `mvnd.daemonStorage`. Un daemon está ocupado mientras corre una build y ocioso después; uno cuyo log no se puede leer tiene estado desconocido. Desde ahí puedes parar los daemons ociosos, y "Limpiar" ofrece parar los daemons de Maven ociosos de los worktrees que elimina. Un daemon ocupado, o de estado desconocido, nunca se para; el estado se vuelve a leer justo antes de pararlo.

```bash
taxilane maven                       # lista los daemons de Maven, su memoria, su estado y su worktree
taxilane maven stop                  # para todos los daemons de Maven ociosos (o: taxilane maven stop <pid>...)
taxilane clean --yes --stop-maven-daemons  # para también los daemons de Maven ociosos de los worktrees eliminados
```

La inspección de daemons necesita `ps` y `lsof` (macOS y Linux).

## Docker Compose

```json
{ "providers": { "docker-compose": { "portVariables": ["DB_PORT", "API_PORT"] } } }
```

Dos worktrees que ejecutan `docker compose up` comparten nombres de contenedores, redes y volúmenes, y publican los mismos puertos del host. El provider da a cada worktree los suyos:

- `COMPOSE_PROJECT_NAME` es `<carpeta del repositorio>-<carpeta del worktree>`, en minúsculas y con cada carácter que no sea letra, dígito, `-` o `_` sustituido por `-` (`main-repo` y `TASK-123` dan `main-repo-task-123`). Un nombre de carpeta que normalizar volvería ambiguo (`fix login (2)`, o mayúsculas y minúsculas mezcladas) recibe un hash corto y estable, y un nombre de más de 50 caracteres se acorta conservándolo, de modo que worktrees distintos obtienen nombres distintos. Un `COMPOSE_PROJECT_NAME` declarado en `env` tiene prioridad.
- `portVariables` es opcional: cada nombre se convierte en una variable con un puerto libre entre 20000 y 29999 reservado para ese worktree (las mismas reglas que `${port}`), de modo que el archivo de Compose puede publicar `${DB_PORT}:5432` sin colisiones. Los nombres siguen la regla de nombres de variable y no pueden ser nombres reservados; un nombre también declarado en `env` recibe el valor declarado y ningún puerto.

### Arrancar y construir los servicios

`taxilane compose up` arranca en segundo plano los servicios del worktree en el que estás, con su `COMPOSE_PROJECT_NAME` y sus variables de puerto, así que nunca pasas `-p` ni puertos a mano; `--build` construye antes, y todo lo que va tras `--` llega tal cual a `docker compose` (nombres de servicio, `--wait`). `taxilane compose build` solo construye. La salida de Docker Compose se muestra mientras se ejecuta. El detalle del worktree en la app tiene una sección Compose con el nombre y el estado del proyecto (`Sin arrancar` cuando Docker no conoce ese proyecto) y las acciones Arrancar, Construir y Bajar. El contexto de SessionStart le dice a Claude que use `taxilane compose up`.

### Lo que dejan los worktrees eliminados

Bajar un proyecto conserva sus volúmenes, y Compose nunca elimina las imágenes que construyó, así que los worktrees eliminados dejan volúmenes, redes e imágenes. Taxilane apunta en `~/.taxilane/compose-projects.json` el nombre de proyecto que da a cada worktree (cuando se resuelve su entorno y en cada `up` o `build`); un volumen, una red o una imagen cuya etiqueta `com.docker.compose.project` es un nombre apuntado cuyo worktree ya no existe es un resto de ese worktree. Solo cuenta un nombre que ahora no usa ningún otro worktree y que ningún otro repositorio ha apuntado, así que los proyectos de otros repositorios, aunque tengan un prefijo parecido, nunca se tocan. Las imágenes descargadas de un registro (como `postgres`) no llevan etiqueta de Compose y nunca se eliminan.

La vista "Proyectos de Compose", que se abre desde su elemento en la barra de estado, lista los proyectos que `docker compose ls` informa para los worktrees del repositorio (estado y worktree), los proyectos de worktrees eliminados (los apuntados, y aquellos cuyos archivos de Compose estaban en el repositorio o en su carpeta de worktrees) y, tras ellos, los restos de los worktrees eliminados. "Bajar los proyectos de los worktrees eliminados" ejecuta `docker compose -p <nombre> down`, que elimina contenedores y redes y conserva los volúmenes. "Eliminar redes e imágenes" elimina los restos salvo los volúmenes; "Eliminar también los volúmenes" pregunta antes, porque sus datos se pierden. Nunca se fuerza nada: una imagen o una red que aún usa un contenedor se conserva y se informa.

"Limpiar" tiene una opción marcada para bajar los proyectos de los worktrees que elimina y eliminar sus redes e imágenes construidas, y otra sin marcar para eliminar también sus volúmenes; si Docker no está disponible, los worktrees se eliminan igualmente y el informe dice que los proyectos se conservaron.

Los worktrees eliminados antes de que existiera este registro no están apuntados: sus proyectos con contenedores se siguen encontrando por sus archivos de Compose, y el resto se puede eliminar con `docker volume rm` y `docker image rm`.

```bash
taxilane compose up                  # arranca en segundo plano los servicios de este worktree con su nombre de proyecto y puertos
taxilane compose up --build -- api   # construye antes, y solo el servicio api
taxilane compose build               # construye los servicios de este worktree
taxilane compose                     # los proyectos de Compose de los worktrees y lo que dejaron los eliminados
taxilane compose down                # baja los proyectos de worktrees eliminados (conserva volúmenes)
taxilane compose down TASK-123       # baja el proyecto de un worktree
taxilane compose prune               # lista las redes e imágenes que dejaron los worktrees eliminados
taxilane compose prune --yes         # las elimina (añade --volumes para eliminar también sus volúmenes)
taxilane clean --yes --down-compose-projects  # baja además los proyectos de los eliminados y elimina sus imágenes
```

Docker solo se ejecuta en repositorios que declaran el provider, y solo se usa la CLI de Docker.

## Emulador de Android

Las builds de Android instalan en todos los dispositivos conectados salvo que `ANDROID_SERIAL` indique uno, así que los agentes de worktrees en paralelo se pisan los emuladores. Activa el provider de emulador para que cada worktree tenga el suyo:

```json
{ "providers": { "emulator": { "avd": "Pixel_8_API_35" } } }
```

`avd` es opcional: la AVD que prefiere este repositorio cuando la máquina la tiene. Un worktree reserva un puerto de emulador y recibe `ANDROID_SERIAL=emulator-<puerto>` en su entorno (`taxilane env`, el hook `SessionStart`, `envFile`) la primera vez que arrancas su emulador, no cuando se crea; `taxilane emulator start` imprime la línea `export ANDROID_SERIAL=…` para ejecutarla en un shell que ya estaba abierto. Los emuladores solo arrancan cuando lo pides:

```bash
taxilane emulator start      # arranca el emulador de este worktree y espera
taxilane emulator status     # emulator-5556 running
taxilane emulator stop
```

- En cada máquina, la configuración del proyecto elige la AVD (o la deja automática) y si arranca sin ventana; `--avd` y `--no-window` las sustituyen en un arranque.
- Cada worktree ejecuta su propia copia de la AVD elegida, hecha la primera vez que arranca su emulador: la carpeta y el archivo `.ini` de la AVD se copian en la carpeta de AVDs (`ANDROID_AVD_HOME` o, si no, `~/.android/avd`) como `<AVD>__taxilane_<worktree>_<hash>`. En APFS la copia es un clon que no ocupa espacio extra; en otros sistemas de archivos ocupa lo mismo que los datos de la AVD. La copia conserva lo que el worktree prepara (sesión iniciada, permisos, datos) entre reinicios y nunca lo comparte con otro worktree, y los cambios posteriores en la AVD original no le llegan. Estas copias no se ofrecen como AVD que elegir.
- Eliminar un worktree (`taxilane remove`, `taxilane clean` o la app de escritorio) para su emulador si está en marcha y borra sus copias de AVD (`deleted AVD …`).
- Los emuladores arrancan sin audio (`-no-audio`), lo que evita los cierres del emulador por el audio en Apple Silicon. Un repositorio cuya app necesita sonido declara `"emulator": { "audio": true }`; `taxilane emulator start --audio` lo mantiene en un arranque.
- La lista de worktrees muestra cada emulador con Arrancar y Parar, y "Limpiar" (o `taxilane clean --stop-emulators`) para los emuladores de los worktrees que elimina.
- Cuando el worktree está abierto en Orca, arrancar su emulador también lo muestra en la vista de emuladores de Orca; ver [Orca](../agents.md#orca).
- El SDK se busca en `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `sdk.dir` de `local.properties` (el de la carpeta principal o, si no, el de una build de Gradle en una subcarpeta como `android/`) o la ubicación por defecto de Android Studio.
- Todos los worktrees comparten el servidor de adb: los agentes nunca deben reiniciarlo (`adb kill-server`) ni forzar un dispositivo con `-s`, `-e` o `-d`. El hook `SessionStart` se lo dice a Claude.

### El CLI de Android de Google

Cuando el [CLI `android`](https://developer.android.com/tools/agents/android-cli) de Google está en el `PATH`, los agentes lo usan con el emulador del propio worktree, sin saltarse el pool:

- El hook `SessionStart` y `taxilane guide resources` le dicen a Claude que arranque el emulador del worktree con `taxilane emulator start` y pase `--device "$ANDROID_SERIAL"` a `android run`, `install`, `layout`, `screen` e `input`, porque `android` no lee `ANDROID_SERIAL` y los emuladores de otros worktrees también están conectados.
- También le dicen que nunca arranque ni pare emuladores con `android emulator start` o `stop`. No admiten puerto, así que lanzarían un emulador fuera del pool de Taxilane. El pool sigue arrancando los emuladores con el `emulator` del SDK, esté o no instalado `android`.
- `android` envía métricas de uso a Google salvo que reciba `--no-metrics`. Taxilane lo pasa en cada llamada que hace y les dice a los agentes que hagan lo mismo. Si quieres enviarlas, actívalas con `taxilane android metrics on` o en Preferencias › Herramientas de la app de escritorio; entonces la regla deja de pedir la opción.
- `android init` copia la skill `android-cli` de Google en la carpeta de skills de todos los agentes que encuentra en el equipo (`~/.claude/skills`, `~/.agents/skills`, `~/.codex/skills` y otras). Esa skill gestiona los emuladores con `android emulator` y saca los serials de `adb devices`. Taxilane nunca ejecuta ni sugiere `android init`, les dice a los agentes que sus reglas mandan sobre la skill para emuladores y dispositivos, y `taxilane doctor` avisa cuando la skill está instalada.
- `taxilane android` muestra dónde está `android`, su versión, el ajuste de métricas y las carpetas que tienen la skill ([`android`](cli.md#android)).

## App de Compose Desktop

Un agente que comprueba una app de Compose Desktop con computer use te quita la pantalla, el ratón y el teclado, y solo un agente puede hacerlo a la vez. Activa el provider de app de escritorio para que el agente de cada worktree ejecute su app en segundo plano:

```json
{ "providers": { "desktop-app": { "module": ":desktopApp" } } }
```

`module` es la ruta Gradle del módulo de la app, que debe usar Compose Hot Reload (Compose Multiplatform 1.12 o posterior). `isolatedHome` (por defecto `true`) da a la app su propio home de usuario por worktree, para que nunca toque tus datos; ponlo a `false` para una app que deba leer el home real.

```bash
taxilane headless start      # lanza la app oculta, sin quitar el foco
taxilane headless capture    # PNG de su ventana, aunque esté oculta
taxilane headless status
taxilane headless stop
```

El agente maneja la app con el servidor MCP de Compose Hot Reload. Consulta [Comprobar una app de escritorio en segundo plano](headless-app.md) para el flujo completo, los permisos de macOS que necesita y lo que todavía necesita el escritorio.

## Simulador de iOS

Si no, los agentes en paralelo de un proyecto KMP o iOS comparten los mismos simuladores. Activa el provider de simulador de iOS (solo macOS) para que cada worktree tenga el suyo:

```json
{ "providers": { "ios-simulator": { "device": "iPhone 16", "runtime": "iOS 18.5" } } }
```

Las dos opciones son preferencias opcionales que se usan si la máquina las tiene. Un worktree recibe un simulador nuevo (creado, nunca clonado: unos 17 MB, 360 MB tras arrancar) llamado `Taxilane · <repositorio> · <worktree>`, y `IOS_SIMULATOR_UDID` en su entorno, la primera vez que lo arrancas. Compila para él con `xcodebuild -destination "id=$IOS_SIMULATOR_UDID"`.

```bash
taxilane simulator start     # crea si hace falta, arranca el simulador de este worktree y lo abre (Simulator, o Device Hub en Xcode 27)
taxilane simulator status    # su estado, y en un repositorio KMP si sus tests lo usan
taxilane simulator stop
```

### Tests de KMP

Los tests de simulador iOS de KMP eligen el dispositivo en el script de build, así que añade esto al `build.gradle.kts` del módulo:

```kotlin
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    providers.environmentVariable("IOS_SIMULATOR_UDID").orNull?.let { device.set(it) }
}
```

Si prefieres no tocar el repositorio, `taxilane simulator gradle-init install` (o el botón de la configuración del proyecto) instala un init script de Gradle que hace lo mismo en todos los proyectos de esta máquina, tras preguntar. Una vez instalado, la configuración del proyecto ofrece desinstalarlo, como `taxilane simulator gradle-init uninstall`.

- La configuración del proyecto también elige el tipo de dispositivo y el runtime por máquina.
- Cuando el worktree está abierto en Orca, arrancar su simulador también lo muestra en la vista de emuladores de Orca, salvo que el emulador del worktree también esté en marcha; ver [Orca](../agents.md#orca).
- "Limpiar" (o `taxilane clean --delete-simulators`) borra los simuladores de los worktrees eliminados y los de Taxilane cuyo worktree ya no existe.

### Almacenamiento de simuladores

Xcode descarga un runtime de simulador, de unos 8 GB, con cada versión nueva de iOS y nunca quita los anteriores, y los dispositivos de un runtime borrado se quedan. En macOS, la vista de simuladores de iOS (disponible en cuanto un proyecto guardado declara el proveedor de simulador de iOS o el de Xcode) tiene una sección "Almacenamiento de simuladores", y `taxilane simulator storage` muestra lo mismo desde cualquier carpeta:

- Cada runtime con su tamaño, su último uso y quién lo usa: los worktrees cuyo simulador de Taxilane corre en él, los proyectos cuyos ajustes o preferencias lo nombran, y el runtime de iOS más reciente, con el que Taxilane crea los simuladores nuevos. "Eliminar" borra un runtime tras preguntar; está desactivado, con el motivo, para un runtime en uso, que viene con Xcode o con un simulador arrancado, y Taxilane lo comprueba otra vez justo antes de borrar. Xcode puede volver a descargar un runtime borrado desde sus ajustes de Components.
- Los dispositivos de simulador que se han quedado sin runtime, con su tamaño, y "Eliminar dispositivos no disponibles".
- Las cachés dyld de CoreSimulator por build de macOS. macOS las regenera, así que Taxilane solo las mide y marca las carpetas de una build distinta de la que está en marcha; son del sistema, así que "Copiar comando" te da el comando `sudo rm -rf` para borrar una tú mismo. Taxilane nunca ejecuta nada como administrador.

"Limpiar" y `taxilane clean` nunca borran nada de esto: los runtimes y los dispositivos son de toda la máquina, no de un worktree.

## Dispositivos físicos

Algunos fallos solo aparecen en hardware real: la capa de un fabricante, la cámara, Bluetooth, NFC, las notificaciones push, el rendimiento real o la build firmada de un iPhone. Además del emulador y el simulador de cada worktree, los agentes de repositorios con el provider `emulator` o `ios-simulator` pueden tomar prestados los teléfonos y tabletas conectados a la máquina con [`taxilane device`](cli.md#device). No hay que declarar nada: un dispositivo está disponible en cuanto se conecta y queda registrado.

- **Inventario.** Cada dispositivo Android que ve `adb`, por USB o depuración inalámbrica, y cada iPhone o iPad que `xcrun devicectl` informa como emparejado (solo en macOS) queda registrado en `~/.taxilane/devices.json`, nunca en el repositorio, con su fabricante, modelo, nombre comercial, versión del sistema y cuándo se vio por última vez. Un dispositivo Android se identifica por su `ro.serialno` y uno iOS por su UDID, así que pasar de USB a Wi-Fi conserva su entrada, su alias y quien lo tiene. Emparejarlo (`adb pair`, Xcode) es cosa tuya.
- **Prestado por defecto.** Cualquier agente puede obtener un dispositivo registrado hasta que lo retires: `taxilane device withdraw <dispositivo>`, o **Retirar** en la vista Dispositivos de la app de escritorio. Retira el teléfono personal que conectas para cargarlo; sigue registrado y ningún agente puede tomarlo hasta que lo prestes de nuevo. Pon a los dispositivos alias cortos (`taxilane device rename R5CT10ABCDE a55`) para que los agentes puedan pedirlos por nombre.
- **Un worktree a la vez.** Un worktree tiene como mucho un dispositivo Android y uno iOS, con el mismo lease que los emuladores y simuladores: se renueva mientras su agente trabaja y otro worktree solo puede quedárselo cuando caduca. Los agentes esperan un dispositivo ocupado o desenchufado con `--wait`, en una cola por plataforma común a todos los repositorios. Un dispositivo en uso que se desenchufa sigue siendo de quien lo tenía; al volver a conectarlo, por USB o Wi-Fi, ese trabajo continúa.
- **Explícito.** El agente recibe el dispositivo en `TAXILANE_ANDROID_DEVICE_SERIAL` o `TAXILANE_IOS_DEVICE_UDID` y lo pasa de forma explícita (`adb -s "$TAXILANE_ANDROID_DEVICE_SERIAL"`, `xcodebuild -destination "id=$TAXILANE_IOS_DEVICE_UDID"`). `ANDROID_SERIAL` e `IOS_SIMULATOR_UDID` siguen apuntando al emulador y al simulador del worktree, así que nada llega a un teléfono por accidente. Un serial de Wi-Fi cambia cuando el dispositivo se reconecta: `taxilane device status` imprime el actual.
- **Liberar no cambia nada en el dispositivo**: la app sigue instalada y sus datos también. Eliminar un worktree libera sus dispositivos.
- **Orca.** Obtener un dispositivo Android en un worktree abierto en Orca lo muestra en la vista de emulador del worktree, y abrir un worktree que tiene uno lo muestra en lugar de su emulador, salvo que el simulador del worktree esté arrancado. Orca aún no puede mostrar un iPhone físico.
- **Coste.** `adb devices` solo se ejecuta cuando algo necesita los dispositivos, como mucho una vez cada 2 segundos y compartido con los estados de los emuladores, y `getprop` una vez por conexión. La app de escritorio no busca dispositivos en máquinas sin ningún dispositivo registrado y sin proyectos que declaren el provider del emulador o del simulador de iOS.

## Pools propios

Un repositorio cuyos worktrees comparten algo para lo que Taxilane no tiene provider, como una base de datos por worktree, un dispositivo de pruebas, una licencia o una GPU, lo declara en `pools` de su `.taxilane.json`, sin esperar a un provider:

```json
{
  "pools": {
    "db": {
      "max": 3,
      "acquire": ["./scripts/db-up.sh", "${slot}"],
      "release": ["./scripts/db-down.sh", "${slot}"],
      "env": { "DATABASE_URL": "postgres://localhost/app_${slot}" }
    }
  }
}
```

| Clave | Significado |
|---|---|
| nombre | La clave dentro de `pools`: de 1 a 32 letras minúsculas, dígitos y guiones, empezando por letra o dígito. |
| `max` | El máximo de instancias a la vez en la máquina, un número entero de 1 a 64 (no una cadena). Cada worktree que tiene una recibe una plaza de 1 a `max`. |
| `acquire` | Obligatorio. Un comando, como lista no vacía de cadenas que se pasa como argv, nunca a través de una shell, que se ejecuta en el worktree cuando toma o renueva una plaza. |
| `release` | Opcional. Un comando, como `acquire`, que se ejecuta cuando el worktree devuelve su plaza, cuando otro worktree se la quita y cuando se elimina el worktree. |
| `env` | Variables que recibe el worktree mientras tiene una plaza, con las mismas reglas de nombre que el `env` del repositorio; un nombre no puede repetir uno de `env` ni de otro pool. |

Los comandos y las variables aceptan `${slot}` (el número de plaza de quien la tiene), `${worktree}` (el nombre de su carpeta) y `$$` (un `$` literal); cualquier otro marcador hace el archivo inválido. Usa la plaza para separar las instancias: el nombre de una base de datos, un desplazamiento de puerto en el script, el índice de un dispositivo.

- **Aprobación.** Los comandos y las variables de los pools se ejecutan en tu máquina, así que forman parte de la [aprobación](configuration.md#aprobar-un-repositorio) única del repositorio: nada de un pool se ejecuta hasta que lo apruebas, y un pull que cambia un pool vuelve a preguntar. En un repositorio sin aprobar, `taxilane pool acquire` falla nombrando `taxilane trust`.
- **Bajo demanda.** Un worktree toma una plaza con [`taxilane pool acquire <nombre>`](cli.md#pool) cuando la necesita, lo que ejecuta `acquire` con su plaza; volver a ejecutarlo renueva el lease y vuelve a ejecutar `acquire`, así que el comando debe poder repetirse. `taxilane pool release <nombre>` ejecuta `release` y libera la plaza. Al crear un worktree no se adquiere nada.
- **Leases y relevo.** Las plazas tienen el mismo lease que los dispositivos (la duración de lease de la máquina, 20 minutos por defecto), protegidas mientras el agente del worktree trabaja o mientras se ejecuta un comando de la plaza. Cuando el pool está lleno, adquirir toma una plaza cuyo lease caducó, en el mismo orden que los dispositivos, ejecutando antes `release` para quien la tenía; si ese `release` falla, la conserva. Con `--wait`, el worktree espera en la cola por una plaza, por orden de llegada.
- **Por repositorio.** Las plazas de un pool las comparten los worktrees del repositorio que lo declara; otro repositorio con un pool del mismo nombre cuenta las suyas. Para un recurso de toda la máquina, como una GPU, dale el mismo `max` en cada repositorio sabiendo que no se ven entre sí.
- **Variables.** Mientras un worktree tiene una plaza, las variables del pool llegan a su entorno: `taxilane env`, las sesiones de agente que se inicien después, los terminales y el archivo de entorno que se escriba después. Una shell que ya estaba abierta las lee con `eval "$(taxilane env)"`.
- **Eliminación.** Eliminar o limpiar un worktree ejecuta `release` por cada plaza que tiene y las libera aunque `release` falle, cosa que se informa.
- **Estado.** `taxilane pool status` lista los pools del repositorio con quién tiene cada plaza y quién espera, y `taxilane status` muestra las plazas de cada worktree (`pool=db#2`). La app de escritorio aún no muestra los pools propios.
- **Límite.** `max` es el único límite que fija un repositorio: el perfil de capacidad y las Preferencias no lo cambian.

## Capacidad

Los emuladores, los simuladores de iOS y los daemons de Gradle están limitados por máquina y los comparten todos los repositorios y worktrees. Los límites salen del perfil de capacidad de Preferencias > Recursos y nunca se leen del repositorio: **Automático** (por defecto, según la memoria y los núcleos de la máquina), **Ligero** (1 emulador, 1 simulador, 2 daemons de Gradle), **Equilibrado** (2, 2 y 4), **Uno por worktree** (sin límite más allá de los 16 puertos de emulador) o **Personalizado** (un número o sin límite por tipo). Los aplican tanto la app como `taxilane`.

- Cada worktree que tiene un dispositivo tiene una **concesión** sobre él. Arrancar el dispositivo y cada momento en que su agente trabaja renuevan la concesión, que caduca tras la duración de la concesión sin actividad (20 minutos por defecto, se ajusta en Preferencias > Recursos y nunca en el repositorio). Solo se pueden liberar los dispositivos cuya concesión ha caducado.
- Cuando arrancas un dispositivo y su pool está lleno, Taxilane libera uno con la concesión caducada, en este orden (el usado menos recientemente primero dentro de cada paso): un dispositivo detenido cuyo worktree no tiene sesión de agente, uno detenido cuyo agente ha terminado o está inactivo, uno en marcha (se detiene antes) y, el último, uno cuyo agente está bloqueado. Un dispositivo cuyo agente está trabajando, o cuya concesión sigue vigente, nunca se libera; si no se puede liberar ninguno, el arranque falla y nombra los worktrees que los tienen, con cuándo caduca cada concesión.
- `taxilane emulator start --wait` y `taxilane simulator start --wait` esperan en cola a un pool lleno en vez de fallar, como mucho 30 minutos (`--wait-timeout <minutos>` lo cambia). Quienes esperan se atienden por orden de llegada en toda la máquina y, mientras alguien espera, otros arranques no pueden quedarse con el dispositivo que espera. Los agentes deben ejecutar un arranque que espera en segundo plano; el aviso de la sesión lo dice.
- Un emulador liberado pierde su puerto y un simulador liberado se elimina. El worktree liberado recuerda por qué (`taxilane emulator status` dice «released for …»), su puerto no se entrega a otro worktree mientras haya otro libre, y recupera el mismo puerto cuando vuelve a arrancar. Los agentes deben ejecutar `taxilane emulator start` antes de cada uso del dispositivo: es idempotente, adquiere uno de nuevo si fue liberado e imprime el serial que hay que usar. El aviso de inicio de sesión lo indica.
- Los daemons de Gradle los arrancan tus builds, así que no se pueden rechazar: la app (en cada refresco de los resúmenes de la barra lateral, ver más abajo) y `taxilane pool trim` detienen los inactivos, primero los que llevan más tiempo, hasta quedar dentro del límite.
- `taxilane pool status` muestra cada pool con su límite, sus holders y quienes esperan, y las vistas de máquina de la app muestran lo mismo con un aviso de lo que se liberó.

### Cadencia de refresco

El perfil de capacidad también decide cada cuánto refresca la app de escritorio lo que muestra, así que un perfil más ligero cuesta menos mientras la app está abierta:

| Perfil | Worktrees, ventana con foco | Worktrees, ventana en segundo plano | Dispositivos | Vista de máquina mostrada | Resúmenes de la barra lateral |
|---|---|---|---|---|---|
| Ligero | 10 s | 60 s | 30 s | 15 s | 120 s |
| Equilibrado | 3 s | 15 s | 10 s | 5 s | 30 s |
| Uno por worktree | 3 s | 5 s | 10 s | 5 s | 30 s |
| Personalizado | como Equilibrado | | | | |
| Automático | Equilibrado con 16 GB de memoria o más, Ligero por debajo | | | | |

- "En segundo plano" quiere decir que la ventana está visible pero el foco lo tiene otra app u otra ventana; una vista de máquina mostrada no se refresca entonces más a menudo que los worktrees. Al dar el foco a la ventana se refrescan en el momento los estados y los agentes.
- Mientras la ventana está minimizada, en la bandeja o la app está oculta, no se refresca nada por temporizador, salvo recortar los daemons de Gradle a su límite al ritmo de los resúmenes.
- Con **Automático**, un Mac que funciona con batería usa la cadencia Ligero y vuelve a la suya al enchufarlo; la fuente de alimentación se consulta como mucho una vez por minuto, solo mientras la ventana se muestra. Windows y Linux no la consultan y cuentan como enchufados.
- Ligar la cadencia de refresco a los perfiles de capacidad es **provisional**: reutiliza una elección que ya existe en lugar de añadir un ajuste, y se revisará cuando se replanteen los Ajustes (ver la [hoja de ruta](../roadmap.es.md)).

## Xcode

Xcode guarda una carpeta de DerivedData por ruta de proyecto, así que cada worktree tiene la suya (varios gigabytes en una app real) y Xcode nunca borra la de un worktree eliminado. Activa el provider de Xcode (solo macOS):

```json
{ "providers": { "xcode": { "compilationCache": true } } }
```

La pantalla de worktrees muestra entonces una sección "DerivedData de Xcode" con la carpeta de cada worktree, su tamaño y su último acceso, y las carpetas huérfanas de la máquina: las de proyectos que ya no existen, las cree la herramienta que las cree. Las carpetas aparecen enseguida; sus tamaños y los totales muestran "Calculando…" hasta que cada carpeta se mide en segundo plano, varias a la vez, sin congelar la app. Taxilane recuerda el tamaño de cada carpeta entre ejecuciones, tanto en la app como en el comando `taxilane`, y solo vuelve a medir las carpetas que Xcode ha usado desde entonces, así que tras la primera ejecución la mayoría de tamaños aparecen enseguida. El cálculo continúa si sales de la vista (la entrada de la barra lateral muestra el total cuando está listo), y recargar la vista vuelve a medir todas las carpetas, mostrando los tamaños anteriores hasta que llegan los nuevos. "Eliminar huérfanas" las borra, y "Limpiar" (marcado por defecto) también borra las huérfanas tras eliminar worktrees, incluidas las carpetas de los worktrees que elimina.

Fuera de la cuota, solo se borran carpetas huérfanas, y nunca los DerivedData de un proyecto que sigue existiendo, nunca las cachés compartidas de Xcode (`CompilationCache.noindex`, `ModuleCache.noindex`, …) y nunca una carpeta cuyo proyecto está en un volumen no montado. Taxilane busca los DerivedData en la ubicación por defecto de Xcode o en la personalizada de sus preferencias.

### Cuota de DerivedData

El DerivedData crece con cada worktree en el que un agente compila, así que Taxilane mantiene las carpetas dentro de una cuota, elegida en Preferencias > Recursos:

- **Automática**, la opción por defecto: una cuarta parte del espacio que DerivedData podría usar en su disco (el espacio libre más lo que ya ocupa DerivedData), entre 20 y 200 GB. Con 100 GB libres y 60 GB de DerivedData, la cuota es de 40 GB. Se calcula cada vez que se aplica la cuota; si no se puede leer el espacio libre, no se libera nada y la vista dice que la cuota es desconocida.
- **Tamaño fijo**: un número de gigabytes.
- **Sin cuota**: no se libera nada para respetar una cuota; solo se borran las huérfanas, cuando lo pides.

La cuota es un ajuste de la máquina, no forma parte de los perfiles de capacidad y nunca se lee del repositorio. Los ajustes guardados antes de que existiera la cuota automática conservan su tamaño fijo si lo tenían y, si no, pasan a Automática.

Cuando las carpetas suman más que la cuota, Taxilane libera primero las carpetas huérfanas y después las de los worktrees que no están en uso, de la menos a la más recientemente accedida, y se detiene en cuanto el total cabe. Un worktree está en uso mientras su agente trabaja o está bloqueado, o su carpeta se accedió hace menos de una hora. Nunca se liberan las carpetas de otros proyectos, las de volúmenes no disponibles ni la caché de compilación; si solo quedan esas, la vista dice que la cuota sigue superada y nombra los worktrees en uso. La app aplica la cuota cada vez que se han medido los tamaños de las carpetas, y muestra el uso frente a la cuota (marcada como "automática" si lo es), también en la barra lateral, y las carpetas que liberó hasta que cierres el aviso. `taxilane xcode trim` la aplica desde la línea de comandos.

```bash
taxilane xcode                               # carpetas de DerivedData de este repositorio con sus paquetes, huérfanas y cachés compartidas
taxilane xcode clean                         # borrar las carpetas huérfanas
taxilane xcode clean --swift-build           # borrar las carpetas .build de los worktrees que no están en uso
taxilane xcode trim [--dry-run]              # liberar carpetas hasta que el DerivedData quepa en la cuota
taxilane clean --yes --delete-derived-data   # borrarlas también tras eliminar worktrees
```

### Caché de compilación

`compilationCache` es opcional. Con él, Taxilane escribe un `~/.taxilane/xcode/compilation-cache.xcconfig` de máquina que activa la caché de compilación de Xcode con prefix mapping de Swift y Clang, y el entorno de cada worktree recibe `XCODE_XCCONFIG_FILE` apuntando a él, así que el primer `xcodebuild` de un worktree nuevo reutiliza lo que los demás ya compilaron (en un proyecto de prueba, de 16,5 s a 1,8 s). La sección muestra el tamaño de la caché de compilación compartida, que Xcode hace crecer sin que Taxilane la limite.

- Necesita Xcode 26 o posterior y ayuda a proyectos `.xcodeproj` y `.xcworkspace`; los paquetes Swift no reutilizaron nada entre worktrees.
- Llega a los agentes como cualquier [variable por worktree](../agents.md#entorno-por-worktree). Un `XCODE_XCCONFIG_FILE` que pongas tú en esa shell se sustituye; decláralo en `env` y tendrá prioridad sobre el del provider.
- Xcode abierto desde el Dock no hereda la shell del agente. Pon los ajustes de build en el proyecto si también quieres la caché ahí.

### Paquetes Swift y cachés de paquetes

Xcode resuelve los paquetes Swift de un proyecto dentro de su carpeta de DerivedData (`SourcePackages`), así que cada worktree tiene sus propios checkouts, que cuentan en la cuota y desaparecen con la carpeta. Salen de la caché de repositorios compartida de Xcode, así que un worktree nuevo los resuelve sin red. La sección y `taxilane xcode` muestran cuánto de la carpeta de cada worktree son paquetes ("App.xcodeproj · paquetes 800 MB"), medido y recordado junto al tamaño de la carpeta; los checkouts no se comparten entre worktrees.

Las cachés de paquetes compartidas, la de SwiftPM (`~/Library/Caches/org.swift.swiftpm`) y la de CocoaPods (`~/Library/Caches/CocoaPods`), se muestran debajo de la caché de compilación cuando existen. Como ella, no cuentan en la cuota y Taxilane nunca las borra; solo se miden sus ubicaciones por defecto.

### Builds de paquetes Swift

Un repositorio que es un paquete Swift (un `Package.swift` en la carpeta principal del worktree) compilado con `swift build` deja una carpeta `.build` en cada worktree, que el DerivedData de Xcode no cubre. Con el provider de Xcode declarado, Taxilane lee también la carpeta `.build` de cada worktree: la sección la lista como una fila de su worktree ("TASK-123 · .build", con sus paquetes de `.build/checkouts` y `.build/repositories`), y `taxilane xcode` por su ruta. Su último acceso es la última vez que un build escribió en ella, y su tamaño se mide y se recuerda como el de una carpeta de DerivedData.

Las carpetas `.build` cuentan en la cuota de DerivedData, y la cuota las libera como el DerivedData de un worktree que no está en uso, de la compilada hace más tiempo a la más reciente. "Borrar .build sin uso" en la sección, y `taxilane xcode clean --swift-build`, borran en el acto las carpetas `.build` de los worktrees que no están en uso; el siguiente `swift build` las vuelve a crear. Una carpeta `.build` nunca queda huérfana: eliminar un worktree la elimina con el resto de sus ficheros.

### CocoaPods

La carpeta `Pods` de un proyecto CocoaPods suele estar ignorada por Git, así que un worktree nuevo no compila hasta que se ejecuta `pod install`. Activa `cocoaPods` y Taxilane da a cada worktree nuevo o provisionado los pods del repositorio base:

```json
{ "providers": { "xcode": { "cocoaPods": true } } }
```

Por cada `Podfile.lock` versionado en Git, a cualquier profundidad, cuyo worktree aún no tenga `Pods`, Taxilane lo compara con el `Pods/Manifest.lock` de la base, la misma comprobación que hace la fase de build "Check Pods Manifest.lock" de CocoaPods. Si coinciden, el `Pods` de la base se clona en el worktree con copy-on-write de APFS (`cp -c`): es instantáneo y no ocupa disco hasta que cambia un fichero. Si no coinciden, la base nunca ejecutó `pod install` o el volumen no puede clonar, no se copia nada (nunca una copia completa lenta) y `taxilane new` (también cuando crea un grupo multirepo), `taxilane provision` y el hook de creación de worktrees dicen qué carpetas necesitan `pod install` y por qué, con el mismo aviso que el mensaje de la app de escritorio al crear un worktree o un cambio multirepo. Su JSON (`pods`) además lista las carpetas cuyos pods se clonaron, que el texto omite. Los pods se preparan después de copiar los ficheros y antes de los comandos post-creación, así que un `pod install` declarado ahí los encuentra en su sitio; un problema con los pods nunca hace fallar el worktree.

## Flutter

Un worktree recién creado de un repositorio Flutter no compila: `.dart_tool/`, `android/local.properties` (con el `flutter.sdk` que necesita la build de Android), `ios/Flutter/Generated.xcconfig` e `ios/.symlinks` están ignorados por Git y solo aparecen tras `flutter pub get`. Activa el provider de Flutter y Taxilane lo ejecuta en cada worktree nuevo o provisionado:

```json
{ "providers": { "flutter": {}, "gradle": {}, "emulator": {}, "ios-simulator": {}, "xcode": { "cocoaPods": true } } }
```

`flutter pub get` se ejecuta en la carpeta principal del worktree después de copiar los ficheros y preparar los pods, y antes de los comandos post-creación, así que un `dart run build_runner build` declarado ahí encuentra los paquetes resueltos. Se ejecuta tanto si el repositorio está aprobado como si no: el comando lo fija Taxilane y no ejecuta código del repositorio. Con la caché de pub caliente se resuelve sin red en segundos. `taxilane new`, `taxilane provision` y el hook de creación de worktrees informan del resultado (`flutter.pubGet` en su JSON). Si falla, porque `flutter` no está en el `PATH`, no se puede descargar un paquete o por cualquier otra cosa, el worktree se conserva y el informe dice que aún hace falta `flutter pub get` y por qué. La app de escritorio abierta desde Finder no hereda el `PATH` de la shell: encuentra Flutter instalado con Homebrew, pero no siempre un SDK descomprimido a mano en otro sitio.

- **FVM.** Cuando el repositorio tiene `.fvmrc`, Taxilane ejecuta `fvm flutter pub get`, para usar la versión que fija el repositorio. Una versión que no está instalada se informa como `flutter pub get` pendiente.
- **Los demás providers hacen el resto.** La build de Android de Flutter es una build de Gradle normal en `android/`, así que el provider [`gradle`](#gradle) se encarga de sus daemons, su caché y su memoria, y el provider [`emulator`](#emulador-de-android) de sus dispositivos. `xcodebuild`, que Flutter ejecuta para iOS, escribe DerivedData que el provider [`xcode`](#xcode) atribuye al worktree, y el provider [`ios-simulator`](#simulador-de-ios) le da un simulador. La [detección de stacks](#deteccion-de-stacks) los sugiere todos para un proyecto creado con la plantilla de Flutter.
- **Dispositivos.** Flutter no lee `ANDROID_SERIAL`, y los dispositivos de otros worktrees también están conectados, así que `flutter run` sin `-d` pregunta o elige el equivocado. Arranca el dispositivo del worktree con `taxilane emulator start` o `taxilane simulator start` y pásalo explícitamente: `flutter run -d "$ANDROID_SERIAL"` o `flutter run -d "$IOS_SIMULATOR_UDID"`, y lo mismo con `flutter test integration_test` y `flutter drive`. Nunca lances emuladores con `flutter emulators --launch`, que arranca uno fuera del pool de Taxilane. El hook `SessionStart` se lo dice a Claude, nombrando solo los providers de dispositivo que declara el repositorio, y `fvm flutter` cuando tiene `.fvmrc`.
- **CocoaPods.** Con `cocoaPods` activado, un worktree nuevo recibe los pods del repositorio base junto al `ios/Podfile.lock` versionado. La primera build de Flutter en ese worktree aún ejecuta `pod install` por su cuenta, porque lo decide a partir de una huella que guarda en `build/`; con los pods ya en su sitio no descarga nada. Un aviso de "necesita `pod install`" también lo resuelve la propia build de Flutter.
- **Puertos.** `flutter run` enlaza su VM service y DevTools a puertos libres que elige él, así que los worktrees no chocan. Si el repositorio fija el puerto del servidor web, reserva uno por worktree con `env` y pásalo: `"env": { "FLUTTER_WEB_PORT": "${port}" }` y `flutter run -d chrome --web-port "$FLUTTER_WEB_PORT"`.
- `build/` y `.dart_tool/` siguen siendo de cada worktree: guardan rutas absolutas y el estado incremental del compilador. La caché de pub (`~/.pub-cache`) ya la comparten todos los worktrees.

## Node

Un worktree recién creado de un repositorio Node no arranca: `node_modules` está ignorado por Git, así que todos los scripts, los test runners y los servidores de desarrollo fallan hasta que se instalan las dependencias. Activa el provider de Node y cada worktree nuevo o provisionado las recibe:

```json
{ "providers": { "node": {} } }
```

- **Gestor de paquetes.** Taxilane lo encuentra por el lockfile de la carpeta principal del repositorio: `package-lock.json` o `npm-shrinkwrap.json` (npm), `pnpm-lock.yaml` (pnpm), `yarn.lock` (Yarn) o `bun.lock`/`bun.lockb` (bun). Si hay varios lockfiles, decide `packageManager` en `package.json`; si no, pnpm, Yarn, bun y npm, en ese orden. Un repositorio sin lockfile se informa como pendiente de dependencias y no se ejecuta nada.
- **Clonadas cuando la base coincide.** En macOS, cuando el lockfile del worktree es igual al del repositorio base y la base se instaló después del último cambio de su lockfile (`node_modules/.package-lock.json` de npm, `node_modules/.modules.yaml` de pnpm, `node_modules/.yarn-integrity` o `.yarn-state.yml` de Yarn), cada `node_modules` ignorado de la base se clona con copy-on-write. Tarda segundos, no ocupa disco extra hasta que cambian los ficheros y no ejecuta nada. Si un clon falla, se borran los clones hechos hasta entonces y las dependencias se instalan.
- **Instaladas si no, una vez aprobado el repositorio.** Cuando no se pueden clonar (la rama cambió el lockfile, la base no está instalada, bun o Yarn Plug'n'Play, Linux o Windows), Taxilane ejecuta en el worktree `npm ci`, `pnpm install --frozen-lockfile`, `yarn install --immutable` (Yarn Berry, con `.yarnrc.yml`) o `yarn install --frozen-lockfile`, o `bun install --frozen-lockfile`. Instalar ejecuta los scripts del repositorio y de sus dependencias, así que solo ocurre cuando el repositorio está [aprobado](configuration.md#aprobar-un-repositorio): declarar `node` hace que la aprobación lo cubra, y los diálogos de aprobación y `taxilane trust` lo dicen. Hasta entonces el informe dice que faltan las dependencias y qué comando ejecutar.
- **Workspaces.** Los workspaces de npm, pnpm, Yarn y bun tienen un solo lockfile en la raíz, así que el único clon cubre el `node_modules` de cada paquete, y la única instalación en la raíz los llena. Los proyectos Node independientes en subcarpetas, cada uno con su lockfile, aún no se preparan: declara sus instalaciones como comandos post-creación.
- **Orden e informes.** Las dependencias se preparan después de copiar los ficheros, preparar los pods y `flutter pub get`, y antes de los comandos post-creación, así que un `npm run build` declarado ahí las encuentra. Un worktree que ya tiene `node_modules` se deja como está. `taxilane new`, `taxilane provision` y el hook de creación de worktrees informan del resultado (`node.dependencies` en su JSON). Una instalación fallida (el gestor no está en el `PATH`, el lockfile no cuadra con `package.json`) conserva el worktree y dice por qué.
- **Puertos.** Da a los servidores de desarrollo un puerto por worktree con `env`, como `"env": { "PORT": "${port}" }`, y arráncalos con esa variable en vez de con un puerto fijo.
- **Después de un clon.** Los ficheros que generan en `node_modules` los propios scripts del repositorio (un cliente de Prisma, por ejemplo) vienen del checkout de la base; vuelve a ejecutar el generador cuando la rama cambió sus fuentes. El hook `SessionStart` le dice a Claude que reinstale con el gestor del repositorio cuando cambien `package.json` o el lockfile, y que nunca enlace ni copie `node_modules` de otro worktree.
- `taxilane doctor` comprueba `node` y el gestor del lockfile (solo `bun` con bun).

## Python

Un worktree recién creado de un repositorio Python no funciona: Git ignora su entorno virtual, así que los tests, los scripts y los servidores de desarrollo fallan hasta que alguien lo vuelve a crear. Activa el provider de Python y cada worktree nuevo o reaprovisionado tiene su propio `.venv`:

```json
{ "providers": { "python": {} } }
```

- **Herramienta según la carpeta principal.** `uv.lock` indica uv, `poetry.lock` indica Poetry y `requirements.txt` indica pip, en ese orden cuando hay varios (un repositorio Poetry que exporta un `requirements.txt` se instala con Poetry). Un repositorio sin ninguno se informa como pendiente de entorno, sin escribir ningún lockfile.
- **Creado, nunca clonado.** Un entorno virtual guarda rutas absolutas a la carpeta que lo creó: `bin/activate`, la primera línea de los scripts y la instalación editable del propio proyecto apuntan allí. Una copia del `.venv` de la base haría que el worktree ejecutara el código de la base, así que la herramienta crea el entorno de cada worktree: `uv sync --locked`, `poetry install --no-interaction` con `POETRY_VIRTUALENVS_IN_PROJECT=true` para que Poetry lo deje en el worktree, o `python3 -m venv .venv` seguido de `.venv/bin/python -m pip install -r requirements.txt` (`python` y `.venv\Scripts\python.exe` en Windows). Ninguno reescribe el lockfile. uv llena el entorno desde su caché, así que un segundo worktree tarda segundos.
- **Solo con el repositorio aprobado.** Instalar compila el proyecto y los paquetes de código fuente, lo que ejecuta sus scripts de compilación, así que solo ocurre cuando el repositorio está [aprobado](configuration.md#aprobar-un-repositorio): declarar `python` hace que la aprobación lo cubra, y los diálogos de aprobación y `taxilane trust` lo dicen. Hasta entonces el informe dice que falta el entorno y qué comandos ejecutar.
- **Ignorado y nunca a medias.** `.venv` recibe un `.gitignore` que ignora todo su contenido cuando la herramienta no lo escribe, así el worktree queda limpio. Cuando un paso falla, se borra el `.venv` que creó para que el siguiente `taxilane provision` lo intente de nuevo; el worktree se conserva y el informe dice por qué (la herramienta no está en el `PATH`, el lockfile no coincide con `pyproject.toml`).
- **Orden e informes.** El entorno se prepara después de las dependencias de Node y antes de los comandos post-creación, así un `uv run python manage.py migrate` declarado allí lo encuentra. Un worktree que ya tiene `.venv` se deja como está. `taxilane new`, `taxilane provision` y el hook de creación de worktrees informan del resultado (`python.environment` en su JSON).
- **Tu propia configuración.** Si tu shell define `UV_PROJECT_ENVIRONMENT`, uv pone el entorno allí en lugar de en `.venv`, y cada provision vuelve a sincronizar. Un repositorio Poetry con `virtualenvs.create = false` instala en el Python que ejecuta Poetry; no declares el provider en él.
- **Puertos.** Da a los servidores de desarrollo un puerto por worktree con `env`, como `"env": { "PORT": "${port}" }`, y arráncalos con esa variable en lugar de un puerto fijo.
- El hook `SessionStart` indica a Claude que sincronice el entorno con la herramienta del repositorio cuando cambien sus archivos de dependencias, y que nunca enlace ni copie `.venv` de otro worktree.
- `taxilane doctor` comprueba `uv` en un repositorio uv, el intérprete de Python y `poetry` en Poetry, y el intérprete en pip.
