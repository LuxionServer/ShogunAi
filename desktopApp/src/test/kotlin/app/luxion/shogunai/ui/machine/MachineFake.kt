package app.luxion.shogunai.ui.machine

import app.luxion.shogunai.MachineUseCases
import app.luxion.shogunai.domain.model.ComposeDownReport
import app.luxion.shogunai.domain.model.ComposeLeftoversReport
import app.luxion.shogunai.domain.model.ComposeResource
import app.luxion.shogunai.domain.model.DaemonProcess
import app.luxion.shogunai.domain.model.DaemonStopReport
import app.luxion.shogunai.domain.model.DerivedDataDeletion
import app.luxion.shogunai.domain.model.DerivedDataListing
import app.luxion.shogunai.domain.model.DerivedDataQuota
import app.luxion.shogunai.domain.model.DerivedDataQuotaMode
import app.luxion.shogunai.domain.model.DerivedDataTrim
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.MavenDaemonProcess
import app.luxion.shogunai.domain.model.MavenDaemonStopReport
import app.luxion.shogunai.domain.model.MeasuredSize
import app.luxion.shogunai.domain.model.PackageCacheSizes
import app.luxion.shogunai.domain.model.PoolUsage
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.ResourceKind
import app.luxion.shogunai.domain.model.ResourceSettings
import app.luxion.shogunai.domain.model.SimulatorDevice
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeComposeProject
import app.luxion.shogunai.domain.model.WorktreeEmulator
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.DeviceStart
import app.luxion.shogunai.domain.usecase.GradleTrim
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow

internal class MachineFake {
    var daemons: Result<List<DaemonProcess>> = Result.success(emptyList())
    var stopDaemons: Result<DaemonStopReport> = Result.success(DaemonStopReport())
    var derivedData: Result<DerivedDataListing> = Result.success(DerivedDataListing(emptyList(), null))
    var sizes: Map<String, Long?> = emptyMap()
    var measureGate: CompletableDeferred<Unit>? = null
    var compilationCache: Result<Long?> = Result.success(7_000L)
    var packageCaches: Result<PackageCacheSizes> = Result.success(PackageCacheSizes())
    var deletion: Result<DerivedDataDeletion> = Result.success(DerivedDataDeletion())
    var emulatorStates: (ProjectConfig) -> Result<Map<String, WorktreeEmulator>> = { Result.success(emptyMap()) }
    var running: Result<Map<String, EmulatorState>> = Result.success(emptyMap())
    var startedEmulator: Result<DeviceStart<WorktreeEmulator>> = Result.failure(IllegalStateException("no emulator"))
    var pools: Map<ResourceKind, PoolUsage> = emptyMap()
    var trim: Result<GradleTrim> = Result.success(GradleTrim(limit = null))
    var settings = ResourceSettings()
    var stopEmulator: Result<WorktreeEmulator?> = Result.success(null)
    var stopSerials: Result<List<WorktreeEmulator>> = Result.success(emptyList())
    var simulatorStates: (ProjectConfig) -> Result<Map<String, WorktreeSimulator>> = { Result.success(emptyMap()) }
    var startedSimulator: Result<DeviceStart<WorktreeSimulator>> = Result.failure(IllegalStateException("no simulator"))
    var orphans: Result<List<SimulatorDevice>> = Result.success(emptyList())
    var deleteSimulators: Result<List<String>>? = null
    var derivedDataTrim: (Long) -> Result<DerivedDataTrim> = { Result.success(DerivedDataTrim(it, 0L, 0L)) }
    var quota: suspend (ResourceSettings) -> DerivedDataQuota = { settings ->
        DerivedDataQuota(settings.quotaMode, settings.fixedDerivedDataQuotaBytes.takeIf { settings.quotaMode == DerivedDataQuotaMode.FIXED })
    }
    var mavenDaemons: Result<List<MavenDaemonProcess>> = Result.success(emptyList())
    var stopMaven: Result<MavenDaemonStopReport> = Result.success(MavenDaemonStopReport())
    var composeProjects: Result<List<WorktreeComposeProject>> = Result.success(emptyList())
    var leftovers: Result<List<ComposeResource>> = Result.success(emptyList())
    var leftoversRemoval = ComposeLeftoversReport()
    var downReport = ComposeDownReport()
    var deviceGate: CompletableDeferred<Unit>? = null

    val composeRoots = mutableListOf<String?>()
    val removedLeftovers = mutableListOf<String>()
    val stoppedSerials = mutableListOf<List<String>>()
    var compilationCacheMeasurements = 0
    var daemonListings = 0
    var derivedDataListings = 0
    var trims = 0
    var quotaResolutions = 0
    var quotaGate: CompletableDeferred<Unit>? = null

    fun useCases() = MachineUseCases(
        listDaemons = { daemonListings++; daemons },
        stopDaemons = { deviceGate?.await(); stopDaemons },
        listDerivedData = { derivedDataListings++; derivedData },
        measureDerivedData = { folders, _ ->
            flow {
                folders.forEach { folder ->
                    measureGate?.await()
                    emit(MeasuredSize(folder.path, sizes[folder.path]))
                }
            }
        },
        measureCompilationCache = { compilationCacheMeasurements++; compilationCache },
        measurePackageCaches = { packageCaches },
        deleteOrphanedDerivedData = { deviceGate?.await(); deletion },
        readEmulatorStates = { config, _ -> emulatorStates(config) },
        readRunningEmulators = { running },
        startEmulator = { _, _ -> startedEmulator },
        readPool = { kind, _, _, _ -> pools[kind]?.let { Result.success(it) } ?: Result.failure(IllegalStateException("no pool")) },
        trimGradleDaemons = { trims++; trim },
        resourceSettings = { settings },
        stopEmulator = { _, _ -> deviceGate?.await(); stopEmulator },
        stopEmulatorSerials = { _, serials -> deviceGate?.await(); stoppedSerials += serials; stopSerials },
        readSimulatorStates = { config, _ -> simulatorStates(config) },
        startSimulator = { _, _ -> startedSimulator },
        stopSimulator = { _, _ -> Result.success(null) },
        readSimulatorOrphans = { orphans },
        deleteSimulators = { udids -> deviceGate?.await(); deleteSimulators ?: Result.success(udids) },
        trimDerivedData = { quotaBytes, _, _ -> derivedDataTrim(quotaBytes) },
        resolveDerivedDataQuota = { settings, _ -> quotaResolutions++; quotaGate?.await(); quota(settings) },
        listMavenDaemons = { mavenDaemons },
        stopMavenDaemons = { deviceGate?.await(); stopMaven },
        listComposeProjects = { _, _, root -> composeRoots += root; composeProjects },
        takeDownComposeProjects = { deviceGate?.await(); downReport },
        listComposeLeftovers = { _, _ -> leftovers },
        removeComposeLeftovers = { config, _, _ -> deviceGate?.await(); removedLeftovers += config.baseRepositoryPath; leftoversRemoval },
    )

    companion object {
        fun project(id: String, worktreesRoot: String = "/home/dev/projects") = Project(
            id = id,
            name = id,
            config = ProjectConfig(baseRepositoryPath = "/home/dev/projects/$id", worktreesRoot = worktreesRoot, secretFiles = emptyList()),
        )

        fun worktree(name: String) = Worktree(path = "/home/dev/projects/$name", branch = "feature/$name")

        fun machineProject(id: String, worktrees: List<Worktree>?, vararg declares: MachineResource, compilationCache: Boolean = false, worktreesRoot: String = "/home/dev/projects") =
            MachineProject(project(id, worktreesRoot), worktrees, declares.toSet(), compilationCache = compilationCache)
    }
}
