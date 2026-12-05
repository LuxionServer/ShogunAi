package app.luxion.shogunai.ui.i18n

import app.luxion.shogunai.domain.model.AvdFailure
import app.luxion.shogunai.domain.model.AvdProblem
import app.luxion.shogunai.domain.model.CustomPoolFailure
import app.luxion.shogunai.domain.model.SimulatorRuntimeFailure
import app.luxion.shogunai.domain.model.SimulatorRuntimeProblem
import app.luxion.shogunai.domain.model.AGENT_START_SECONDS
import app.luxion.shogunai.domain.model.ORCA_START_SECONDS
import app.luxion.shogunai.domain.model.ShellQuoting
import app.luxion.shogunai.domain.model.MacPermission
import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.domain.model.UnavailableLocalFile
import app.luxion.shogunai.domain.model.LocalFileOrigin
import app.luxion.shogunai.domain.model.toLocalClockTime
import app.luxion.shogunai.domain.usecase.GitFailureCause
import java.time.Instant

internal fun spanishErrorTexts(error: Throwable, gitCause: GitFailureCause): ErrorTexts = when (error) {
    is WorktreeError -> spanishWorktreeTexts(error, gitCause)
    is CommandExecutionException -> ErrorTexts(
        "No se pudo iniciar ${error.command.first()}.",
        "Instala ${error.command.first()} o añádelo al PATH y vuelve a intentarlo.",
    )
    else -> ErrorTexts("Ocurrió un error inesperado.", "Revisa los detalles técnicos.")
}

private fun spanishGitTexts(cause: GitFailureCause): ErrorTexts = when (cause) {
    is GitFailureCause.LockFileExists -> ErrorTexts(
        "Parece que otro proceso de Git se está ejecutando en el repositorio.",
        "Espera a que termine, o elimina ${if (cause.path == null) "el archivo de bloqueo" else "el archivo de bloqueo ${cause.path}"} si no hay ningún proceso de Git en marcha.",
    )
    is GitFailureCause.PermissionDenied -> ErrorTexts(
        "Git no tiene permiso${cause.path?.let { " sobre $it" }.orEmpty()}.",
        "Revisa los permisos de esa carpeta y vuelve a intentarlo.",
    )
    GitFailureCause.NotARepository -> ErrorTexts(
        "La carpeta no es un repositorio de Git.",
        "Revisa la ruta del repositorio en los ajustes del proyecto.",
    )
    is GitFailureCause.BranchExists -> ErrorTexts(
        "La rama \"${cause.name}\" ya existe.",
        "Usa otro id de tarea, o crea el worktree desde esa rama existente.",
    )
    GitFailureCause.LocalChanges -> ErrorTexts(
        "El worktree tiene cambios locales.",
        "Haz commit o descártalos primero, o elimina el worktree forzándolo.",
    )
    GitFailureCause.Unknown -> ErrorTexts("La operación de Git falló.", "Revisa los detalles técnicos.")
}

