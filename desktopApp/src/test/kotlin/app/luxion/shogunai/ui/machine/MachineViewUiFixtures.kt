package app.luxion.shogunai.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import app.luxion.shogunai.MachineUseCases
import app.luxion.shogunai.domain.model.ComposeDownReport
import app.luxion.shogunai.domain.model.ComposeLeftoversReport
import app.luxion.shogunai.domain.model.ComposeResource
import app.luxion.shogunai.domain.model.DaemonProcess
import app.luxion.shogunai.domain.model.DaemonStopReport
import app.luxion.shogunai.domain.model.DerivedDataDeletion
import app.luxion.shogunai.domain.usecase.DeviceStart
import app.luxion.shogunai.domain.model.DerivedDataFolder
import app.luxion.shogunai.domain.model.DerivedDataListing
import app.luxion.shogunai.domain.model.MavenDaemonProcess
import app.luxion.shogunai.domain.model.MavenDaemonStopReport
import app.luxion.shogunai.domain.model.MeasuredSize
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.PoolUsage
import app.luxion.shogunai.domain.model.ResourceKind
import app.luxion.shogunai.domain.model.ResourceSettings
import app.luxion.shogunai.domain.model.SimulatorDevice
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeComposeProject
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.GradleTrim
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.i18n.LocalStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

val viewProject = Project("main-repo", "main-repo", ProjectConfig("/home/dev/projects/main-repo", "/home/dev/projects/worktrees", emptyList()))
val viewMainWorktree = Worktree("/home/dev/projects/main-repo", "develop", isMain = true)
val viewTaskWorktree = Worktree("/home/dev/projects/worktrees/TASK-1", "feature/TASK-1")

fun viewMachineProject(vararg resources: MachineResource) =
    MachineProject(viewProject, listOf(viewMainWorktree, viewTaskWorktree), resources.toSet())

fun viewUseCases(
    listDaemons: suspend (List<String>) -> Result<List<DaemonProcess>> = { Result.success(emptyList()) },
    stopDaemons: suspend (List<Long>?) -> Result<DaemonStopReport> = { Result.success(DaemonStopReport()) },
    listDerivedData: suspend (List<MachineProject>) -> Result<DerivedDataListing> = { Result.success(DerivedDataListing(emptyList(), null)) },
    measureDerivedData: (List<DerivedDataFolder>, Boolean) -> Flow<MeasuredSize> = { _, _ -> emptyFlow() },
    deleteOrphanedDerivedData: suspend () -> Result<DerivedDataDeletion> = { Result.success(DerivedDataDeletion()) },
    readSimulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeSimulator>> = { _, _ -> Result.success(emptyMap()) },
    startSimulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeSimulator>> = { _, _ -> Result.failure(IllegalStateException()) },
    readSimulatorOrphans: suspend (ProjectConfig) -> Result<List<SimulatorDevice>> = { Result.success(emptyList()) },
    readPool: suspend (ResourceKind, ProjectConfig, List<Worktree>?, List<DaemonProcess>?) -> Result<PoolUsage> = { _, _, _, _ -> Result.failure(IllegalStateException()) },
    deleteSimulators: suspend (List<String>) -> Result<List<String>> = { Result.success(it) },
    listMavenDaemons: suspend () -> Result<List<MavenDaemonProcess>> = { Result.success(emptyList()) },
    stopMavenDaemons: suspend (List<Long>?) -> Result<MavenDaemonStopReport> = { Result.success(MavenDaemonStopReport()) },
    listComposeProjects: suspend (ProjectConfig, List<Worktree>, String?) -> Result<List<WorktreeComposeProject>> = { _, _, _ -> Result.success(emptyList()) },
    takeDownComposeProjects: suspend (List<String>) -> ComposeDownReport = { ComposeDownReport(takenDown = it) },
    listComposeLeftovers: suspend (ProjectConfig, List<Worktree>) -> Result<List<ComposeResource>> = { _, _ -> Result.success(emptyList()) },
    removeComposeLeftovers: suspend (ProjectConfig, List<ComposeResource>, Boolean) -> ComposeLeftoversReport = { _, _, _ -> ComposeLeftoversReport() },
) = MachineUseCases(
    listDaemons = listDaemons,
    stopDaemons = stopDaemons,
    listDerivedData = listDerivedData,
    measureDerivedData = measureDerivedData,
    measureCompilationCache = { Result.success(null) },
    deleteOrphanedDerivedData = deleteOrphanedDerivedData,
    readEmulatorStates = { _, _ -> Result.success(emptyMap()) },
    readRunningEmulators = { Result.success(emptyMap()) },
    startEmulator = { _, _ -> Result.failure(IllegalStateException()) },
    readPool = readPool,
    trimGradleDaemons = { Result.success(GradleTrim(limit = null)) },
    resourceSettings = { ResourceSettings() },
    stopEmulator = { _, _ -> Result.success(null) },
    stopEmulatorSerials = { _, _ -> Result.success(emptyList()) },
    readSimulatorStates = readSimulatorStates,
    startSimulator = startSimulator,
    stopSimulator = { _, _ -> Result.success(null) },
    readSimulatorOrphans = readSimulatorOrphans,
    deleteSimulators = deleteSimulators,
    listMavenDaemons = listMavenDaemons,
    stopMavenDaemons = stopMavenDaemons,
    listComposeProjects = listComposeProjects,
    takeDownComposeProjects = takeDownComposeProjects,
    listComposeLeftovers = listComposeLeftovers,
    removeComposeLeftovers = removeComposeLeftovers,
)

class ShownMachine(val machine: MachineResources, val job: Job) {
    val opened = mutableListOf<Pair<String, String>>()
}

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.showMachine(
    useCases: MachineUseCases,
    resource: MachineResource,
    projects: List<MachineProject> = listOf(viewMachineProject(resource)),
    view: @Composable (MachineResources, (String, String) -> Unit) -> Unit,
): ShownMachine {
    val job = Job()
    val machine = MachineResources(
        scope = CoroutineScope(Dispatchers.Unconfined + job),
        useCases = useCases,
        projects = { projects },
        pathExists = { true },
        ioDispatcher = Dispatchers.Unconfined,
    )
    val shown = ShownMachine(machine, job)
    machine.show(resource)
    setContent {
        CompositionLocalProvider(LocalStrings provides EnglishStrings) {
            MaterialTheme { view(machine) { projectId, path -> shown.opened += projectId to path } }
        }
    }
    return shown
}
