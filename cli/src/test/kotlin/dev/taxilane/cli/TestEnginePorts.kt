package dev.taxilane.cli

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.FakeAndroidCli
import dev.taxilane.domain.io.AndroidCli
import dev.taxilane.domain.io.AndroidCliPreferenceRepository
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.infrastructure.JsonAndroidCliPreferenceRepository
import dev.taxilane.infrastructure.JsonSettingsFile
import dev.taxilane.domain.io.AppWindowService
import dev.taxilane.domain.io.AppleSimulators
import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectSource
import dev.taxilane.domain.io.DerivedDataSizeStore
import dev.taxilane.domain.io.SwiftBuildSource
import dev.taxilane.domain.io.DerivedDataSource
import dev.taxilane.domain.FakeForegroundCommandRunner
import dev.taxilane.domain.io.BuildTurnStore
import dev.taxilane.domain.io.DesktopTurnStore
import dev.taxilane.domain.io.ForegroundCommandRunner
import dev.taxilane.domain.io.DeviceWaitQueue
import dev.taxilane.domain.io.EnvironmentStateStore
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.GitHubClient
import dev.taxilane.domain.io.GradleDaemonSource
import dev.taxilane.domain.io.HeadlessAppLauncher
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.io.HerdrConfigSource
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.KmpTestWiring
import dev.taxilane.domain.io.MachineCapacity
import dev.taxilane.domain.io.MavenDaemonSource
import dev.taxilane.domain.io.MultirepoSource
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.io.OrcaWorkspaceStore
import dev.taxilane.domain.io.PackageCacheSource
import dev.taxilane.domain.io.PhysicalDeviceInventoryStore
import dev.taxilane.domain.io.CustomPoolLeaseStore
import dev.taxilane.domain.io.PhysicalDeviceLeaseStore
import dev.taxilane.domain.io.PhysicalDevices
import dev.taxilane.domain.io.PortProbe
import dev.taxilane.domain.io.ProcessLiveness
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.io.RepositoryTrust
import dev.taxilane.domain.io.ResourceLimitsRepository
import dev.taxilane.domain.model.claudeSessionsDirectory
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.io.DyldCacheSource
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.infrastructure.AdbPhysicalDevices
import dev.taxilane.infrastructure.DevicectlPhysicalDevices
import dev.taxilane.infrastructure.CliGitHubClient
import dev.taxilane.infrastructure.CliHerdrClient
import dev.taxilane.infrastructure.CliOrcaClient
import dev.taxilane.infrastructure.DockerComposeProjectSource
import dev.taxilane.infrastructure.ExecutableLocator
import dev.taxilane.infrastructure.FileAgentSessionStore
import dev.taxilane.infrastructure.FileClaudeSessionRegistry
import dev.taxilane.infrastructure.GradleHeadlessAppLauncher
import dev.taxilane.infrastructure.JsonComposeProjectRegistry
import dev.taxilane.infrastructure.JsonMultirepoSource
import dev.taxilane.infrastructure.JsonOrcaWorkspaceStore
import dev.taxilane.infrastructure.MacAppWindowService
import dev.taxilane.infrastructure.NioBuildTurnStore
import dev.taxilane.infrastructure.NioDesktopTurnStore
import dev.taxilane.infrastructure.NioDeviceWaitQueue
import dev.taxilane.infrastructure.NioPhysicalDeviceInventoryStore
import dev.taxilane.infrastructure.NioCustomPoolLeaseStore
import dev.taxilane.infrastructure.NioPhysicalDeviceLeaseStore
import dev.taxilane.infrastructure.ProcessHandleLiveness
import dev.taxilane.infrastructure.ProcessMavenDaemonSource
import dev.taxilane.infrastructure.TaxilaneFiles

