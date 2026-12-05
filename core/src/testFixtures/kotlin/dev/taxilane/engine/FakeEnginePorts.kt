package dev.taxilane.engine

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeAndroidCli
import dev.taxilane.domain.FakeAndroidCliPreferences
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.io.AndroidCli
import dev.taxilane.domain.io.AndroidCliPreferenceRepository
import dev.taxilane.domain.FakeAppWindowService
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeComposeProjectRegistry
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeBuildTurnStore
import dev.taxilane.domain.FakeDesktopTurnStore
import dev.taxilane.domain.FakeForegroundCommandRunner
import dev.taxilane.domain.FakeDeviceWaitQueue
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHeadlessAppLauncher
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeMavenDaemonSource
import dev.taxilane.domain.FakeMultirepoSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePhysicalDeviceInventoryStore
import dev.taxilane.domain.FakeCustomPoolLeaseStore
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.DyldCacheSource
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.io.AppWindowService
import dev.taxilane.domain.io.AppleSimulators
import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectSource
import dev.taxilane.domain.io.DerivedDataSizeStore
import dev.taxilane.domain.io.SwiftBuildSource
import dev.taxilane.domain.io.DerivedDataSource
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

fun fakeEnginePorts(
    executor: ShellCommandExecutor = FakeShellCommandExecutor(),
    fileManager: FileManager = FakeFileManager(),
    userHome: String = "/home/dev",
    projectRepository: ProjectRepository = FakeProjectRepository(),
    provisioningSource: RepositoryProvisioningSource = FakeRepositoryProvisioningSource(),
    provisioningRecords: ProvisioningRecordStore = ProvisioningRecordStore.NONE,
    trust: RepositoryTrust = RepositoryTrust.NONE,
    environmentStateStore: EnvironmentStateStore = FakeEnvironmentStateStore(),
    portProbe: PortProbe = FakePortProbe(),
    androidSdk: AndroidSdk = FakeAndroidSdk(),
    appleSimulators: AppleSimulators = FakeAppleSimulators(),
    kmpTestWiring: KmpTestWiring = FakeKmpTestWiring(),
    resourceLimits: ResourceLimitsRepository = FakeResourceLimitsRepository(),
    machineCapacity: MachineCapacity = FakeMachineCapacity(),
    gradleDaemons: GradleDaemonSource = FakeGradleDaemonSource(),
    gradleUserHome: String = "$userHome/.gradle",
    mavenDaemons: MavenDaemonSource = FakeMavenDaemonSource(),
    composeProjects: ComposeProjectSource = FakeComposeProjectSource(),
    composeRegistry: ComposeProjectRegistry = FakeComposeProjectRegistry(),
    derivedData: DerivedDataSource = FakeDerivedDataSource(),
    derivedDataSizes: DerivedDataSizeStore = DerivedDataSizeStore.NONE,
    swiftBuilds: SwiftBuildSource = SwiftBuildSource.NONE,
    packageCaches: PackageCacheSource = PackageCacheSource.NONE,
    herdr: HerdrClient = FakeHerdrClient(),
    herdrConfig: HerdrConfigSource = FakeHerdrConfigSource(),
    orca: OrcaClient = FakeOrcaClient(),
    orcaWorkspaces: OrcaWorkspaceStore = OrcaWorkspaceStore.NONE,
    gitHub: GitHubClient = FakeGitHubClient(),
    agentSessions: AgentSessionStore = FakeAgentSessionStore(),
    claudeSessions: ClaudeSessionRegistry = FakeClaudeSessionRegistry(),
    multirepos: MultirepoSource = FakeMultirepoSource(),
    deviceWaitQueue: DeviceWaitQueue = FakeDeviceWaitQueue(),
    processLiveness: ProcessLiveness = FakeProcessLiveness(),
    headlessLauncher: HeadlessAppLauncher = FakeHeadlessAppLauncher(FakeFileManager(), "$userHome/headless.pid"),
    appWindows: AppWindowService = FakeAppWindowService(),
    desktopTurns: DesktopTurnStore = FakeDesktopTurnStore(),
    buildTurns: BuildTurnStore = FakeBuildTurnStore(),
    foregroundCommands: ForegroundCommandRunner = FakeForegroundCommandRunner(),
    physicalDevices: List<PhysicalDevices> = emptyList(),
    deviceInventory: PhysicalDeviceInventoryStore = FakePhysicalDeviceInventoryStore(),
    deviceLeases: PhysicalDeviceLeaseStore = FakePhysicalDeviceLeaseStore(),
    poolLeases: CustomPoolLeaseStore = FakeCustomPoolLeaseStore(),
    androidCli: AndroidCli = FakeAndroidCli(),
    androidCliPreferences: AndroidCliPreferenceRepository = FakeAndroidCliPreferences(),
    dyldCaches: DyldCacheSource = DyldCacheSource.NONE,
): EnginePorts = EnginePorts(
    executor = executor,
    fileManager = fileManager,
    userHome = userHome,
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
