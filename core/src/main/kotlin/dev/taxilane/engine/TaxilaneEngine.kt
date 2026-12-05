package dev.taxilane.engine

import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.SimulatorSettings
import dev.taxilane.domain.usecase.AcquireBuildSlotUseCase
import dev.taxilane.domain.usecase.AcquireDesktopTurnUseCase
import dev.taxilane.domain.usecase.AcquireCustomPoolUseCase
import dev.taxilane.domain.usecase.BuildTurnLedger
import dev.taxilane.domain.usecase.AcquirePhysicalDeviceUseCase
import dev.taxilane.domain.usecase.CustomPoolLedger
import dev.taxilane.domain.usecase.ReadCustomPoolsUseCase
import dev.taxilane.domain.usecase.ReleaseCustomPoolUseCase
import dev.taxilane.domain.usecase.AcquireWorktreeResourceUseCase
import dev.taxilane.domain.usecase.CaptureHeadlessAppUseCase
import dev.taxilane.domain.usecase.CheckGradleBuildCacheUseCase
import dev.taxilane.domain.usecase.CloseOrcaTerminalsUseCase
import dev.taxilane.domain.usecase.ConfigureMultirepoUseCase
import dev.taxilane.domain.usecase.CreateGroupUseCase
import dev.taxilane.domain.usecase.DeleteOrphanedDerivedDataUseCase
import dev.taxilane.domain.usecase.DeleteUnusedSwiftBuildsUseCase
import dev.taxilane.domain.usecase.DeleteSimulatorRuntimeUseCase
import dev.taxilane.domain.usecase.DeleteSimulatorsUseCase
import dev.taxilane.domain.usecase.DeleteUnavailableDevicesUseCase
import dev.taxilane.domain.usecase.DesktopTurnLedger
import dev.taxilane.domain.usecase.DetectMobileSecretsUseCase
import dev.taxilane.domain.usecase.DetectGroupsUseCase
import dev.taxilane.domain.usecase.DetectRepositoryStacksUseCase
import dev.taxilane.domain.usecase.DetectRunningAgentsUseCase
import dev.taxilane.domain.usecase.HeadlessAppWorktrees
import dev.taxilane.domain.usecase.ListComposeLeftoversUseCase
import dev.taxilane.domain.usecase.ListComposeProjectsUseCase
import dev.taxilane.domain.usecase.ListDerivedDataUseCase
import dev.taxilane.domain.usecase.ListSimulatorStorageUseCase
import dev.taxilane.domain.usecase.ListGradleDaemonsUseCase
import dev.taxilane.domain.usecase.ListMavenDaemonsUseCase
import dev.taxilane.domain.usecase.MachineProviderContributions
import dev.taxilane.domain.usecase.ManagePhysicalDevicesUseCase
import dev.taxilane.domain.usecase.MeasureDerivedDataUseCase
import dev.taxilane.domain.usecase.MultirepoSharedEnvironment
import dev.taxilane.domain.usecase.OrcaWorktreeReader
import dev.taxilane.domain.usecase.PhysicalDeviceLedger
import dev.taxilane.domain.usecase.PrepareCocoaPodsUseCase
import dev.taxilane.domain.usecase.PrepareWorktreeEnvironmentUseCase
import dev.taxilane.domain.usecase.ReadAgentActivityUseCase
import dev.taxilane.domain.usecase.ReadBuildTurnUseCase
import dev.taxilane.domain.usecase.ReadDesktopTurnUseCase
import dev.taxilane.domain.usecase.ReadEmulatorStatesUseCase
import dev.taxilane.domain.usecase.ReadHeadlessAppUseCase
import dev.taxilane.domain.usecase.ReadPhysicalDevicesUseCase
import dev.taxilane.domain.usecase.ReadReleaseRecordUseCase
import dev.taxilane.domain.usecase.ReadResourcePoolUseCase
import dev.taxilane.domain.usecase.ReadSimulatorStatesUseCase
import dev.taxilane.domain.usecase.ReadWorktreeStatusUseCase
import dev.taxilane.domain.usecase.ReleaseBuildSlotUseCase
import dev.taxilane.domain.usecase.ReleaseDesktopTurnUseCase
import dev.taxilane.domain.usecase.ReleasePhysicalDeviceUseCase
import dev.taxilane.domain.usecase.ReleaseWorktreeResourcesUseCase
import dev.taxilane.domain.usecase.RemoveComposeLeftoversUseCase
import dev.taxilane.domain.usecase.RenewWorktreeLeasesUseCase
import dev.taxilane.domain.usecase.ResolveBaseBranchUseCase
import dev.taxilane.domain.usecase.ResolveDerivedDataQuotaUseCase
import dev.taxilane.domain.usecase.ResolveFlutterPackagesUseCase
import dev.taxilane.domain.usecase.PrepareNodeDependenciesUseCase
import dev.taxilane.domain.usecase.PreparePythonEnvironmentUseCase
import dev.taxilane.domain.usecase.ResolveMultirepoUseCase
import dev.taxilane.domain.usecase.ResolveRepositoryUseCase
import dev.taxilane.domain.usecase.ResolveResourceLimitsUseCase
import dev.taxilane.domain.usecase.RunInBuildTurnUseCase
import dev.taxilane.domain.usecase.ResolveStartPointUseCase
import dev.taxilane.domain.usecase.ResolveWorktreeEnvironmentUseCase
import dev.taxilane.domain.usecase.RunComposeProjectUseCase
import dev.taxilane.domain.usecase.ShowEmulatorInOrcaUseCase
import dev.taxilane.domain.usecase.StartHeadlessAppUseCase
import dev.taxilane.domain.usecase.StartWorktreeEmulatorUseCase
import dev.taxilane.domain.usecase.StartWorktreeSimulatorUseCase
import dev.taxilane.domain.usecase.StopGradleDaemonsUseCase
import dev.taxilane.domain.usecase.StopHeadlessAppUseCase
import dev.taxilane.domain.usecase.StopMavenDaemonsUseCase
import dev.taxilane.domain.usecase.StopWorktreeEmulatorUseCase
import dev.taxilane.domain.usecase.WorktreeAvdRemoval
import dev.taxilane.domain.usecase.StopWorktreeSimulatorUseCase
import dev.taxilane.domain.usecase.TakeDownComposeProjectsUseCase
import dev.taxilane.domain.usecase.TrimDerivedDataUseCase
import dev.taxilane.domain.usecase.TrimGradleDaemonsUseCase
import dev.taxilane.domain.usecase.WriteEnvironmentFileUseCase
import dev.taxilane.domain.usecase.effectiveGradleJvmArgs
import dev.taxilane.domain.model.sameDirectory