fun cliEnginePorts(
    executor: ShellCommandExecutor,
    fileManager: FileManager,
    projectRepository: ProjectRepository,
    provisioningSource: RepositoryProvisioningSource,
    gradleDaemons: GradleDaemonSource,
    gradleUserHome: String,
    environmentStateStore: EnvironmentStateStore,
    portProbe: PortProbe,
    androidSdk: AndroidSdk,
    appleSimulators: AppleSimulators,
    kmpTestWiring: KmpTestWiring,
    resourceLimits: ResourceLimitsRepository,
    machineCapacity: MachineCapacity,
    derivedData: DerivedDataSource,
    herdrConfig: HerdrConfigSource,
    environment: HostEnvironment,
    files: TaxilaneFiles = TaxilaneFiles(environment.home),
    findExecutable: (String) -> String? = ExecutableLocator(environment)::find,
    herdr: HerdrClient = CliHerdrClient(executor, findExecutable),
    orca: OrcaClient = CliOrcaClient(executor, findExecutable),
    gitHub: GitHubClient = CliGitHubClient(executor, findExecutable),
    orcaWorkspaces: OrcaWorkspaceStore = JsonOrcaWorkspaceStore(files.orcaWorkspaces),
    trust: RepositoryTrust = RepositoryTrust.NONE,
    agentSessions: AgentSessionStore = FileAgentSessionStore(files.agentSessions),
    mavenDaemons: MavenDaemonSource = ProcessMavenDaemonSource(executor),
    composeProjects: ComposeProjectSource = DockerComposeProjectSource(executor),
    composeRegistry: ComposeProjectRegistry = JsonComposeProjectRegistry(files.composeProjects),
    multirepos: MultirepoSource = JsonMultirepoSource(files.multirepos),
    provisioningRecords: ProvisioningRecordStore = ProvisioningRecordStore.NONE,
    derivedDataSizes: DerivedDataSizeStore = DerivedDataSizeStore.NONE,
    swiftBuilds: SwiftBuildSource = SwiftBuildSource.NONE,
    packageCaches: PackageCacheSource = PackageCacheSource.NONE,
    deviceWaitQueue: DeviceWaitQueue = NioDeviceWaitQueue(files.folder),
    processLiveness: ProcessLiveness = ProcessHandleLiveness(),
    headlessLauncher: HeadlessAppLauncher = GradleHeadlessAppLauncher(executor, files.headless.toString()),
    appWindows: AppWindowService = MacAppWindowService(executor, files.headless.toString()),
    desktopTurns: DesktopTurnStore = NioDesktopTurnStore(files.folder),
    buildTurns: BuildTurnStore = NioBuildTurnStore(files.folder),
    foregroundCommands: ForegroundCommandRunner = FakeForegroundCommandRunner(),
    workingDirectory: String = environment.home,
    physicalDevices: List<PhysicalDevices> = listOf(
        AdbPhysicalDevices(androidSdk) { workingDirectory },
        DevicectlPhysicalDevices(executor, if (environment.os == HostOs.MACOS) "Mac OS X" else environment.os.name),
    ),
    deviceInventory: PhysicalDeviceInventoryStore = NioPhysicalDeviceInventoryStore(files.folder),
    deviceLeases: PhysicalDeviceLeaseStore = NioPhysicalDeviceLeaseStore(files.folder),
    poolLeases: CustomPoolLeaseStore = NioCustomPoolLeaseStore(files.folder),
    androidCli: AndroidCli = FakeAndroidCli(),
    androidCliPreferences: AndroidCliPreferenceRepository = JsonAndroidCliPreferenceRepository(JsonSettingsFile(files.settings)),
    dyldCaches: DyldCacheSource = DyldCacheSource.NONE,
    claudeSessions: ClaudeSessionRegistry = FileClaudeSessionRegistry(
        claudeSessionsDirectory(environment.variable("CLAUDE_CONFIG_DIR"), environment.home),
    ),
) = EnginePorts(
    executor = executor,
    fileManager = fileManager,
    userHome = environment.home,
    projectRepository = projectRepository,
    provisioningSource = provisioningSource,
    provisioningRecords = provisioningRecords,
    trust = trust,
    environmentStateStore = environmentStateStore,
    portProbe = portProbe,
    androidSdk = androidSdk,
    appleSimulators = appleSimulators,
    kmpTestWiring = kmpTestWiring,
    resourceLimits = resourceLimits,
    machineCapacity = machineCapacity,
    gradleDaemons = gradleDaemons,
    gradleUserHome = gradleUserHome,
    mavenDaemons = mavenDaemons,
    composeProjects = composeProjects,
    composeRegistry = composeRegistry,
    derivedData = derivedData,
    derivedDataSizes = derivedDataSizes,
    swiftBuilds = swiftBuilds,
    packageCaches = packageCaches,
    herdr = herdr,
    herdrConfig = herdrConfig,
    orca = orca,
    orcaWorkspaces = orcaWorkspaces,
    gitHub = gitHub,
    agentSessions = agentSessions,
    claudeSessions = claudeSessions,
    multirepos = multirepos,
    deviceWaitQueue = deviceWaitQueue,
    processLiveness = processLiveness,
    headlessLauncher = headlessLauncher,
    appWindows = appWindows,
    desktopTurns = desktopTurns,
    buildTurns = buildTurns,
    foregroundCommands = foregroundCommands,
    physicalDevices = physicalDevices,
    deviceInventory = deviceInventory,
    deviceLeases = deviceLeases,
    poolLeases = poolLeases,
    androidCli = androidCli,
    androidCliPreferences = androidCliPreferences,
    dyldCaches = dyldCaches,
)
