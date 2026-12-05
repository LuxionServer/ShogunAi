# Uso con agentes

Cada vez más agentes de IA crean sus propios worktrees. Estas recetas hacen que los worktrees que crean queden listos para compilar, con los archivos que tu repositorio declara en `.taxilane.json` (y `.worktreeinclude`) y los archivos locales de tu proyecto, y que sigan visibles y se puedan limpiar desde Taxilane. Todas necesitan el [comando `taxilane`](guide/cli.md) en el `PATH` (ver [Instalación](guide/installation.md#el-comando-taxilane)).

## Entorno por worktree

Un worktree aísla ficheros, no puertos. Cuando el repositorio declara variables en `.taxilane.json`, cada worktree recibe sus propios valores:

```json
{
  "env": {
    "PORT": "${port}",
    "API_URL": "http://localhost:${port:api}",
    "APP_SUFFIX": "-${worktree}"
  },
  "envFile": ".env.taxilane"
}
```

- `${port}` reserva un puerto para esa variable y `${port:<clave>}` uno compartido por todas las variables que usan la clave. Los puertos empiezan en 20000, no se repiten entre los worktrees del repositorio, están libres al reservarse y no cambian después. Se guardan en la carpeta que Git tiene para el worktree, así que al eliminarlo se liberan.
- `${worktree}` es el nombre de la carpeta del worktree; `$$` es un `$` literal.
- `taxilane env` imprime las variables del worktree actual como líneas `export` (`--format dotenv` o `json` para otras herramientas), así que `eval "$(taxilane env)"` las define en una shell.
- `envFile` (opcional) se escribe en cada worktree al crearlo o provisionarlo, en formato dotenv, para las herramientas que leen uno. Nunca se escribe sobre un fichero que Git versiona, así que añádelo a `.gitignore`.

En repositorios Android, `"providers": { "emulator": {} }` añade `ANDROID_SERIAL=emulator-<puerto>` al entorno de cada worktree, así que `./gradlew installDebug`, `connectedAndroidTest` y los comandos `adb` sin más solo usan el emulador de ese worktree. El servidor de adb sí es compartido por todos los worktrees, así que un agente nunca debe reiniciarlo (`adb kill-server`) ni forzar un dispositivo con `-s`, `-e` o `-d`; el hook `SessionStart` se lo dice a Claude. Los agentes lo arrancan con `taxilane emulator start` (espera a que el emulador termine de arrancar); los ajustes de AVD y ventana están en [Providers › Emulador de Android](guide/providers.md#emulador-de-android). Del mismo modo, `"providers": { "ios-simulator": {} }` da a cada worktree su propio simulador de iOS e `IOS_SIMULATOR_UDID`; los agentes lo arrancan con `taxilane simulator start` y compilan con `xcodebuild -destination "id=$IOS_SIMULATOR_UDID"`, y los tests KMP lo usan cuando el script de build (o el init script de la máquina) lo pasa a `device` ([Providers › Tests de KMP](guide/providers.md#tests-de-kmp)). En macOS, `"providers": { "desktop-app": { "module": ":desktopApp" } }` permite a los agentes comprobar una app de Compose Desktop sin computer use: `taxilane headless start` ejecuta oculta la app del worktree, el servidor MCP de Compose Hot Reload la maneja y `taxilane headless capture` la muestra ([Comprobar una app de escritorio en segundo plano](guide/headless-app.md)). Lo que aún necesita el escritorio real se maneja con computer use de agente en agente: en cualquier repositorio, el agente pide antes el turno del escritorio de la máquina con `taxilane desktop acquire --wait` y lo devuelve con `taxilane desktop release` ([`desktop`](guide/cli.md#desktop)). Cuando una tarea necesita hardware real o un modelo concreto, un agente de un repositorio con el provider del emulador o del simulador de iOS toma prestado uno de los teléfonos o tabletas conectados a la máquina con `taxilane device acquire` (`--wait` en segundo plano cuando no hay ninguno libre), pasa `TAXILANE_ANDROID_DEVICE_SERIAL` o `TAXILANE_IOS_DEVICE_UDID` a sus herramientas de forma explícita y lo devuelve con `taxilane device release`; los dispositivos conectados están prestados a los agentes hasta que los retiras ([Providers › Dispositivos físicos](guide/providers.md#dispositivos-fisicos)).

En repositorios Gradle, los ajustes del provider de Gradle (`"providers": { "gradle": { "daemonMaxHeap": "2g", "idleTimeoutMinutes": 30 } }`) añaden el mismo `GRADLE_OPTS` al entorno de cada worktree, así que los daemons que arrancan las builds de los agentes usan ese heap y ese timeout de inactividad en vez de los de `gradle.properties`, y se pueden compartir entre worktrees. Sustituye un `GRADLE_OPTS` que ya tuviera la shell y no llega a las builds lanzadas desde un IDE ([Providers › Memoria y vida de los daemons por worktree](guide/providers.md#memoria-y-vida-de-los-daemons-por-worktree)).

En repositorios Xcode, `"providers": { "xcode": { "compilationCache": true } }` añade `XCODE_XCCONFIG_FILE` al entorno de cada worktree, apuntando a un `.xcconfig` de máquina que activa la caché de compilación con prefix mapping, así que el primer `xcodebuild` de un agente en un worktree nuevo reutiliza lo que otros worktrees ya compilaron. Sustituye un `XCODE_XCCONFIG_FILE` que ya tuviera la shell, no llega a Xcode abierto desde el Dock y no ayuda a los paquetes Swift. Con `"cocoaPods": true`, un worktree nuevo recibe clonados los pods de CocoaPods del repositorio base cuando su `Podfile.lock` coincide, y `taxilane new` (también para un grupo multirepo), `taxilane provision` y la app de escritorio nombran, con el mismo aviso, las carpetas que aún necesitan `pod install`. Los agentes pueden consultar los DerivedData con `taxilane xcode` y borrar las carpetas huérfanas con `taxilane xcode clean` ([Providers › Xcode](guide/providers.md#xcode)).

En repositorios Flutter, `"providers": { "flutter": {} }` ejecuta `flutter pub get` (`fvm flutter pub get` con `.fvmrc`) en cada worktree nuevo o provisionado, para que compile a la primera. Flutter no lee `ANDROID_SERIAL`, así que el hook `SessionStart` le dice a Claude que arranque antes el dispositivo del worktree y lo pase siempre con `flutter run -d "$ANDROID_SERIAL"` o `-d "$IOS_SIMULATOR_UDID"`, y que nunca lance emuladores con `flutter emulators --launch` ([Providers › Flutter](guide/providers.md#flutter)).

Cuando el CLI `android` de Google está instalado, el hook `SessionStart` de un repositorio con el provider de emulador le dice a Claude que pase `--device "$ANDROID_SERIAL"` a `android run`, `install`, `layout`, `screen` e `input`, que nunca arranque ni pare emuladores con `android emulator` y que pase `--no-metrics` salvo que hayas activado sus métricas. Taxilane nunca ejecuta `android init` ([Providers › El CLI de Android de Google](guide/providers.md#el-cli-de-android-de-google)).

Las recetas de abajo muestran cómo recibe cada agente estas variables.

## Aprobar un repositorio

Los hooks de agentes y el plugin de Herdr no pueden preguntarte nada, así que nunca ejecutan los comandos `hooks.postCreate` de un repositorio, ni entregan las variables que declara en `env` ni escriben su `envFile`, hasta que los hayas aprobado en este equipo: provisionan el worktree, los omiten e imprimen una nota por la salida de error que nombra `taxilane trust`. Ejecútalo una vez en cada repositorio de confianza:

```bash
taxilane trust        # muestra los comandos, las variables y el archivo de entorno, y pregunta
taxilane trust --yes  # aprueba sin preguntar
```

Después los hooks los ejecutan y entregan, hasta que cambien los comandos o las variables del repositorio; entonces vuelves a aprobar. Detalles: [Aprobar un repositorio](guide/configuration.md#aprobar-un-repositorio).

## Claude Code

El hook `WorktreeCreate` de Claude Code **sustituye** su propia creación de worktrees para `claude --worktree`, `EnterWorktree`, los subagentes con `isolation: "worktree"` y las sesiones en segundo plano. Un solo comando lo apunta a `taxilane`, junto con `WorktreeRemove` para que la limpieza también pase por Taxilane, y con los hooks que informan del estado del agente ([más abajo](#estados-de-los-agentes-fuera-de-herdr)):

```bash
taxilane hooks install
```

Muestra lo que va a añadir a tu `~/.claude/settings.json` y pregunta antes de escribir; `--yes` se salta la pregunta. El resto de tus ajustes y hooks se conserva, ejecutarlo otra vez no cambia nada y, tras actualizar Taxilane, solo añade o reemplaza los hooks que cambiaron. `taxilane hooks install --project` escribe en su lugar el `.claude/settings.json` del repositorio (compartido con el equipo), `taxilane hooks status` dice si están instalados, desactualizados o ausentes y `taxilane hooks uninstall` los quita. La app de escritorio hace lo mismo desde Ajustes › Claude Code, con "Instalar", "Actualizar" y "Quitar", y lo sugiere una vez cuando encuentra un agente Claude sin estado conocido. Se respeta `CLAUDE_CONFIG_DIR`. Un archivo de ajustes que no sea JSON válido nunca se sobrescribe.

Los hooks que instala, todos de tipo `command`:

| Evento | Comando |
|---|---|
| `WorktreeCreate` | `taxilane hook worktree-create` |
| `WorktreeRemove` | `taxilane hook worktree-remove` |
| `SessionStart` | `taxilane hook session-start` |
| `UserPromptSubmit`, `Notification`, `Stop`, `SessionEnd` | `taxilane hook agent-state` |
| `PreToolUse`, para los comandos `Bash` que mencionan `computer` (`"if": "Bash(*computer *)"`) | `taxilane hook desktop-turn` |
| `PreToolUse`, para las herramientas de computer use de Claude que actúan sobre el escritorio (clics, escritura, teclas, desplazamiento, abrir una app, escribir el portapapeles, lotes) | `taxilane hook desktop-turn` |

Los hooks ejecutan `taxilane`, así que debe estar en el `PATH` del shell desde el que ejecutas Claude Code. En la app de escritorio, Preferencias y el aviso de hooks del tablero muestran este requisito junto a "Instalar", lo mantienen desactivado hasta que el comando esté disponible y ofrecen "Instalar herramienta de línea de comandos" (consulta [El comando `taxilane`](guide/installation.es.md#el-comando-taxilane)).

Qué pasa entonces:

- `claude -w TASK-123` le pide el worktree a `taxilane`. Se crea en `feature/TASK-123` dentro de la carpeta de worktrees de tu proyecto de Taxilane, o en `.claude/worktrees/` (donde los pone normalmente Claude Code) si el repositorio no tiene proyecto, y se provisiona. Claude Code arranca la sesión dentro.
- Ejecutar otra vez `claude -w TASK-123` reutiliza ese worktree.
- Cuando Claude Code elimina el worktree (eliges eliminarlo al salir, o no tenía cambios), `taxilane` lo elimina y borra su rama solo si está mergeada; una rama con trabajo se conserva.
- Con este hook Claude Code deja de procesar `.worktreeinclude` por su cuenta; lo lee Taxilane, así que sus archivos se siguen copiando.
- `SessionStart` añade las variables `env` del worktree al `CLAUDE_ENV_FILE` de la sesión, así que todos los comandos Bash que ejecuta Claude las ven (`$PORT`), y le dice a Claude qué variables tiene este worktree, sin sus valores. Solo lo hace en un repositorio registrado como proyecto, y solo entrega las variables declaradas cuando el repositorio está aprobado; mientras están pendientes de aprobación, las nombra y le dice a Claude que te pida revisarlas con `taxilane trust` en vez de aprobarlas él. También le da a la sesión las [reglas de flujo de Taxilane](#reglas-de-flujo-de-taxilane): una lista corta adaptada a donde se ejecuta, que incluye cómo arrancar el emulador o el simulador de iOS cuando el repositorio usa esos providers. Sus reglas de flujo llegan a cualquier sesión que arranque dentro de un worktree o del checkout principal de un repositorio Git, también sin `--worktree` y también cuando el repositorio no declara `env` (entonces no hay línea de variables y no se escribe nada en `CLAUDE_ENV_FILE`).

Claude Code solo ejecuta los hooks de proyecto de un repositorio cuando has aceptado confiar en su carpeta. Si los hooks están en el `.claude/settings.json` del repositorio y nunca has ejecutado `claude` ahí, `claude -w` se detiene con "Workspace trust not yet accepted": ejecuta `claude` una vez en el repositorio, acepta el diálogo de confianza y vuelve a intentarlo. Los hooks de `~/.claude/settings.json` no lo necesitan en los repositorios en los que ya confías.

El worktree nuevo parte del HEAD del worktree donde se ejecuta Claude Code (el commit actual del checkout principal si empiezas ahí), como `taxilane new`, y el ajuste `worktree.baseRef` de Claude Code no se aplica. Comprobado con Claude Code 2.1.306.

### Estados de los agentes fuera de Herdr

Los hooks `agent-state` registran si cada sesión de Claude está trabajando (`UserPromptSubmit`), bloqueada (`Notification`, por ejemplo un permiso), terminada (`Stop`, o una `Notification` que avisa de que el prompt lleva inactivo) o cerrada (`SessionEnd`). La app de escritorio y `taxilane status` muestran ese estado para los agentes Claude sin Herdr, y un agente bloqueado o terminado pone su worktree en "Esperándote".

- Cada sesión es un archivo pequeño en la carpeta Git propia del worktree (`<git-dir>/taxilane/agent-sessions/`), así que nunca aparece como un cambio, no se copia a otros worktrees y desaparece con el worktree.
- Un registro cuenta solo mientras su proceso de Claude sigue en marcha; los que deja un cierre abrupto se ignoran y se borran.
- Conceder un permiso no dispara ningún hook. Una sesión bloqueada cuyo transcript se escribe después se lee como trabajando, así que el estado sigue a la concesión del permiso.
- Cuando Herdr u [Orca](#orca) también informan del agente, se usa su estado.
- Cuando ni los hooks, ni Herdr ni Orca dan estado a un agente Claude, Taxilane toma el que el propio Claude Code guarda para cada sesión viva en su registro (`~/.claude/sessions/`): ocupada como trabajando, esperando como bloqueado, e inactiva como terminado tras un turno o como inactivo antes del primero. También se muestra con `stateSource` `claude-code`.
- Los demás agentes (Codex, Gemini…) no tienen esos hooks y se muestran sin estado salvo que Herdr los informe.
- Cuando la sesión que tiene el [turno del escritorio](guide/cli.md#desktop) termina su respuesta (`Stop`) o acaba (`SessionEnd`), el turno se libera para el siguiente agente que espera.
- Estas sesiones registradas también protegen el emulador y el simulador de un worktree: una sesión trabajando renueva la concesión del dispositivo y nunca se le libera por debajo, mientras que una bloqueada se libera la última. Los estados de Herdr no se usan para esto. Ver [Providers](guide/providers.md).

## Herdr

[Herdr](https://herdr.dev) es un multiplexor de terminal para agentes de IA: mantiene sus sesiones en segundo plano y muestra cuál está trabajando, bloqueado o ha terminado. Herdr ejecuta los agentes y Taxilane crea y prepara los worktrees en los que trabajan.

**Flujo recomendado.** Crea el worktree desde Taxilane (la app de escritorio o `taxilane new`), para que quede en la carpeta de worktrees del proyecto, provisionado, con sus puertos y su entorno. Después usa la acción "Abrir en Herdr" de su fila en la app de escritorio: Herdr lo abre como worktree de su repositorio, agrupado bajo el espacio del repositorio como su propio "Open worktree…", enfocado, con un único panel cuya shell ya tiene el entorno del worktree (`PORT`, `ANDROID_SERIAL`, …, todo lo que imprime `taxilane env`), y ejecuta ahí el comando del agente del proyecto, el mismo que copia "Copiar comando". Si Herdr ya tiene ese worktree abierto con un agente en marcha, la acción solo enfoca el panel de ese agente y no escribe nada; si el espacio de trabajo está abierto pero su agente ya no está, arranca el agente en un panel nuevo de ese espacio de trabajo con el mismo entorno y no toca los demás paneles. Cada vez que escribe el comando del agente espera hasta 10 segundos a que Herdr lo detecte, y si no, informa de un error que nombra el panel y el comando. El servidor de Herdr tiene que estar en marcha (`herdr`); la acción llama directamente a `herdr` y no necesita `taxilane` en ningún `PATH`. Desde una terminal, o desde un agente, `taxilane open <id de tarea> --herdr` hace lo mismo (`--agent <nombre>` elige otro de los agentes del proyecto).

**Estados de los agentes.** Mientras Herdr está en ejecución, la app de escritorio y `taxilane status` muestran el estado que Herdr informa de cada agente de un worktree: trabajando, bloqueado (esperándote, por ejemplo ante una petición de permiso), terminado o inactivo. Un worktree cuyo agente está bloqueado o terminado aparece en "Esperándote", y "Abrir en Herdr" enfoca el panel de ese agente en lugar de solo abrir el workspace. Los agentes que ve Herdr cuentan como en ejecución aunque la lista de procesos no los vea, así que la limpieza conserva sus worktrees. Si Herdr no está instalado o su servidor no está en marcha, los agentes se muestran sin estado y no se informa de ningún error; tras un fallo, Taxilane consulta a Herdr como mucho cada 30 segundos.

No uses el "New worktree" de Herdr (ni `herdr worktree create`) en proyectos de Taxilane: Herdr coloca siempre esos checkouts en su propia carpeta (`~/.herdr/worktrees/<repo>/<rama>`, o el `[worktrees] directory` de su `config.toml`), fuera de la carpeta de worktrees del proyecto, y Taxilane los muestra con el origen Herdr.

**Camino de rescate: el plugin de Taxilane para Herdr.** Para los worktrees que se creen desde Herdr de todos modos, por error o porque un agente usa la API de Herdr, instala una vez el plugin:

```bash
herdr plugin install CiroFeliu/Taxilane/integrations/herdr
```

El plugin se instala desde la rama por defecto del repositorio, `main`, que solo recibe código publicado, así que coincide con el `taxilane` publicado. El manifiesto y las notas del plugin están en [`integrations/herdr/`](https://github.com/CiroFeliu/Taxilane/tree/main/integrations/herdr) en el repositorio. En cada worktree que crea Herdr ejecuta `taxilane hook herdr`, que lo provisiona igual que `taxilane provision`: ficheros de `.taxilane.json` y `.worktreeinclude`, los ficheros locales de tu proyecto, puertos reservados y `envFile`. Cuando el repositorio tiene un proyecto de Taxilane y el worktree queda fuera de su carpeta de worktrees, además muestra una notificación de Herdr que lo avisa y recomienda crear los worktrees desde Taxilane.

El plugin también escucha `worktree.removed`: cuando quitas un worktree desde Herdr ("Remove worktree" o `herdr worktree remove`) en un repositorio con un proyecto de Taxilane, `taxilane hook herdr` borra su rama si Git la considera mergeada, y la conserva si no, igual que al eliminarlo desde Taxilane. Ejecuta `herdr plugin update` para tenerlo en una instalación existente.

En el otro sentido no hace falta el plugin: eliminar un worktree desde Taxilane (la acción de eliminar de la fila, "Limpiar", `taxilane clean --yes` o la eliminación de Claude Code) también cierra su workspace de Herdr, y el agente que se ejecuta en él, una vez eliminado el worktree. Los diálogos avisan antes de qué worktrees están abiertos en Herdr; si Herdr no está instalado o en marcha no cambia nada, y si falla el cierre del workspace la eliminación sigue contando y un aviso muestra el mensaje de Herdr.

- El plugin ejecuta `taxilane`, así que tiene que estar en el `PATH` de la shell desde la que arrancas Herdr (el servidor en segundo plano de Herdr conserva el entorno de esa shell; reinícialo con `herdr server stop` después de instalar `taxilane`). `herdr plugin log` muestra cada ejecución con los ficheros copiados, o el error.
- Herdr abre el workspace nuevo un instante antes de que se ejecute el plugin; un agente que arranques al momento podría encontrarse los ficheros todavía copiándose.
- El plugin no escribe nada en la shell del workspace nuevo. Sus variables llegan a los agentes por los caminos de siempre: el hook `SessionStart` de Claude Code de arriba, el `envFile` o `direnv` (ver más abajo).

## Orca

[Orca](https://onorca.dev) es una app de escritorio para ejecutar agentes de programación en worktrees: lista los worktrees de cada repositorio, abre terminales en ellos y muestra qué agente está trabajando, esperando o ha terminado. Orca es opcional: sin él no cambia nada. Taxilane funciona con Orca 1.4.243 o posterior, que busca como `orca` (`~/.local/bin`, `/opt/homebrew/bin`, `/usr/local/bin`, el bundle de la app en macOS y luego el `PATH`) o, en Linux, solo como `orca-ide`, porque allí `orca` suele ser el lector de pantalla de GNOME.

**Flujo recomendado.** Crea el worktree desde Taxilane y usa "Abrir en Orca" en su detalle o en el menú contextual de su fila, o `taxilane open <task id> --orca` desde una terminal o un agente (`--agent <nombre>` elige otro de los agentes del proyecto). Taxilane:

- arranca Orca si no está abierto y espera hasta 30 segundos;
- registra el repositorio en Orca si Orca no lo conoce y, cuando Orca ocultaría los worktrees que no ha creado en ese repositorio, cambia la visibilidad de "worktrees ajenos a Orca" de ese repositorio para mostrarlos (no cambia la de ningún otro);
- enfoca la terminal del worktree cuando Orca ya informa de un agente vivo en él (un turno terminado cuenta), sin escribir nada;
- si no, abre una terminal nueva y enfocada en el worktree que ejecuta el comando del agente del proyecto con el entorno del worktree (`env 'PORT=…' … claude -n <nombre de sesión>`, o `$env:NAME = '…'; …` en Windows) y espera hasta 10 segundos a que Orca informe del agente; si no, falla con la terminal y el comando. La terminal queda abierta en ambos casos.

Taxilane ejecuta el comando propio del proyecto en lugar del lanzador de agentes de Orca, que por defecto ejecuta Claude con acceso total, y las sesiones de Claude reciben el mismo nombre `-n` que en Herdr, así que los mensajes entre agentes les llegan.

**Estados de los agentes.** Mientras Orca está abierto, la app de escritorio y `taxilane status` muestran el estado que Orca informa de cada agente: trabajando, bloqueado ("waiting" en Orca, por ejemplo ante un permiso) o terminado, con `stateSource` `orca`. El estado de Orca prevalece sobre el que registran los hooks de Claude Code. Taxilane pregunta a Orca una vez por refresco con `orca worktree ps`, nunca lo arranca para esto y, tras un fallo o con Orca cerrado, espera 30 segundos antes de volver a preguntar. Orca informa de estos estados mediante sus propios hooks de agente en `~/.claude/settings.json`, y también reconoce sin ellos un agente arrancado en un terminal nuevo. Con los hooks desactivados (`orca agent hooks off`, que se aplica al reiniciar Orca), Orca pierde la pista de un Claude cuyo terminal sobrevivió a un reinicio de Orca. Taxilane recurre entonces al registro de sesiones de Claude Code: "Abrir en Orca" encuentra ese Claude por el terminal que Orca dio a su proceso (`ORCA_TERMINAL_HANDLE`) y lo enfoca en lugar de arrancar un segundo agente, un agente que arranca Taxilane cuenta como arrancado en cuanto su sesión aparece en el registro, y el estado del agente sale del registro (ver [Estados de los agentes fuera de Herdr](#estados-de-los-agentes-fuera-de-herdr)). Encontrar el terminal lee el entorno del proceso, algo que Taxilane puede hacer en macOS y Linux pero no en Windows.

**Tablero, comentario y enlaces.** Mientras Orca está abierto, Taxilane mantiene cada worktree que lista Orca al día con su propia vista, en el refresco de la app de escritorio, después de "Abrir en Orca" o `taxilane open --orca`, después de `taxilane hook orca setup`, después de cada hook `agent-state` de Claude Code (en segundo plano, así que no hace falta tener abierta la app de escritorio) y con [`taxilane orca sync`](guide/cli.es.md#orca):

- **Estado del tablero.** Los worktrees nuevos van a `todo`, los que tienen un agente trabajando, esperándote o con trabajo sin terminar a `in-progress`, los publicados (o inactivos) a `in-review` y los fusionados a `completed`. Taxilane solo escribe el estado cuando cambia el estado del worktree, así que una tarjeta que muevas a mano se queda donde la pusiste hasta entonces.
- **Comentario.** El comentario muestra el resumen de Taxilane, como `Taxilane: unfinished · 3 uncommitted changes · 2 commits not pushed`. Solo se escribe mientras el comentario está vacío o sigue siendo de Taxilane; un comentario que escribas en Orca se conserva.
- **Enlaces.** Con la línea de comandos de GitHub (`gh`) instalada y con sesión iniciada, se enlaza la pull request de una rama publicada, y también la issue cuyo número da nombre a la rama (`123-login`, `issue-123` o `gh-123`) cuando existe. Un enlace que ya tenga Orca nunca se sustituye ni se borra. Taxilane pregunta a GitHub como mucho una vez cada 10 minutos por worktree, contando la app, los hooks y la línea de comandos.

El worktree principal, los worktrees que Orca no lista y los espacios de trabajo de carpeta no se tocan, y Orca nunca se arranca para esto. Una actualización fallida nunca hace fallar la acción: la línea de comandos imprime `taxilane: couldn't update <path> in Orca: …` y la app lo vuelve a intentar en el siguiente refresco.

**Qué hace el agente.** Junto con los estados, Orca informa de a qué espera cada agente, qué se le pidió y qué dijo por última vez. El detalle del worktree muestra, bajo cada agente que informa Orca, la herramienta a la que espera con su entrada (solo mientras está bloqueado, por ejemplo `Esperando a Bash: npm test` ante un permiso), su prompt y su último mensaje, cada uno recortado a tres líneas, y `taxilane status --json` los da en el `activity` de cada agente.

**Puertos que ve Orca.** Orca asocia los puertos que escuchan en el equipo al worktree en el que se ejecuta su proceso, también en los worktrees que solo muestra, como los de Taxilane. Junto con los estados, Taxilane los lee con un único `orca ports --all` por refresco, con las mismas reglas: el detalle del worktree los lista tras los puertos que reserva Taxilane, con el proceso y la dirección que un servidor de desarrollo imprimió en una terminal de Orca, y marca los puertos reservados que Orca ve escuchando; `taxilane status` añade `listening=<puertos>` y su JSON `listeningPorts`.

**Origen.** Los worktrees que creó Orca se etiquetan como "Orca". Un worktree de Taxilane abierto en Orca conserva su etiqueta de Taxilane. Mientras no se puede preguntar a Orca, los worktrees dentro de la carpeta donde Orca creó uno por última vez, o de `~/orca/workspaces`, se etiquetan como "Orca".

**Worktrees creados desde Orca.** Orca crea sus worktrees en su propia carpeta con ramas llamadas `<usuario de git>/<nombre>`. Mejor créalos desde Taxilane. Para los que se creen desde Orca de todos modos, añade Taxilane al `orca.yaml` del repositorio, como se describe en [Configuración](guide/configuration.md#orca): `taxilane hook orca setup` los aprovisiona como `taxilane provision` y avisa cuando quedan fuera de la carpeta de worktrees del proyecto, y `taxilane hook orca archive` libera su emulador, su simulador y sus daemons de Gradle inactivos antes de que Orca los elimine.

**Eliminación.** Eliminar un worktree desde Taxilane (la acción de eliminar, "Limpiar", `taxilane remove`, `taxilane clean --yes` o la eliminación de Claude Code) también cierra sus terminales de Orca, y los agentes que tienen, una vez eliminado; si esas shells bloquean la carpeta, se cierran sus terminales y se reintenta la eliminación una vez. Los diálogos y la simulación de `taxilane clean` avisan antes de qué worktrees tienen terminales de Orca. Si Orca no está instalado o abierto, no cambia nada y Orca no se arranca; si el cierre falla, la eliminación cuenta igualmente y un aviso muestra el mensaje de Orca.

**Computer use.** El computer use de Orca es su comando `orca computer`, que el agente ejecuta desde su shell para hacer clic, escribir y pulsar teclas en la ventana de otra app. Con los [hooks](#claude-code) de Taxilane instalados, Claude Code toma el [turno del escritorio](guide/cli.md#desktop) de la máquina para el worktree antes de cada comando `orca computer` que actúa sobre el escritorio, renovándolo mientras el agente sigue actuando, y el turno se libera al terminar la respuesta, como con cualquier otro computer use. Mientras otro worktree tiene el turno, o hay otros esperándolo, el comando se bloquea y se le dice al agente quién tiene el escritorio y hasta cuándo, y que lo espere con `taxilane desktop acquire --wait` en segundo plano. Los comandos que solo miran (`capabilities`, `permissions`, `list-apps`, `list-windows` y `get-app-state` sin `--restore-window`) nunca necesitan el turno. Los demás agentes en Orca, como Codex, no ejecutan los hooks de Taxilane y solo reciben la regla de la [guía de flujo](#reglas-de-flujo-de-taxilane).

**Emuladores.** En un repositorio con el [proveedor de emuladores](guide/providers.md#emulador-de-android), arrancar el emulador de un worktree (`taxilane emulator start`, o Arrancar en la app) mientras ese worktree está abierto en un Orca en marcha muestra además el emulador en la vista de emuladores del worktree en Orca, con imagen en vivo, aunque se ejecute sin ventana. Abrir un worktree en Orca mientras su emulador está en marcha también lo muestra ahí, y la terminal del agente queda delante. Taxilane nunca arranca Orca ni el emulador para esto, y si Orca no puede mostrarlo, el arranque o la apertura siguen saliendo bien (`taxilane emulator start` dice por qué en la salida de errores). Parar el emulador no necesita nada de Orca: su vista conserva el último fotograma hasta que el siguiente arranque la vuelve a mostrar en vivo. Cierra la pestaña de emulador de Orca en vez de usarla para parar el emulador. Una pestaña abierta desde el menú "+" de Orca, donde eliges el dispositivo a mano, apaga el emulador al cerrarla. Taxilane lo muestra entonces como parado, y `taxilane emulator start` lo arranca de nuevo.

**Simuladores de iOS.** En un repositorio con el [proveedor de simuladores de iOS](guide/providers.md#simulador-de-ios), el simulador del worktree se muestra igual en su vista de emuladores de Orca: cuando `taxilane simulator start` (o Arrancar en la app) lo arranca mientras el worktree está abierto en un Orca en marcha, y cuando el worktree se abre en Orca con su simulador arrancado. Apagar el simulador tampoco necesita nada de Orca. La vista de Orca muestra un dispositivo por worktree, y cuando se muestra otro dispositivo en ese worktree, Orca apaga el simulador que mostraba. Por eso, cuando el emulador y el simulador de un worktree están en marcha a la vez, Taxilane no muestra ninguno y dice por qué (`orcaView: skipped` en un arranque). Por la misma razón, elegir a mano otro dispositivo en la vista de un worktree que muestra su simulador apaga ese simulador; `taxilane simulator start` lo arranca de nuevo.

**Multirepos.** En la carpeta de un multirepo, `taxilane open <id> --orca` y "Abrir todo en Orca" de la cabecera del grupo abren cada worktree del grupo bajo su propio repositorio de Orca, y `taxilane open --orca` y "Abrir agente del multirepo en Orca" ejecutan el agente del multirepo en el espacio de trabajo de Orca de la carpeta del multirepo. Una carpeta que no es un repositorio Git necesita antes una preparación única en la app de Orca; ver [Multirepos y grupos](guide/multirepo.md#grupos). Mientras Orca informa de un agente en ese espacio de trabajo, la vista del multirepo muestra su estado como el del agente de un worktree.

## Elegir el runner

Herdr y Orca son los dos runners de primera clase. Elige el que usas en las preferencias de la app de escritorio, en **Herramientas** → **Runner por defecto**; se guarda en `~/.taxilane/settings.json`, así que `taxilane` también lo usa. El runner en uso es el que elegiste mientras esté instalado; si no, el primero instalado de Herdr y Orca, y Herdr si no hay ninguno. Decide:

- dónde abren la acción principal de apertura de un worktree, el elemento de apertura del menú Worktree y su atajo (Cmd+O en macOS, Ctrl+O en los demás), y qué ofrece el recorrido guiado;
- qué runner va primero en el detalle de un worktree, el menú contextual de su fila, la cabecera de un grupo y el menú del agente del multirepo (el otro sigue disponible);
- dónde empieza el selector de "Nuevo cambio";
- dónde abre `taxilane open <destino>` cuando no pasas ni `--herdr` ni `--orca`;
- qué runner nombran las reglas de flujo de abajo: `taxilane open <id> --orca` con Orca en uso.

## Reglas de flujo de Taxilane

Los agentes que trabajan en los worktrees de Taxilane suelen romper su flujo: cambian la rama del worktree en el que arranca la sesión, crean worktrees fuera de `taxilane`, escriben en el terminal de otra sesión o limpian worktrees sin preguntar. Las reglas que se derivan de cómo funciona `taxilane` están en un único catálogo, versionado con el binario, en cuatro temas: `worktrees`, `parallel`, `resources` y `cleanup`. Son valores por defecto: cada salida dice que el `AGENTS.md` del proyecto y tus propias instrucciones tienen prioridad. Las preferencias personales o de equipo (estilo de código, commits, formato o revisores de las pull requests) no forman parte de él; la única regla sobre pull requests apunta a un dato que registra Taxilane: abrirlas contra la rama que imprime [`taxilane base`](guide/cli.md#base).

- **Claude Code** recibe el subconjunto corto, adaptado a la sesión, desde el [hook `SessionStart`](#claude-code) (como máximo once líneas, que terminan con un puntero al resto): la regla del checkout principal o del worktree, abrir sesiones con `taxilane open --herdr` o `--orca`, según el [runner en uso](#elegir-el-runner), y escribirles mensajes solo cuando ese runner está disponible (Herdr responde, u Orca está instalado, ya que abrir lo arranca), las reglas del emulador y el simulador solo cuando el repositorio declara esos providers, una línea que remite a `taxilane headless start` cuando declara la app de escritorio, y preguntar antes de `taxilane clean --yes`. Las reglas sobre acciones poco frecuentes se quedan fuera y se cuentan cuando ocurren: `taxilane new` imprime el commit del que parte una rama nueva, y el computer use de Claude (sus propias herramientas u `orca computer`) toma el [turno del escritorio](guide/cli.md#desktop) a través del hook `PreToolUse`, que solo lo detiene, explicando cómo esperar, cuando otro worktree tiene el turno; del mismo modo, el hook `PreToolUse` rechaza un build pesado (Gradle, Maven, `xcodebuild`, `swift build` o `swift test`) lanzado fuera del [turno de build](guide/cli.md#build) con el comando `taxilane build run --` que hay que lanzar en su lugar. Una sesión de backend no recibe ninguna regla sobre el escritorio, los emuladores o los simuladores.
- **Cualquier agente** puede leerlo todo con `taxilane guide [<tema>]`: primero las reglas que aplican donde se ejecuta y después las que no, cada una marcada con lo que necesita. `taxilane guide --plain` imprime todas las reglas sin mirar el directorio, así que también funciona fuera de un repositorio.
- **Los agentes sin hooks** (Codex, Gemini CLI, Cursor) reciben un bloque mínimo en el fichero tipo `AGENTS.md` que leen, que solo dice que ejecuten `taxilane guide`, de modo que las reglas salen siempre del binario instalado:

    ```bash
    taxilane guide install --agent codex      # ~/.codex/AGENTS.md (o $CODEX_HOME/AGENTS.md)
    taxilane guide install --agent gemini     # ~/.gemini/GEMINI.md
    taxilane guide install --project          # el AGENTS.md del repositorio, que lee Cursor
    taxilane guide install --file <ruta>      # cualquier otro fichero
    taxilane guide status                     # installed, outdated o missing en cada uno
    taxilane guide uninstall --agent codex
    ```

    El bloque va entre `<!-- taxilane:guide v1 -->` y `<!-- /taxilane:guide -->`; todo lo demás del fichero se conserva byte a byte, instalar otra vez nunca lo duplica y un bloque antiguo se reemplaza. Muestra lo que va a escribir y pregunta `[y/N]` salvo con `--yes`. Cursor guarda las reglas de usuario en sus ajustes, no en un fichero, así que para él usa `--project` o `--file`. Claude Code no es un `--agent`: tiene el hook, y un bloque en el `AGENTS.md` del proyecto (que Claude Code lee a través de `CLAUDE.md`) le daría las reglas dos veces, algo de lo que avisa `taxilane guide status`.

### Migrar tus propias instrucciones

Si tu `AGENTS.md` ya repite estas reglas, ejecuta `taxilane guide --migrate --file <ruta>` y pásale la salida a tu agente. Imprime cada regla con su id y le pide al agente que liste lo que el fichero repite, proponga quitarlo y muestre el diff sin aplicar nada hasta que lo confirmes. El comando no lee ni escribe el fichero. `taxilane guide install` y `status` también avisan cuando el fichero menciona `taxilane new`, `taxilane open` o `taxilane clean` fuera del bloque, y nunca cambian ese texto. Para el `AGENTS.md` de un repositorio, haz lo mismo mediante una pull request.

## Cursor

Los agentes en paralelo de Cursor ejecutan los comandos de configuración de `.cursor/worktrees.json` dentro de cada worktree nuevo. Provisiónalo ahí:

```json
{
  "setup-worktree": ["taxilane provision"]
}
```

Añade después tus otros comandos de preparación (`npm ci`, …). Cursor crea y nombra el worktree por su cuenta; Taxilane lo muestra como creado en otra ubicación. Los comandos de preparación no dejan variables en la shell del agente, así que para el entorno por worktree declara un `envFile` (el provisionado lo escribe) o empieza los comandos con `eval "$(taxilane env)" && …`.

## Codex

Los entornos locales de Codex ejecutan un script de preparación cuando crean un worktree para un hilo nuevo. Usa `taxilane provision` como ese script (o al principio de él). La documentación de Codex no dice en qué directorio se ejecuta el script; si no es el worktree nuevo, pásale su ruta: `taxilane provision <ruta del worktree>`. Esta receta aún no se ha verificado con Codex. Como con Cursor, usa un `envFile` o `eval "$(taxilane env)"` para el entorno por worktree.

## Cualquier otro agente o herramienta

- **Que Taxilane cree el worktree y luego arrancar el agente dentro:**

    ```bash
    cd "$(taxilane new TASK-123)" && codex
    ```

- **La herramienta crea el worktree y puede ejecutar un comando después:** ejecuta `taxilane provision <ruta del worktree>` (o `taxilane provision` a secas desde dentro).
- **Entorno por worktree en tu propia shell:** con [direnv](https://direnv.net), versiona un `.envrc` que contenga `eval "$(taxilane env)"`; cada worktree carga sus propios valores al entrar con `cd`. Sin direnv, ejecuta tú `eval "$(taxilane env)"`.
- **Limpiar lo que se haya acumulado, venga de donde venga:** `taxilane clean` lista los worktrees mergeados y los que ya no tienen carpeta; `taxilane clean --yes` los elimina.
