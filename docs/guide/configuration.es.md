# Configuración

Taxilane lee dos tipos de configuración: lo que un **repositorio** declara para todo el que lo clona, versionado en el propio repositorio, y lo que **esta máquina** guarda para ti en `~/.taxilane/`.

## Configuración del repositorio (`.taxilane.json`)

Un `.taxilane.json` en la raíz del repositorio declara lo que necesita cada worktree. Todas las claves son opcionales, y un fichero en blanco cuenta como `{}`:

```json
{
  "copy": ["/local.properties", ".env*", ".idea/runConfigurations/"],
  "link": ["/keys/"],
  "hooks": { "postCreate": [["npm", "install"], ["direnv", "allow"]] },
  "env": {
    "PORT": "${port}",
    "API_URL": "http://localhost:${port:api}"
  },
  "envFile": ".env.taxilane",
  "providers": {
    "gradle": { "daemonMaxHeap": "2g", "idleTimeoutMinutes": 30 },
    "emulator": { "avd": "Pixel_8_API_35" }
  }
}
```

| Clave | Tipo | Significado |
|---|---|---|
| `copy` | lista de cadenas | Patrones al estilo gitignore. Cada archivo que Git no versiona y coincide con alguno se copia a cada worktree nuevo, en la misma ruta. |
| `link` | lista de cadenas | Los mismos patrones que `copy`, pero cada archivo que coincide se enlaza con un enlace simbólico al archivo del repositorio base en vez de copiarse, así que al rotarlo allí se actualiza en todos los worktrees. Un archivo que coincide con ambas listas se enlaza. Donde no se pueden crear enlaces simbólicos (Windows sin el privilegio), el archivo se copia. |
| `hooks.postCreate` | lista de comandos | Comandos que se ejecutan dentro de cada worktree tras crearlo o provisionarlo, cuando sus archivos ya están en su sitio y su entorno preparado. Cada comando es una lista de cadenas dada como argv, no una cadena de shell; una única lista de cadenas se lee como un solo comando. |
| `env` | objeto de cadenas | Variables de entorno por worktree. Los nombres usan letras, dígitos y `_`, y no empiezan por un dígito. Los nombres que cambian el comportamiento de los shells, los entornos de ejecución, el cargador dinámico, Git, los gestores de paquetes, los compiladores, las herramientas de build, los clientes de red o los agentes de programación están reservados, sin distinguir mayúsculas de minúsculas, e invalidan el archivo aunque esté aprobado: consulta [nombres reservados](#nombres-de-variable-reservados). Las plantillas no pueden contener saltos de línea, otros caracteres de control ni caracteres Unicode de formato invisibles. Las variables solo se aplican cuando el repositorio está [aprobado](#aprobar-un-repositorio). |
| `envFile` | cadena | Una ruta dentro del worktree donde se escribe su entorno en formato dotenv, sin caracteres de control ni de formato invisibles. Nunca se escribe sobre un archivo que Git versiona, así que añádelo a `.gitignore`. Solo se escribe cuando el repositorio está [aprobado](#aprobar-un-repositorio). |
| `providers` | objeto | Los [providers](providers.md) que usa el repositorio, cada uno con sus opciones. |
| `pools` | objeto | Los [pools propios](providers.md#pools-propios) del repositorio: recursos que comparten sus worktrees, cada uno con `max`, un comando `acquire`, un comando `release` opcional y `env`. Solo se usan cuando el repositorio está [aprobado](#aprobar-un-repositorio). |
| `overlap.ignore` | lista de cadenas | Pathspecs glob de Git, relativos a la raíz del repositorio, de archivos que se espera que varios worktrees cambien a la vez, como un roadmap que cada cambio edita línea a línea. [`taxilane overlap`](cli.md#overlap) los omite salvo con `--all`. `*` no cruza `/` y `**` sí. |

Los valores de `env` pueden usar estas plantillas:

| Plantilla | Se convierte en |
|---|---|
| `${port}` | Un puerto reservado para esa variable. |
| `${port:<clave>}` | Un puerto compartido por todas las variables que usan la misma clave. Los demás repositorios de un multirepo pueden referirse a él como `${port:<alias>.<clave>}` en sus [variables compartidas](multirepo.md#variables-compartidas). |
| `${worktree}` | El nombre de la carpeta del worktree. |
| `$$` | Un `$` literal. |

Los puertos no se repiten entre los worktrees del repositorio, están libres al reservarse y no cambian después. [Uso con agentes](../agents.md#entorno-por-worktree) explica cómo reciben estas variables los agentes y las shells.

Enlazar comparte el archivo: una herramienta de un worktree que sobrescriba un secreto enlazado sobrescribe también el del repositorio base. Deja `copy` para los archivos que un worktree pueda modificar. Los archivos locales del proyecto se copian salvo que actives Enlazar en una entrada desde la app de escritorio; una carpeta local enlazada es un único enlace simbólico a la carpeta base, así que los archivos que se añaden o se borran en ella aparecen al momento en todos los worktrees.

Los archivos que una carpeta local copiada ya no tiene se borran del worktree la siguiente vez que se provisiona: Taxilane recuerda, en la carpeta de administración de Git del worktree, qué archivos copió de cada carpeta local, borra solo esos y nunca toca los que creó el propio worktree. `taxilane provision --check` los informa antes como `deleted in base`. Los enlaces simbólicos dentro de una carpeta local copiada se omiten, y el provisionado dice cuáles.

Los comandos posteriores a la creación se ejecutan en orden y se detienen en el primero que falla. Un fallo hace fallar la creación o el provisionado con un error que nombra el comando, su código de salida y su salida de error, pero el worktree se conserva, porque su checkout y sus archivos están bien. Los comandos se ejecutan al crear y en cada `taxilane provision`, así que hazlos seguros de repetir, y declara solo comandos que ejecutarías desde un repositorio de confianza. No reciben las variables de entorno del worktree; un comando que las necesite puede ejecutar `taxilane env`.

### Aprobar un repositorio

Como `.taxilane.json` se versiona, quien controla una rama controla sus comandos posteriores a la creación y las variables que declara en `env`, que llegan a la sesión de tu agente, a tus terminales y al archivo de entorno. Por eso solo se aplican cuando los has aprobado en este equipo, para ese repositorio, en una única aprobación que cubre los comandos, cada variable declarada con su plantilla, `envFile` y los [pools propios](providers.md#pools-propios) (el nombre, `max`, los comandos y las variables de cada uno). La aprobación cubre exactamente lo que viste: si un pull cambia, añade o reordena un comando, añade, quita o cambia una variable, o cambia `envFile` o un pool, el repositorio cuenta como no aprobado y Taxilane vuelve a preguntar. Reordenar las claves de `env` o de `pools` no. Un repositorio que no declara `env` ni `envFile` conserva la aprobación que sus comandos tenían en versiones anteriores, y uno que no declara pools conserva la aprobación que tenía. Las aprobaciones se guardan en `~/.taxilane/trust.json`, legible solo por ti.

Mientras un repositorio no está aprobado sus comandos no se ejecutan y sus variables declaradas no se entregan en ningún sitio: ni a la sesión del agente, ni a `taxilane env`, ni a los terminales, ni a los paneles de Herdr, ni a las terminales de Orca, ni al archivo de entorno, ni a la vista de entorno de la app de escritorio, que las muestra como pendientes de aprobación. Las variables que añaden los [providers](providers.md) sí se entregan, porque Taxilane calcula sus valores.

Un repositorio que declara el [provider `node`](providers.md#node) también necesita aprobación, porque instalar sus dependencias ejecuta sus scripts: la aprobación cubre esa instalación, los diálogos y `taxilane trust` lo dicen, y un pull que añade el provider vuelve a preguntar. Guardar desde los ajustes del proyecto nunca aprueba una instalación de Node que no habías aprobado.

- La app de escritorio muestra los comandos, las variables con sus plantillas y el archivo de entorno en el diálogo de creación, antes de preparar el entorno del worktree, y ofrece «Aprobar y recordar» u «Omitir». Omitir crea el worktree sin ejecutar los comandos, sin las variables declaradas y sin el archivo de entorno. Los ajustes del proyecto listan lo que declara el repositorio, si está aprobado en este equipo, y permiten aprobarlo o revocarlo. Guardar el entorno desde los ajustes del proyecto aprueba lo guardado, salvo que el repositorio tenga comandos o pools que no habías aprobado.
- `taxilane new` y `taxilane provision` imprimen lo mismo y preguntan en un terminal. Donde no pueden preguntar, y siempre en los hooks de agentes, lo omiten e imprimen una nota por la salida de error que nombra `taxilane trust`.
- `taxilane trust` muestra los comandos, las variables y el archivo de entorno y los aprueba (`--yes` omite la pregunta) o revoca la aprobación (`--revoke`); consulta [la referencia de la línea de comandos](cli.md#trust).

### Nombres de variable reservados

Estos nombres no se pueden declarar en `env` ni en los `portVariables` del provider `docker-compose`, se escriban como se escriban (`https_proxy` está tan reservado como `HTTPS_PROXY`). Un script del proyecto puede definirlos por su cuenta.

- Shell y sesión: `PATH`, `HOME`, `SHELL`, `USER`, `LOGNAME`, `IFS`, `ENV`, `BASH_ENV`, `ZDOTDIR`, `PROMPT_COMMAND`, `PS1`, `PS2`, `PS4`, `PROMPT`, `RPROMPT`, `SHELLOPTS`, `BASHOPTS`, `CDPATH`, `FPATH`, `HISTFILE`, `INPUTRC`, `TMPDIR`, `TMP`, `TEMP`, `DBUS_SESSION_BUS_ADDRESS` y los nombres que empiezan por `XDG_`.
- Paginadores, editores y ayudantes: `PAGER`, `MANPAGER`, `EDITOR`, `VISUAL`, `BROWSER`, `SUDO_ASKPASS` y los nombres que empiezan por `LESS` o `SSH_`.
- Red y TLS: los nombres que terminan en `_PROXY`, `SSL_CERT_FILE`, `SSL_CERT_DIR`, `CURL_CA_BUNDLE`, `REQUESTS_CA_BUNDLE`.
- Cargador dinámico y Git: los nombres que empiezan por `LD_`, `DYLD_` o `GIT_`.
- Entornos de ejecución y gestores de paquetes: `NODE_OPTIONS`, `NODE_PATH` y los nombres que empiezan por `NODE_` (salvo `NODE_ENV`), `NPM_CONFIG_`, `YARN_`, `PNPM_`, `BUN_`, `PIP_`, `PYTHON`, `UV_`, `POETRY_`, `CONDA`, `GEM_`, `BUNDLE_`, `RUBY`, `PERL`, `CARGO_`, `RUSTC` o `RUSTUP_`; `RUSTFLAGS`, `RUSTDOCFLAGS`; las variables de Go `GOFLAGS`, `GOPROXY`, `GOPATH`, `GOROOT`, `GOBIN`, `GOENV`, `GOTOOLCHAIN`, `GOSUMDB`, `GONOSUMDB`, `GOPRIVATE`, `GONOPROXY`, `GOINSECURE`, `GOWORK`, `GOCACHE`, `GOMODCACHE`; y las de la JVM `JAVA_TOOL_OPTIONS`, `_JAVA_OPTIONS`, `JDK_JAVA_OPTIONS`, `CLASSPATH`, `MAVEN_ARGS`.
- Compiladores y herramientas de build: `CC`, `CXX`, `CPP`, `LD`, `AR`, `AS`, `CFLAGS`, `CXXFLAGS`, `CPPFLAGS`, `LDFLAGS`, `MAKEFLAGS`, `MAKE`, `PKG_CONFIG_PATH` y los nombres que empiezan por `CMAKE_` o `CCACHE_`.
- Cualquier nombre que termine en `_OPTS` (como `JAVA_OPTS` o `GRADLE_OPTS`) o en `_HOME` (como `JAVA_HOME`).
- Contenedores y nubes: los nombres que empiezan por `DOCKER_`, `KUBECONFIG`, `AWS_CONFIG_FILE`, `AWS_SHARED_CREDENTIALS_FILE`, `CLOUDSDK_CONFIG`, `AZURE_CONFIG_DIR`.
- Agentes de programación y herramientas: los nombres que empiezan por `ANTHROPIC_`, `CLAUDE_`, `CODEX_`, `GH_`, `HERDR_`, `ORCA_` o `TAXILANE_`, y `OPENAI_BASE_URL`.

Los nombres habituales de aplicación como `PORT`, `DATABASE_URL`, `NODE_ENV`, `API_URL`, `VITE_*`, `NEXT_PUBLIC_*` o `ANDROID_SERIAL` están permitidos.

Los archivos `copy` y `link` no necesitan aprobación: solo se leen del repositorio base y, tras seguir los enlaces simbólicos, solo se escriben dentro del worktree. Un archivo cuyo destino resuelve fuera del worktree, a través de una carpeta enlazada desde la rama, hace fallar la operación.

Opciones de los providers:

| Provider | Opciones |
|---|---|
| `gradle` | `daemonMaxHeap`, `kotlinDaemonMaxHeap`: un tamaño como `512m` o `2g` (un número seguido de `k`, `m` o `g`). `idleTimeoutMinutes`: un número entero positivo, no una cadena. |
| `emulator` | `avd`: el nombre de la AVD preferida. `audio`: `true` para arrancar los emuladores con audio (desactivado por defecto). |
| `ios-simulator` | `device`, `runtime`: los nombres del tipo de dispositivo y del runtime preferidos. |
| `xcode` | `compilationCache`: `true` o `false`; `cocoaPods`: `true` o `false`. |
| `maven` | `mavenMaxHeap`: un tamaño como `512m` o `1g`. |
| `docker-compose` | `portVariables`: una lista de nombres de variable únicos que siguen las reglas de nombres de `env` y no son reservados. |
| `desktop-app` | `module` (obligatorio): la ruta Gradle del módulo de la app, como `:desktopApp`. `isolatedHome`: `true` (por defecto) o `false`. |
| `flutter` | Ninguna: se declara como `{}`. |
| `node` | Ninguna: se declara como `{}`. |

Las claves y los providers desconocidos se ignoran. Un fichero que no es JSON válido, o una clave conocida con el tipo equivocado, hace que crear y provisionar worktrees falle con un mensaje que indica el fichero y el problema, sin crear nada.

### Editarlo desde la app

No hace falta escribir este archivo a mano. Los ajustes del proyecto tienen una sección "Configuración del repositorio" donde activas los providers con sus opciones, editas las variables de `env` (con ayuda sobre las plantillas `${port}`, `${port:key}` y `${worktree}`) y fijas la ruta de `envFile`. La sección también sugiere los providers que encajan con los archivos que encuentra en el repositorio (ver [detección de stacks](providers.md#deteccion-de-stacks)); usar una sugerencia solo enciende el interruptor, y no se escribe nada hasta que guardas. Los valores se comprueban mientras escribes con las mismas reglas de arriba. Antes del primer guardado que escribe el archivo, la app muestra el `.taxilane.json` resultante y recuerda que pertenece al repositorio y conviene hacer commit.

Guardar solo cambia `providers`, `env`, `envFile` y, con "Mover a .taxilane.json", `copy`: cualquier otra clave, provider desconocido u opción desconocida de un provider se queda como estaba (las claves conservan su orden, la indentación se normaliza a dos espacios). La app nunca escribe sobre un archivo que no pudo leer, ni sobre uno que cambió en disco desde que se abrieron los ajustes: en el primer caso la sección explica el problema, en el segundo ofrece recargar. Los ajustes que solo valen para esta máquina (el AVD a usar, el modo sin ventana, el dispositivo y runtime del simulador) siguen en sus secciones, marcados como "Solo en esta máquina".

## `.worktreeinclude`

El `.worktreeinclude` de Claude Code se lee como `copy`: un patrón al estilo gitignore por línea, saltando las líneas en blanco y las que empiezan por `#`. Se pueden usar los dos ficheros a la vez.

## Orca

Para los worktrees creados desde [Orca](https://onorca.dev) en lugar de desde Taxilane, añade Taxilane a los scripts del `orca.yaml` en la raíz del repositorio:

```yaml
scripts:
  setup: |
    taxilane hook orca setup
  archive: |
    taxilane hook orca archive
```

- `setup` se ejecuta dentro de cada worktree que crea Orca, con `ORCA_WORKTREE_PATH`, `ORCA_ROOT_PATH` y `ORCA_WORKSPACE_NAME` definidas. `taxilane hook orca setup` aprovisiona ese worktree como `taxilane provision`: los archivos de `copy`, `.worktreeinclude` y los archivos locales del proyecto, sus puertos y su `envFile`. Igual que el plugin de Herdr, nunca ejecuta comandos `hooks.postCreate` sin aprobar ni entrega variables sin aprobar. Cuando el repositorio tiene un proyecto de Taxilane y el worktree queda fuera de su carpeta de worktrees, imprime una nota que lo dice en la terminal de setup de Orca. Sale con 2 si `ORCA_WORKTREE_PATH` no está definida y con 1 si el aprovisionamiento falla.
- `archive` se ejecuta dentro del worktree antes de que Orca lo elimine. `taxilane hook orca archive` libera lo mismo que `taxilane remove`: su emulador, su simulador, sus daemons de Gradle inactivos y sus plazas de pools propios. Deja el worktree y su rama a Orca y siempre sale con 0, imprimiendo en la salida de error lo que no pudo liberar, para que la eliminación de Orca siga adelante.
- Orca ejecuta `setup` según la política de setup del repositorio (`run-by-default` salvo que se cambie en Orca), y `orca worktree create --setup run|skip|inherit` la sustituye para un worktree. Desde la línea de comandos de Orca, `archive` solo se ejecuta con `orca worktree rm --run-hooks`.
- `taxilane` tiene que estar en el `PATH` de la shell en la que Orca ejecuta sus scripts.

## Archivos de la máquina (`~/.taxilane/`)

| Archivo | Contenido |
|---|---|
| `projects.json` | El catálogo de proyectos de la app de escritorio: el nombre, repositorio base, carpeta de worktrees, rama principal, archivos locales, comandos de los agentes, IDE elegido para el proyecto en esta máquina y ajustes de emulador y simulador de cada proyecto. El comando `taxilane` lo lee para encontrar el proyecto de un repositorio. |
| `settings.json` | Las preferencias de la app: tema (`LIGHT`, `DARK` o `SYSTEM`, el valor por defecto), idioma (`ENGLISH`, por defecto, o `SPANISH`), posición y tamaño de la ventana, si la barra lateral está plegada, los proyectos plegados, el último destino, el último proyecto con el que se creó un worktree, los elementos recientes de la paleta de comandos y la agrupación de la lista de worktrees en cada vista, y el terminal elegido (`TERMINAL`, `ITERM2`, `WINDOWS_TERMINAL`, `TMUX` o `ZELLIJ`) y el IDE predeterminado (`VS_CODE`, `INTELLIJ_IDEA` o `ANDROID_STUDIO`), sin valor hasta que se elijan, y el último agente elegido para cada worktree. |
| `multirepos.json`, `multirepos.json.lock` | Los multirepos conocidos en este equipo (las rutas de sus `.taxilane-multirepo.json`), la aprobación de cada declaración y el agente del multirepo fijado aquí. Legible solo por ti. |
| `reservations.json`, `reservations.lock` | Un índice de los worktrees, de cualquier repositorio, que tienen puertos reservados, y el bloqueo que se toma al reservar, para que dos worktrees nunca reciban el mismo puerto. |
| `device-queue.json` | Los worktrees que esperan con `--wait` un emulador, un simulador, un dispositivo físico, el escritorio o una plaza de un [pool propio](providers.md#pools-propios), en orden. Desaparece cuando nadie espera. |
| `pool-leases.json` | Las plazas de [pools propios](providers.md#pools-propios) que tienen los worktrees, con sus leases, y las plazas que se le quitaron a un worktree. Desaparece cuando no hay ninguna en uso. |
| `logs/emulator-<puerto>.log` | La salida de cada emulador que arrancó Taxilane. |
| `xcode/compilation-cache.xcconfig` | Los ajustes compartidos de Xcode que escribe la opción `compilationCache` del provider de Xcode. |
| `orca.json` | La carpeta donde Orca creó un worktree por última vez, para reconocer los worktrees de Orca mientras Orca no está abierto. |

Si `projects.json` o `settings.json` no se pueden leer (por ejemplo, no son JSON válido), Taxilane nunca los sobrescribe en silencio: la app de escritorio muestra un aviso con la ruta del archivo, el comando `taxilane` falla con una línea que lo nombra, y antes de que nada escriba un archivo nuevo el ilegible se conserva a su lado como `projects.json.unreadable-<marca de tiempo>` (o `settings.json.unreadable-<marca de tiempo>`). Un `settings.json` ilegible hace que la app arranque con los ajustes por defecto. Las escrituras en ambos archivos se serializan entre la app y `taxilane` con un archivo `projects.json.lock` o `settings.json.lock` a su lado, así que dos escritores nunca pierden el cambio del otro.

Estos archivos contienen rutas de tu máquina; no los subas a ningún repositorio.

## Estado por worktree

Los puertos y recursos reservados de cada worktree (su simulador de iOS, por ejemplo) se guardan en `taxilane-env.json` dentro de la carpeta que Git tiene para ese worktree (`.git/worktrees/<nombre>/`), no en el propio worktree. Una app de escritorio en segundo plano guarda su home aislado, el log de su lanzamiento y sus capturas en `taxilane/headless/` dentro de esa misma carpeta. Al eliminar el worktree se eliminan con él.

## Otras ubicaciones

- `$GRADLE_USER_HOME/init.d/taxilane-ios-simulator.init.gradle.kts` (`~/.gradle/init.d/` por defecto): el init script que instala `taxilane simulator gradle-init install`.
- El `config.toml` de Herdr (`$XDG_CONFIG_HOME/herdr/`, o `~/.config/herdr/`): Taxilane solo lee su `[worktrees] directory`, para reconocer los worktrees creados desde Herdr (`~/.herdr/worktrees` si no está definido).

## Rangos de puertos

| Uso | Rango |
|---|---|
| `${port}` y `${port:<clave>}` | 20000–29999 |
| Consolas de los emuladores de Android | 5554–5584, solo números pares |