private fun spanishWorktreeTexts(error: WorktreeError, gitCause: GitFailureCause): ErrorTexts = when (error) {
    is WorktreeError.BaseRepositoryNotFound -> ErrorTexts(
        "No se encontró el repositorio del proyecto en ${error.path}.",
        "Actualiza la ruta del repositorio en los ajustes del proyecto.",
    )
    WorktreeError.AppNotAvailable -> ErrorTexts(
        "La app de escritorio de ShogunAi no está disponible en esta instalación.",
        "Instala la app de escritorio para usar 'shogun app'.",
    )
    is WorktreeError.ProjectNotRegistered -> ErrorTexts(
        "No hay ningún proyecto registrado para ${error.path}.",
        "Añade antes el repositorio como proyecto.",
    )
    is WorktreeError.RepositoryNotFound -> ErrorTexts(
        "No se encontró ningún repositorio de Git en ${error.path}.",
        "Actualiza la ruta del repositorio en los ajustes del proyecto.",
    )
    is WorktreeError.BareRepositoryNotSupported -> ErrorTexts(
        "${error.path} es un repositorio bare, que todavía no está soportado.",
        "Usa un repositorio con árbol de trabajo.",
    )
    WorktreeError.RepositoryHasNoCommits -> ErrorTexts(
        "El repositorio todavía no tiene commits.",
        "Haz un primer commit y vuelve a intentarlo.",
    )
    is WorktreeError.InvalidClaudeSettings -> ErrorTexts(
        "El archivo de ajustes de Claude Code ${error.path} no es un JSON válido, así que no se ha modificado.",
        "Corrige el archivo (${error.detail}) e inténtalo de nuevo.",
    )
     is WorktreeError.LocalFileUnreadable ->
        if (error.path.endsWith("settings.json")) {
            ErrorTexts(
                "No se pudo leer el archivo de ajustes ${error.path}, así que se usan los ajustes por defecto.",
                "El archivo ilegible se conserva a su lado. Corrígelo o bórralo para quitar este aviso.",
            )
        } else {
            ErrorTexts(
                "No se pudo leer el archivo de proyectos ${error.path}, así que no se muestra ningún proyecto.",
                "Corrige el archivo. Si añades o quitas un proyecto, el archivo ilegible se conserva antes a su lado.",
            )
        }
    is WorktreeError.LocalFileFromNewerVersion -> ErrorTexts(
        "El archivo ${error.path} lo escribió una versión más nueva de ShogunAi, así que esta versión no lo modifica.",
        "Actualiza ShogunAi para hacer este cambio.",
    )
    is WorktreeError.WorktreeAlreadyExists -> ErrorTexts(
        "La carpeta ${error.path} ya existe.",
        "Usa otro id de tarea, o elimina la carpeta existente.",
    )
    is WorktreeError.InvalidTaskId -> ErrorTexts(
        "\"${error.rawInput}\" no es un id de tarea válido.",
        "Usa solo letras, dígitos, \"-\", \"_\" y \"/\".",
    )
    is WorktreeError.LocalFilesUnavailable -> ErrorTexts(
        "No se pueden copiar ni enlazar estos archivos locales desde ${error.basePath}: ${error.files.joinToString { it.path }}. No se ha cambiado nada.",
        spanishLocalFilesFix(error.files),
    )
    is WorktreeError.InvalidRepositoryConfig -> ErrorTexts(
        "No se pudo leer ${error.path}.",
        if (error.detail.isNullOrBlank()) "Comprueba que el archivo sea JSON válido." else "Corrige el archivo siguiendo los detalles técnicos.",
    )
    is WorktreeError.RepositoryConfigChanged -> ErrorTexts(
        "${error.path} cambió en disco desde que se abrieron los ajustes.",
        "Recarga los ajustes y aplica de nuevo tus cambios.",
    )
    is WorktreeError.UpdateCheckFailed -> ErrorTexts(
        "No se pudo buscar actualizaciones" + (if (error.reason.isNullOrBlank()) "." else ": ${error.reason}"),
        "Comprueba tu conexión e inténtalo de nuevo más tarde.",
    )
    is WorktreeError.NotAWorktree -> ErrorTexts(
        "${error.path} no es un worktree de este repositorio.",
        "Recarga la lista; puede que la carpeta se haya eliminado.",
    )
    is WorktreeError.SecretCopyFailed -> ErrorTexts(
        "No se pudieron copiar los archivos locales al worktree.",
        "Comprueba que la carpeta del worktree admite escritura.",
    )
    is WorktreeError.LinkedFolderOccupied -> ErrorTexts(
        "No se pudo enlazar ${error.entry}: el worktree ya tiene una carpeta ${error.entry} con archivos que ShogunAi no copió.",
        "Cambia ${error.entry} a copiar en los archivos locales del proyecto, o saca esos archivos de la carpeta del worktree.",
    )
    is WorktreeError.PostCreateCommandFailed -> ErrorTexts(
        "El worktree se creó, pero falló uno de los comandos posteriores a la creación del repositorio.",
        "Lee los detalles técnicos, corrige el comando o su causa y ejecútalo dentro del worktree.",
    )
    is WorktreeError.ClipboardWriteFailed -> ErrorTexts(
        "No se pudo copiar el comando de lanzamiento al portapapeles.",
        "Vuelve a intentarlo; puede que otra aplicación esté usando el portapapeles.",
    )
    WorktreeError.GitLfsNotFound -> ErrorTexts(
        "El repositorio usa Git LFS, pero git-lfs no está instalado.",
        "Instala Git LFS desde https://git-lfs.com y ejecuta \"git lfs install\".",
    )
    is WorktreeError.BranchNotFound -> ErrorTexts(
        "No se encontró la rama \"${error.branch}\".",
        "Recarga la lista de ramas; puede que la rama se haya eliminado.",
    )
    is WorktreeError.StartPointNotFound -> ErrorTexts(
        "\"${error.ref}\" no es un commit.",
        "Elige una rama o un commit existente como punto de partida.",
    )
    is WorktreeError.NotABranch -> ErrorTexts(
        "\"${error.ref}\" no es una rama local ni de un remoto.",
        "Elige una rama existente como base.",
    )
    is WorktreeError.BranchAlreadyCheckedOut -> ErrorTexts(
        "La rama \"${error.branch}\" ya está en uso${error.path?.let { " en $it" }.orEmpty()}.",
        "Abre el worktree existente de esa rama, o elige otra rama.",
    )
    is WorktreeError.ProcessListingFailed -> ErrorTexts(
        "No se pudieron listar los procesos en ejecución.",
        "La detección de agentes no está disponible; comprueba que lsof está instalado.",
    )
    is WorktreeError.DockerUnavailable -> ErrorTexts(
        "Docker no está disponible" + if (error.reason.isNullOrBlank()) "." else ": ${error.reason}",
        "Arranca Docker e inténtalo de nuevo.",
    )
    is WorktreeError.ComposeCommandFailed -> ErrorTexts(
        "Docker Compose falló para ${error.project}: ${error.detail}",
        "Revisa el fichero de Compose y la salida de docker compose en el worktree.",
    )
    is WorktreeError.NoFreePort -> ErrorTexts(
        "No queda ningún puerto libre entre ${error.from} y ${error.to}.",
        "Libera puertos de ese rango, o elimina worktrees que no uses.",
    )
    is WorktreeError.NoEmulatorPort -> ErrorTexts(
        "No queda ningún puerto de emulador entre ${error.from} y ${error.to}.",
        "Detén los emuladores de otros worktrees, o elimina worktrees que no uses.",
    )
    is WorktreeError.ResourcePoolFull -> ErrorTexts(
        "Se alcanzó el límite de ${error.limit} ${spanishKindName(error.kind)} y ninguno se puede liberar: " +
            error.holders.joinToString("; ") { "${it.displayName} (${spanishHolderState(it.state)}${spanishProtection(it)})" } +
            spanishWaiting(error.waiting) + ".",
        "Espera a que expire una concesión, detén uno de ellos, o sube el límite en Preferencias.",
    )
    is WorktreeError.DeviceWaitTimedOut -> ErrorTexts(
        "No se liberó ningún ${spanishKindSingular(error.kind)} en ${error.waited.toMinutes()} min: " +
            error.holders.joinToString("; ") { "${it.displayName} (${spanishHolderState(it.state)}${spanishProtection(it)})" } + ".",
        "Detén uno de ellos, o sube el límite de ${error.limit} en Preferencias.",
    )
    is WorktreeError.DesktopTurnTaken -> ErrorTexts(
        error.holder.let {
            if (it == null) "Otros worktrees esperan antes el escritorio."
            else "El escritorio lo tiene ${it.displayName} hasta las ${Instant.ofEpochMilli(it.expiresAt).toLocalClockTime()}."
        },
        "Espéralo con shogun desktop acquire --wait, o libéralo desde la vista Escritorio.",
    )
    is WorktreeError.DesktopTurnWaitTimedOut -> ErrorTexts(
        "El escritorio no se liberó en ${error.waited.toMinutes()} min.",
        "Libéralo desde la vista Escritorio, o inténtalo más tarde.",
    )
    is WorktreeError.DesktopTurnHeldByOther -> ErrorTexts(
        "El turno del escritorio es de ${error.holder.displayName}.",
        "Solo ese worktree, o tú desde la vista Escritorio, puede liberarlo.",
    )
    is WorktreeError.PhysicalDeviceNotFound -> ErrorTexts(
        "Ningún dispositivo registrado se llama \"${error.query}\".",
        "Comprueba su id, alias o nombre en la vista Dispositivos.",
    )
    is WorktreeError.AmbiguousPhysicalDevice -> ErrorTexts(
        "\"${error.query}\" coincide con varios dispositivos registrados: ${error.candidates.joinToString { it.id }}.",
        "Usa el id del dispositivo.",
    )
    is WorktreeError.DuplicateDeviceAlias -> ErrorTexts(
        "${error.owner.displayName} ya usa el alias \"${error.alias}\".",
        "Elige otro alias.",
    )
    is WorktreeError.NoRecordedDeviceMatches -> ErrorTexts(
        "Ningún dispositivo registrado coincide con ${error.request.describe()}.",
        "Conecta el dispositivo una vez para que quede registrado, o revisa la vista Dispositivos.",
    )
    WorktreeError.PhysicalDevicePlatformRequired -> ErrorTexts(
        "Se podían obtener dispositivos Android e iOS.",
        "Elige la plataforma, un nombre o un modelo.",
    )
    is WorktreeError.PhysicalDeviceAlreadyHeld -> ErrorTexts(
        "${error.held.holderName} ya tiene ${error.held.device.displayName}.",
        "Libéralo primero.",
    )
    is WorktreeError.PhysicalDeviceUnavailable -> ErrorTexts(
        "Ningún dispositivo que coincida está libre: los que hay están desconectados, retirados, sin permisos o en uso.",
        "Conecta o libera un dispositivo, o espera uno con --wait.",
    )
    is SimulatorRuntimeFailure -> when (error.problem) {
        is SimulatorRuntimeProblem.Refused -> ErrorTexts("El runtime de simulador está en uso y no se ha eliminado.", "Quién lo usa aparece en el almacenamiento de simuladores; libéralo y vuelve a intentarlo.")
        is SimulatorRuntimeProblem.NotFound -> ErrorTexts("El runtime de simulador ya no está instalado.", "Se ha vuelto a leer la lista de runtimes.")
        is SimulatorRuntimeProblem.Ambiguous -> ErrorTexts("Coinciden varios runtimes de simulador.", "Elimínalo por su identificador.")
    }
    is CustomPoolFailure -> spanishCustomPoolTexts(error.problem)
    is AvdFailure -> when (val problem = error.problem) {
        is AvdProblem.CloneFailed -> ErrorTexts("No se pudo copiar el AVD del emulador para este worktree.", "Libera espacio en disco y vuelve a arrancarlo.")
        is AvdProblem.FolderMissing -> ErrorTexts("El AVD ${problem.avd} no tiene archivos.", "Revísalo en el Device Manager de Android Studio.")
        is AvdProblem.DeleteFailed -> ErrorTexts("No se pudo borrar el AVD ${problem.avd} del worktree.", "Bórralo en el Device Manager de Android Studio.")
        is AvdProblem.ListFailed -> ErrorTexts("No se pudieron buscar los AVD del worktree, así que se conservaron.", "Bórralos en el Device Manager de Android Studio.")
        is AvdProblem.EmulatorNotStopped -> ErrorTexts("${problem.serial} no se paró, así que se conservaron los AVD de su worktree.", "Cierra ese emulador y bórralos en el Device Manager de Android Studio.")
    }
    is WorktreeError.PhysicalDeviceWaitTimedOut -> ErrorTexts(
        "Ningún dispositivo quedó libre en ${error.waited.toMinutes()} min.",
        "Libera uno desde la vista Dispositivos, o inténtalo más tarde.",
    )
    is WorktreeError.AndroidSdkNotFound -> ErrorTexts(
        "No se encontró el SDK de Android.",
        "Instala el SDK de Android o define ANDROID_HOME.",
    )
    WorktreeError.NoAvdAvailable -> ErrorTexts(
        "No hay ningún emulador de Android disponible.",
        "Crea uno en el Device Manager de Android Studio.",
    )
    is WorktreeError.EmulatorBootTimeout -> ErrorTexts(
        "${error.serial} no terminó de arrancar en ${error.seconds} s.",
        "Vuelve a intentarlo; el primer arranque puede tardar.",
    )
    is WorktreeError.EmulatorUnresponsive -> ErrorTexts(
        "${error.serial} está en marcha pero no responde a adb desde hace ${error.seconds} s.",
        "Espera y vuelve a arrancarlo, o detenlo y arráncalo de nuevo.",
    )
    is WorktreeError.EmulatorDidNotExit -> ErrorTexts(
        "${error.serial} no respondió a la petición de cerrarse.",
        "Termina su proceso de emulador, el que se arrancó en el puerto ${error.consolePort}, y vuelve a arrancarlo.",
    )
    is WorktreeError.EmulatorExitedEarly -> ErrorTexts(
        "El emulador de ${error.serial} se detuvo antes de terminar de arrancar.",
        "Revisa el log del emulador en los detalles técnicos; puede que el AVD esté roto.",
    )
    is WorktreeError.AndroidToolFailed -> ErrorTexts(
        "Falló una herramienta de Android.",
        "Revisa los detalles técnicos.",
    )
    WorktreeError.NoIosRuntime -> ErrorTexts(
        "No hay ningún runtime de simulador de iOS instalado.",
        "Instala uno en Xcode > Settings > Components.",
    )
    is WorktreeError.SimulatorBootTimeout -> ErrorTexts(
        "El simulador \"${error.name}\" no terminó de arrancar en ${error.seconds} s.",
        "Vuelve a intentarlo; el primer arranque puede tardar.",
    )
    WorktreeError.IosSimulatorProviderNotDeclared -> ErrorTexts(
        "Este repositorio no usa el proveedor de simuladores de iOS.",
        "Activa el proveedor en los ajustes del proyecto.",
    )
    WorktreeError.EmulatorProviderNotDeclared -> ErrorTexts(
        "Este repositorio no usa el proveedor de emuladores.",
        "Activa el proveedor en los ajustes del proyecto.",
    )
    WorktreeError.DesktopAppProviderNotDeclared -> ErrorTexts(
        "Este repositorio no usa el proveedor de app de escritorio.",
        "Declara \"desktop-app\" con el módulo Gradle de la app en .shogunai.json.",
    )
    WorktreeError.HeadlessAppsNotSupported -> ErrorTexts(
        "Ejecutar una app de escritorio en segundo plano no está disponible en este equipo.",
        "Necesita macOS.",
    )
    is WorktreeError.HeadlessAppLaunchFailed -> ErrorTexts(
        "Falló el lanzamiento de la app de escritorio.",
        "Revisa el log del lanzamiento en los detalles técnicos.",
    )
    is WorktreeError.HeadlessAppExitedEarly -> ErrorTexts(
        "La app de escritorio se detuvo antes de mostrar su ventana.",
        "Revisa el log de la app en los detalles técnicos.",
    )
    is WorktreeError.HeadlessAppWindowTimeout -> ErrorTexts(
        "La app de escritorio no mostró ninguna ventana en ${error.seconds} s.",
        "Sigue en marcha; párala con shogun headless stop.",
    )
    WorktreeError.HeadlessAppNotRunning -> ErrorTexts(
        "La app de escritorio del worktree no está en marcha.",
        "Arráncala con shogun headless start.",
    )
    WorktreeError.HeadlessAppHasNoWindow -> ErrorTexts(
        "La app de escritorio del worktree no tiene ventana ahora mismo.",
        "Vuelve a intentarlo cuando muestre una.",
    )
    is WorktreeError.MacWindowToolFailed -> ErrorTexts(
        "Falló una herramienta de ventanas de macOS.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.HeadlessAppStopFailed -> ErrorTexts(
        "No se pudo parar la app de escritorio del worktree.",
        if (error.reason.isNullOrBlank()) "Vuelve a intentarlo con shogun headless stop." else "Revisa los detalles técnicos.",
    )
    is WorktreeError.MacPermissionMissing -> ErrorTexts(
        "macOS no ha concedido el permiso de ${spanishPermissionName(error.permission)} a la aplicación que ejecuta shogun.",
        "Concédelo en Ajustes del Sistema › Privacidad y seguridad › ${spanishPermissionName(error.permission)}.",
    )
    WorktreeError.IosSimulatorsNotSupported -> ErrorTexts(
        "Los simuladores de iOS no están disponibles en este equipo.",
        "Necesitan macOS con Xcode instalado.",
    )
    is WorktreeError.AppleToolFailed -> ErrorTexts(
        "Falló una herramienta de Xcode.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.EnvironmentFileTracked -> ErrorTexts(
        "Git rastrea el archivo de entorno \"${error.path}\", así que no se sobrescribió.",
        "Elige un archivo de entorno que Git no rastree.",
    )
    is WorktreeError.EnvironmentFileOutsideWorktree -> ErrorTexts(
        "El archivo de entorno \"${error.path}\" resuelve fuera del worktree, así que no se escribió.",
        "Elige un archivo de entorno cuyas carpetas sean carpetas reales dentro del worktree.",
    )
    is WorktreeError.WorktreeTargetNotFound -> ErrorTexts(
        "Ningún worktree coincide con \"${error.target}\".",
        "Revisa el id de tarea, la ruta o la rama.",
    )
    is WorktreeError.AmbiguousWorktreeTarget -> ErrorTexts(
        "\"${error.target}\" coincide con más de un worktree.",
        "Usa la ruta del que quieres: ${error.candidates.joinToString()}.",
    )
    is WorktreeError.CannotRemoveMainWorktree -> ErrorTexts(
        "${error.path} es el worktree principal.",
        "El worktree principal no se puede eliminar.",
    )
    is WorktreeError.WorktreeFolderInUse -> ErrorTexts(
        "Un programa está usando la carpeta de ${error.path}.",
        "Cierra la terminal, el editor o el cliente de sincronización que la use y vuelve a eliminar el worktree.${if (error.unregistered) " Git ya lo había desregistrado, así que eliminarlo de nuevo termina el trabajo." else ""}",
    )
    is WorktreeError.WorktreeLocked -> ErrorTexts(
        "${error.path} está bloqueado${error.reason?.let { " ($it)" }.orEmpty()}.",
        "Elimínalo forzándolo para saltarte el bloqueo, o desbloquéalo con git worktree unlock.",
    )
    is WorktreeError.AgentRunningInWorktree -> ErrorTexts(
        "${error.agents.joinToString()} se está ejecutando en ${error.path}.",
        "Páralo primero, o elimina el worktree forzándolo.",
    )
    is WorktreeError.InvalidMultirepo -> ErrorTexts(
        "No se puede usar el multirepo ${error.path}: ${error.detail}.",
        "Corrígelo con los comandos shogun multirepo o en los ajustes del multirepo.",
    )
    is WorktreeError.MultirepoNotFound -> ErrorTexts(
        "No se encontró ningún multirepo en ${error.path}.",
        "Añade antes la carpeta como multirepo.",
    )
    is WorktreeError.MultirepoNeedsReview -> ErrorTexts(
        "El multirepo ${error.path} no está aprobado en este equipo.",
        "Revisa sus repositorios y rutas y apruébalo desde la vista del multirepo o con shogun multirepo trust.",
    )
    is WorktreeError.BaseBranchNotFound -> ErrorTexts(
        "No se pudo resolver la rama base de ${error.repository}.",
        "Indica la rama principal del proyecto en sus ajustes.",
    )
    is WorktreeError.TourCreationFailed -> ErrorTexts(
        "No se pudo crear el repositorio de ejemplo del recorrido: falló ${error.command.joinToString(" ")}${error.detail.asSuffix()}.",
        "Comprueba que Git está instalado y funciona en una terminal, y vuelve a empezar el recorrido. No ha quedado nada a medias.",
    )
    is WorktreeError.TourAlreadyExists -> ErrorTexts(
        "La carpeta del recorrido ${error.path} ya existe.",
        "Reinicia el recorrido para sustituirla, o borra la carpeta.",
    )
    is WorktreeError.InvalidRef -> ErrorTexts(
        "\"${error.ref}\" no es una rama ni un punto de partida válidos.",
        "Los nombres de rama y los puntos de partida no pueden empezar por \"-\".",
    )
    is WorktreeError.EnvironmentFileWriteFailed -> ErrorTexts(
        "No se pudo escribir el archivo de entorno \"${error.path}\".",
        "Comprueba que la carpeta admite escritura.",
    )
    WorktreeError.HerdrNotInstalled -> ErrorTexts(
        "Herdr no está instalado.",
        "Instálalo desde https://herdr.dev y vuelve a intentarlo.",
    )
    is WorktreeError.HerdrCommandFailed -> ErrorTexts(
        "Herdr no pudo abrir el worktree.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.HerdrAgentNotStarted -> error.lostFolder?.let { folder ->
        ErrorTexts(
            "El agente no arrancó en Herdr: el shell de su panel perdió la carpeta del worktree.",
            "La carpeta se borró o su disco se volvió a montar. Ejecuta cd ${ShellQuoting.posix(folder)} en ese panel y lanza el agente, o cierra el panel y vuelve a abrirlo en Herdr.",
        )
    } ?: ErrorTexts(
        "El agente no arrancó en Herdr en $AGENT_START_SECONDS segundos.",
        "Su panel sigue abierto en Herdr: revísalo y lanza allí el agente, o vuelve a abrirlo en Herdr.",
    )
    WorktreeError.OrcaNotInstalled -> ErrorTexts(
        "Orca no está instalado.",
        "Instálalo desde https://onorca.dev y vuelve a intentarlo.",
    )
    WorktreeError.OrcaNotStarted -> ErrorTexts(
        "Orca no arrancó en $ORCA_START_SECONDS segundos.",
        "Abre Orca tú mismo y vuelve a intentarlo.",
    )
    is WorktreeError.OrcaCommandFailed -> ErrorTexts(
        "No se pudo abrir el worktree en Orca.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.OrcaAgentNotStarted -> ErrorTexts(
        "El agente no arrancó en Orca en $AGENT_START_SECONDS segundos.",
        "Su terminal sigue abierta en Orca: revísala y lanza allí el agente, o vuelve a abrirlo en Orca.",
    )
    is WorktreeError.OrcaMultirepoFolderNotOpen -> ErrorTexts(
        "Orca no tiene ningún espacio de trabajo para ${error.folder}.",
        "Solo la app de Orca puede añadir una carpeta que no es un repositorio Git. En Orca, añade la carpeta como proyecto e importa sus repositorios como grupo, y luego añade un espacio de trabajo de carpeta a ese grupo; o añádela y elige \"Abrir como carpeta\". Después vuelve a intentarlo.",
    )
    is WorktreeError.TerminalLaunchFailed -> ErrorTexts(
        "${error.terminal.displayName} no pudo abrir el worktree.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.TerminalAutomationRefused -> ErrorTexts(
        "macOS no permitió que ShogunAi controle ${error.terminal.displayName}.",
        "Permítelo en Ajustes del Sistema > Privacidad y seguridad > Automatización y vuelve a intentarlo.",
    )
    is WorktreeError.TerminalUnsupported -> ErrorTexts(
        "No se puede usar ${error.terminal.displayName}: ${error.reason}.",
        "Elige otro terminal en Preferencias.",
    )
    is WorktreeError.EditorLaunchFailed -> ErrorTexts(
        "${error.editor.displayName} no pudo abrir el worktree.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.ClaudeDesktopLaunchFailed -> ErrorTexts(
        "Claude Desktop no pudo abrir el worktree.",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.FolderOpenFailed -> ErrorTexts(
        "No se pudo mostrar \"${error.path}\".",
        "Revisa los detalles técnicos.",
    )
    is WorktreeError.GitCommandFailed -> spanishGitTexts(gitCause)
}

private fun spanishPermissionName(permission: MacPermission): String = when (permission) {
    MacPermission.SCREEN_RECORDING -> "Grabación de pantalla"
    MacPermission.ACCESSIBILITY -> "Accesibilidad"
}

internal fun spanishLocalFilesFix(files: List<UnavailableLocalFile>): String {
    val reasons = files.map { it.reason }
    val fixes = listOfNotNull(
        "crea los que faltan ahí".takeIf { reasons.any { it is UnavailableReason.Missing } },
        "restaura los destinos de los enlaces rotos".takeIf { reasons.any { it is UnavailableReason.BrokenLink } },
        "da permiso de lectura a tu usuario sobre los que no se pueden leer".takeIf { reasons.any { it is UnavailableReason.Unreadable } },
    )
    val removals = listOfNotNull(
        "los archivos locales del proyecto".takeIf { files.any { it.origin == LocalFileOrigin.PROJECT } },
        ".shogunai.json o .worktreeinclude".takeIf { files.any { it.origin == LocalFileOrigin.REPOSITORY } },
    )
    return fixes.joinToString(", ").replaceFirstChar { it.uppercase() } + ", o quítalos de " + removals.joinToString(" y ") + "."
}
