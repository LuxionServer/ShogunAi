package app.luxion.shogunai.domain.model

data class RepositoryProvisioning(
    val copyPatterns: List<String> = emptyList(),
    val linkPatterns: List<String> = emptyList(),
    val postCreateCommands: List<List<String>> = emptyList(),
    val worktreeIncludePatterns: List<String> = emptyList(),
    val providers: RepositoryProviders = RepositoryProviders(),
    val environment: EnvironmentDeclaration = EnvironmentDeclaration(),
    val pools: List<CustomPool> = emptyList(),
    val overlapIgnore: List<String> = emptyList(),
) {
    val allPatterns: List<String> get() = (copyPatterns + worktreeIncludePatterns).distinct()

    val isEmpty: Boolean get() = allPatterns.isEmpty()

    companion object {
        const val CONFIG_FILE_NAME = ".shogunai.json"
        const val WORKTREE_INCLUDE_FILE_NAME = ".worktreeinclude"
    }
}

data class RepositoryProviders(
    val gradle: GradleProvider? = null,
    val emulator: EmulatorProvider? = null,
    val iosSimulator: IosSimulatorProvider? = null,
    val xcode: XcodeProvider? = null,
    val maven: MavenProvider? = null,
    val dockerCompose: DockerComposeProvider? = null,
    val desktopApp: DesktopAppProvider? = null,
    val flutter: FlutterProvider? = null,
    val node: NodeProvider? = null,
    val python: PythonProvider? = null,
)

data class GradleProvider(
    val daemonMaxHeap: String? = null,
    val idleTimeoutMinutes: Int? = null,
    val kotlinDaemonMaxHeap: String? = null,
) {
    val hasSettings: Boolean get() = daemonMaxHeap != null || idleTimeoutMinutes != null || kotlinDaemonMaxHeap != null
}

data class EmulatorProvider(val preferredAvd: String? = null, val audio: Boolean = false)

data class IosSimulatorProvider(val device: String? = null, val runtime: String? = null)

data class XcodeProvider(val compilationCache: Boolean = false, val cocoaPods: Boolean = false)

data class MavenProvider(val mavenMaxHeap: String? = null)

data class DockerComposeProvider(val portVariables: List<String> = emptyList())

data object FlutterProvider

data object NodeProvider

data object PythonProvider

data class DesktopAppProvider(val module: String, val isolatedHome: Boolean = true)

enum class ProvisionMode { COPIED, LINKED, COPIED_INSTEAD_OF_LINKING }

data class ProvisionedFile(val path: String, val mode: ProvisionMode)

enum class ProvisionDriftState { MISSING, DIFFERS, NOT_LINKED, DELETED_IN_BASE }

data class ProvisionDrift(val path: String, val state: ProvisionDriftState)