class TaxilaneEngine(
    val ports: EnginePorts,
    val options: EngineOptions = EngineOptions(),
) {
    private val executor = ports.executor
    private val fileManager = ports.fileManager
    private val provisioningSource = ports.provisioningSource

    val isMac: Boolean = ports.derivedData.isSupported()

    val contributions = MachineProviderContributions(
        ports.appleSimulators,
        ::simulatorSettingsFor,
        gradleJvmArgsFor = { repository -> effectiveGradleJvmArgs(fileManager, ports.gradleUserHome, repository) },
        fileManager = fileManager,
        userHome = ports.userHome,
        isMac = isMac,
    )

    val resolveRepository = ResolveRepositoryUseCase(executor)
    val resolveStartPoint = ResolveStartPointUseCase(executor)
    val resolveBaseBranch = ResolveBaseBranchUseCase(executor)
    val readWorktreeStatus = ReadWorktreeStatusUseCase(executor, fileManager)
    val detectGroups = DetectGroupsUseCase(executor)
    val detectStacks = DetectRepositoryStacksUseCase(fileManager)
    val detectMobileSecrets = DetectMobileSecretsUseCase(executor, fileManager, provisioningSource)
    val checkGradleBuildCache = CheckGradleBuildCacheUseCase(fileManager, ports.gradleUserHome)
    val resolveMultirepo = ResolveMultirepoUseCase(ports.multirepos, executor, fileManager)
    val configureMultirepo = ConfigureMultirepoUseCase(ports.multirepos, resolveMultirepo, ports.projectRepository, executor)
    val sharedEnvironment = MultirepoSharedEnvironment(resolveMultirepo, executor)

    val resolveEnvironment: ResolveWorktreeEnvironmentUseCase = ResolveWorktreeEnvironmentUseCase(
        executor,
        provisioningSource,
        ports.environmentStateStore,
        ports.portProbe,
        contributions,
        options.environmentCache,
        ports.trust,
        ports.composeRegistry,
        sharedEnvironment,
        deviceVariables = { worktree -> physicalDeviceLedger.variablesFor(worktree) + customPoolLedger.variablesFor(worktree) },
    )

    private suspend fun adminDirectoryOf(worktreePath: String): String = resolveEnvironment.directoriesOf(worktreePath).admin

    val readAgentActivity = ReadAgentActivityUseCase(ports.agentSessions)
    val resolveLimits = ResolveResourceLimitsUseCase(ports.resourceLimits, ports.machineCapacity)
    val listGradleDaemons = ListGradleDaemonsUseCase(ports.gradleDaemons, fileManager)
    val stopGradleDaemons = StopGradleDaemonsUseCase(ports.gradleDaemons, executor)
    val trimGradleDaemons = TrimGradleDaemonsUseCase(listGradleDaemons, stopGradleDaemons, resolveLimits)
    val listMavenDaemons = ListMavenDaemonsUseCase(ports.mavenDaemons, fileManager)
    val stopMavenDaemons = StopMavenDaemonsUseCase(ports.mavenDaemons, executor)

    val readPool = ReadResourcePoolUseCase(
        resolveEnvironment,
        ports.environmentStateStore,
        fileManager,
        ports.androidSdk,
        ports.appleSimulators,
        resolveLimits,
        listGradleDaemons,
        agentActivity = readAgentActivity::invoke,
        clock = options.clock,
    )
    val readReleaseRecord = ReadReleaseRecordUseCase(resolveEnvironment, ports.environmentStateStore)
    val renewLeases = RenewWorktreeLeasesUseCase(resolveEnvironment, ports.environmentStateStore, deviceLeases = ports.deviceLeases)
    val writeEnvironmentFile = WriteEnvironmentFileUseCase(executor, fileManager, provisioningSource)
    val acquireResource = AcquireWorktreeResourceUseCase(
        provisioningSource,
        resolveEnvironment,
        writeEnvironmentFile,
        ports.environmentStateStore,
        ports.portProbe,
        ports.appleSimulators,
        ports.androidSdk,
        readPool,
        { requested -> contributions.requesting(requested) },
        ports.deviceWaitQueue,
        ports.processLiveness,
        clock = options.clock,
        sleep = options.pauseWhileWaiting,
    )
    val prepareEnvironment = PrepareWorktreeEnvironmentUseCase(
        resolveEnvironment,
        writeEnvironmentFile,
        PrepareCocoaPodsUseCase(executor, fileManager, provisioningSource, isMacOs = isMac),
        ResolveFlutterPackagesUseCase(executor, fileManager, provisioningSource),
        PrepareNodeDependenciesUseCase(executor, fileManager, provisioningSource, isMacOs = isMac),
        PreparePythonEnvironmentUseCase(executor, fileManager, provisioningSource, windows = ports.hostOs.isWindows),
    )

    val startSimulator = StartWorktreeSimulatorUseCase(provisioningSource, ports.appleSimulators, acquireResource, resolveEnvironment)
    val stopSimulator = StopWorktreeSimulatorUseCase(provisioningSource, ports.appleSimulators, resolveEnvironment)
    val readSimulatorStates = ReadSimulatorStatesUseCase(provisioningSource, ports.appleSimulators, resolveEnvironment)
    val deleteSimulators = DeleteSimulatorsUseCase(provisioningSource, ports.appleSimulators, resolveEnvironment)
    val listSimulatorStorage = ListSimulatorStorageUseCase(
        ports.appleSimulators,
        ports.dyldCaches,
        ports.projectRepository,
        provisioningSource,
        resolveEnvironment::recordedOnMachine,
    )
    val deleteSimulatorRuntime = DeleteSimulatorRuntimeUseCase(listSimulatorStorage, ports.appleSimulators)
    val deleteUnavailableSimulators = DeleteUnavailableDevicesUseCase(ports.appleSimulators)

    val startEmulator = StartWorktreeEmulatorUseCase(provisioningSource, resolveEnvironment, acquireResource, ports.androidSdk)
    val stopEmulator = StopWorktreeEmulatorUseCase(provisioningSource, resolveEnvironment, ports.androidSdk)
    val readEmulatorStates = ReadEmulatorStatesUseCase(provisioningSource, resolveEnvironment, ports.androidSdk)
    val removeWorktreeAvds = WorktreeAvdRemoval(provisioningSource, ports.androidSdk, resolveEnvironment, stopEmulator)
    val showEmulatorInOrca = ShowEmulatorInOrcaUseCase(ports.orca)

    val releaseResources = ReleaseWorktreeResourcesUseCase(
        provisioningSource,
        readEmulatorStates,
        stopEmulator,
        readSimulatorStates,
        stopSimulator,
        listGradleDaemons,
        stopGradleDaemons,
    )

    val headlessWorktrees = HeadlessAppWorktrees(provisioningSource, ::adminDirectoryOf, ports.headlessLauncher, ports.appWindows, fileManager)
    val startHeadlessApp = StartHeadlessAppUseCase(headlessWorktrees, ports.headlessLauncher, ports.appWindows, fileManager, options.pauseWhileStartingApp)
    val stopHeadlessApp = StopHeadlessAppUseCase(headlessWorktrees, ports.headlessLauncher)
    val readHeadlessApp = ReadHeadlessAppUseCase(headlessWorktrees, ports.appWindows)
    val captureHeadlessApp = CaptureHeadlessAppUseCase(headlessWorktrees, ports.appWindows)

    val desktopTurnLedger = DesktopTurnLedger(
        ports.desktopTurns,
        ports.environmentStateStore,
        ports.deviceWaitQueue,
        ports.processLiveness,
        ::adminDirectoryOf,
        clock = options.clock,
        sleep = options.pauseWhileWaiting,
    )
    val acquireDesktopTurn = AcquireDesktopTurnUseCase(desktopTurnLedger, resolveLimits::desktopTurnDuration)
    val releaseDesktopTurn = ReleaseDesktopTurnUseCase(desktopTurnLedger)
    val readDesktopTurn = ReadDesktopTurnUseCase(desktopTurnLedger)

    val buildTurnLedger = BuildTurnLedger(
        ports.buildTurns,
        ports.environmentStateStore,
        ports.deviceWaitQueue,
        ports.processLiveness,
        ::adminDirectoryOf,
        resolveLimits::buildSlots,
        clock = options.clock,
        sleep = options.pauseWhileWaiting,
    )
    val acquireBuildSlot = AcquireBuildSlotUseCase(buildTurnLedger)
    val releaseBuildSlot = ReleaseBuildSlotUseCase(buildTurnLedger)
    val readBuildTurn = ReadBuildTurnUseCase(buildTurnLedger)
    val runInBuildTurn = RunInBuildTurnUseCase(acquireBuildSlot, releaseBuildSlot, ports.foregroundCommands)

    val physicalDeviceLedger: PhysicalDeviceLedger = PhysicalDeviceLedger(
        ports.physicalDevices,
        ports.deviceInventory,
        ports.deviceLeases,
        ports.environmentStateStore,
        ports.deviceWaitQueue,
        ports.processLiveness,
        ::adminDirectoryOf,
        resolveLimits::leaseDuration,
        agentActivity = readAgentActivity::invoke,
        clock = options.clock,
        sleep = options.pauseWhileWaiting,
    )
    val readPhysicalDevices = ReadPhysicalDevicesUseCase(physicalDeviceLedger)
    val acquirePhysicalDevice = AcquirePhysicalDeviceUseCase(physicalDeviceLedger)
    val releasePhysicalDevice = ReleasePhysicalDeviceUseCase(physicalDeviceLedger)
    val managePhysicalDevices = ManagePhysicalDevicesUseCase(physicalDeviceLedger)

    val customPoolLedger: CustomPoolLedger = CustomPoolLedger(
        provisioningSource,
        ports.trust,
        ports.poolLeases,
        ports.environmentStateStore,
        ports.deviceWaitQueue,
        ports.processLiveness,
        resolveEnvironment::directoriesOf,
        { worktree -> resolveRepository(worktree).getOrThrow() },
        executor,
        fileManager::isDirectory,
        resolveLimits::leaseDuration,
        agentActivity = readAgentActivity::invoke,
        clock = options.clock,
        sleep = options.pauseWhileWaiting,
    )
    val readCustomPools = ReadCustomPoolsUseCase(customPoolLedger)
    val acquireCustomPool = AcquireCustomPoolUseCase(customPoolLedger)
    val releaseCustomPool = ReleaseCustomPoolUseCase(customPoolLedger)

    val orcaReader = OrcaWorktreeReader(ports.orca, ports.orcaWorkspaces, ports.userHome)
    val closeOrcaTerminals = CloseOrcaTerminalsUseCase(ports.orca)
    val detectRunningAgents = DetectRunningAgentsUseCase(
        executor,
        ports.herdr,
        ports.agentSessions,
        claudeSessions = ports.claudeSessions,
        orca = orcaReader,
    )

    val listDerivedData = ListDerivedDataUseCase(ports.derivedData, ports.derivedDataSizes, ports.packageCaches, ports.swiftBuilds)
    val listDerivedDataFolders = ListDerivedDataUseCase(ports.derivedData, ports.derivedDataSizes, swiftBuilds = ports.swiftBuilds)
    val measureDerivedData = MeasureDerivedDataUseCase(ports.derivedData, ports.derivedDataSizes, swiftBuilds = ports.swiftBuilds)
    val deleteOrphanedDerivedData = DeleteOrphanedDerivedDataUseCase(ports.derivedData)
    val resolveDerivedDataQuota = ResolveDerivedDataQuotaUseCase(ports.derivedData)
    val trimDerivedData = TrimDerivedDataUseCase(ports.derivedData, listDerivedData, ports.swiftBuilds, options.clock)
    val deleteUnusedSwiftBuilds = DeleteUnusedSwiftBuildsUseCase(ports.swiftBuilds, options.clock)

    val listComposeProjects = ListComposeProjectsUseCase(ports.composeProjects, ports.composeRegistry)
    val listComposeLeftovers = ListComposeLeftoversUseCase(ports.composeProjects, ports.composeRegistry)
    val removeComposeLeftovers = RemoveComposeLeftoversUseCase(ports.composeProjects, ports.composeRegistry)
    val takeDownComposeProjects = TakeDownComposeProjectsUseCase(ports.composeProjects)
    val runComposeProject = RunComposeProjectUseCase(ports.composeProjects, resolveEnvironment, ports.composeRegistry)

    fun createGroup(approval: RepositoryApproval): CreateGroupUseCase =
        CreateGroupUseCase(executor, fileManager, provisioningSource, prepareEnvironment, ports.trust, approval, ports.provisioningRecords)

    fun project(config: ProjectConfig): ProjectEngine = ProjectEngine(config, this)

    fun simulatorSettingsFor(repositoryPath: String): SimulatorSettings {
        val projects = runSuspendCatching { ports.projectRepository.list() }.getOrDefault(emptyList())
        val project = projects.firstOrNull { sameDirectory(it.config.baseRepositoryPath, repositoryPath) }
        return if (project == null) SimulatorSettings() else project.config.simulator
    }
}
