package app.luxion.shogunai.ui.machine

import app.luxion.shogunai.domain.FakeGradleDaemonSource.Companion.gradleDaemon
import app.luxion.shogunai.domain.model.AttributedDerivedData
import app.luxion.shogunai.domain.model.ComposeOwner
import app.luxion.shogunai.domain.model.ComposeProject
import app.luxion.shogunai.domain.model.ComposeResource
import app.luxion.shogunai.domain.model.ComposeResourceKind
import app.luxion.shogunai.domain.model.DaemonState
import app.luxion.shogunai.domain.model.DerivedDataDeletionFailure
import app.luxion.shogunai.domain.model.DerivedDataFolder
import app.luxion.shogunai.domain.model.DerivedDataListing
import app.luxion.shogunai.domain.model.DerivedDataOwner
import app.luxion.shogunai.domain.model.DerivedDataTrim
import app.luxion.shogunai.domain.model.DesktopTurnRelease
import app.luxion.shogunai.domain.model.DesktopTurnState
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.PoolRelease
import app.luxion.shogunai.domain.model.PoolReleaseReason
import app.luxion.shogunai.domain.model.PoolUsage
import app.luxion.shogunai.domain.model.ResourceKind
import app.luxion.shogunai.domain.model.ResourceSettings
import app.luxion.shogunai.domain.model.SimulatorDevice
import app.luxion.shogunai.domain.model.SimulatorState
import app.luxion.shogunai.domain.model.WorktreeComposeProject
import app.luxion.shogunai.domain.model.WorktreeEmulator
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.DeviceStart
import app.luxion.shogunai.domain.usecase.GradleTrim
import app.luxion.shogunai.domain.usecase.ResourceAcquisition
import app.luxion.shogunai.ui.WindowActivity
import app.luxion.shogunai.ui.machine.MachineFake.Companion.machineProject
import app.luxion.shogunai.ui.machine.MachineFake.Companion.worktree
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MachineResourcesLoadsTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val fake = MachineFake()
    private val idle = DaemonState.Idle(Instant.parse("2026-01-01T00:00:00Z"))

    private fun machineTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            scope.coroutineContext[Job]?.cancelChildren()
        }
    }

    private fun machine(
        vararg projects: MachineProject,
        desktopTurn: DesktopTurnWatch = DesktopTurnWatch.NONE,
        physicalDevices: PhysicalDevicesWatch = PhysicalDevicesWatch.NONE,
    ) = machineOf({ projects.toList() }, desktopTurn, physicalDevices)

    private fun machineOf(
        projects: () -> List<MachineProject>,
        desktopTurn: DesktopTurnWatch = DesktopTurnWatch.NONE,
        physicalDevices: PhysicalDevicesWatch = PhysicalDevicesWatch.NONE,
    ) = MachineResources(
        scope = scope,
        useCases = fake.useCases(),
        projects = projects,
        pathExists = { false },
        desktopTurn = desktopTurn,
        physicalDevices = physicalDevices,
        ioDispatcher = dispatcher,
        clock = { Instant.parse("2026-01-01T10:00:00Z") },
    )

    private fun folder(name: String) = DerivedDataFolder("/home/dev/DerivedData/$name", "/home/dev/projects/$name/App.xcworkspace", null, null)

    @Test
    fun `the desktop turn and the physical devices are visible and loaded while their view is shown`() = machineTest {
        var turnReads = 0
        var deviceReads = 0
        val turn = DesktopTurnWatch(
            read = { turnReads++; Result.success(DesktopTurnState(holder = null, waiting = emptyList())) },
            forceRelease = { Result.success(DesktopTurnRelease.NobodyHolds) },
        )
        val devices = PhysicalDevicesWatch(
            read = { deviceReads++; Result.failure(IllegalStateException("no devices")) },
            actions = PhysicalDeviceActions.NONE,
            shouldRead = { true },
        )
        val machine = machine(desktopTurn = turn, physicalDevices = devices)

        machine.reload()
        runCurrent()
        assertEquals(0, turnReads)
        assertTrue(machine.visibleResources.isEmpty())

        machine.show(MachineResource.DESKTOP_TURN)
        runCurrent()
        assertEquals(listOf(MachineResource.DESKTOP_TURN), machine.visibleResources)
        assertEquals(1, turnReads)

        machine.show(MachineResource.PHYSICAL_DEVICES)
        runCurrent()
        assertEquals(listOf(MachineResource.PHYSICAL_DEVICES), machine.visibleResources)
        assertEquals(1, deviceReads)
    }

    @Test
    fun `nothing about derived data or emulators is known before it is read`() = machineTest {
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA, compilationCache = true))

        assertTrue(machine.derivedDataOrphans.isEmpty())
        assertNull(machine.derivedDataUsageBytes)
        assertEquals(false, machine.derivedDataQuotaExceeded)
        assertTrue(machine.derivedDataInUse.isEmpty())
        assertEquals(false, machine.isCompilationCacheCalculating)
        assertTrue(machine.unownedEmulators.isEmpty())
        assertNull(machine.poolOf(MachineResource.MAVEN_DAEMONS))
        assertNull(machine.project("missing"))
        assertEquals("missing", machine.projectName("missing"))
        assertEquals("app", machine.projectName("app"))
    }

    @Test
    fun `a derived data listing that fails is reported and no quota is applied`() = machineTest {
        fake.derivedData = Result.failure(IllegalStateException("no derived data"))
        fake.settings = ResourceSettings(derivedDataQuotaGigabytes = 1)
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA))

        machine.applyResourceSettings()
        advanceUntilIdle()

        assertEquals("no derived data", machine.summaryFailures[MachineResource.XCODE_DERIVED_DATA]?.message)
        assertEquals(MachineLoad.Unavailable, machine.derivedData)
        assertNull(machine.summaries[MachineResource.XCODE_DERIVED_DATA])
        assertEquals(0, fake.quotaResolutions)
    }

    @Test
    fun `the compilation cache is calculating until measured and unmeasured folders count as empty`() = machineTest {
        val gate = CompletableDeferred<Unit>()
        fake.measureGate = gate
        fake.packageCaches = Result.failure(IllegalStateException("no caches"))
        fake.derivedData = Result.success(
            DerivedDataListing(
                listOf(
                    AttributedDerivedData(folder("app"), DerivedDataOwner.Worktree("/home/dev/projects/app")),
                    AttributedDerivedData(folder("gone"), DerivedDataOwner.Orphaned),
                ),
                null,
            ),
        )
        fake.sizes = mapOf(folder("gone").path to 500L)
        val machine = machine(
            machineProject("other", listOf(worktree("other")), MachineResource.GRADLE_DAEMONS),
            machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA, compilationCache = true),
        )

        machine.show(MachineResource.XCODE_DERIVED_DATA)
        runCurrent()
        assertTrue(machine.isCompilationCacheCalculating)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(false, machine.isCompilationCacheCalculating)
        assertEquals(7_000L, machine.compilationCacheBytes)
        assertNull(machine.packageCacheSizes)
        assertEquals(500L, machine.derivedDataUsageBytes)
        assertEquals(listOf(500L), machine.derivedDataOrphans.map { it.sizeBytes })
    }

    @Test
    fun `a trim names the folders in use and reports only when it released or failed something`() = machineTest {
        val inUse = AttributedDerivedData(folder("app"), DerivedDataOwner.Worktree("/home/dev/projects/app-TASK-1"))
        var failures = emptyList<DerivedDataDeletionFailure>()
        fake.settings = ResourceSettings(derivedDataQuotaGigabytes = 1)
        fake.derivedData = Result.success(DerivedDataListing(listOf(inUse), null))
        fake.derivedDataTrim = { Result.success(DerivedDataTrim(it, 0L, 0L, inUse = listOf(inUse), failures = failures)) }
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA))

        machine.show(MachineResource.XCODE_DERIVED_DATA)
        advanceUntilIdle()
        assertEquals(listOf("app-TASK-1"), machine.derivedDataInUse)
        assertNull(machine.derivedDataTrimReport)

        failures = listOf(DerivedDataDeletionFailure(folder("app").path, "busy"))
        machine.applyResourceSettings()
        assertEquals(failures, machine.derivedDataTrimReport?.failures)
    }

    @Test
    fun `a failed trim offers to list derived data again`() = machineTest {
        fake.settings = ResourceSettings(derivedDataQuotaGigabytes = 1)
        fake.derivedData = Result.success(DerivedDataListing(listOf(AttributedDerivedData(folder("app"), DerivedDataOwner.OtherProject)), null))
        fake.derivedDataTrim = { Result.failure(IllegalStateException("trim failed")) }
        fake.compilationCache = Result.failure(IllegalStateException("no cache"))
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA, compilationCache = true))
        machine.show(MachineResource.XCODE_DERIVED_DATA)
        advanceUntilIdle()
        assertEquals("trim failed", machine.error?.message)
        assertNull(machine.compilationCacheBytes)

        machine.retryError()
        advanceUntilIdle()

        assertEquals(2, fake.derivedDataListings)
    }

    @Test
    fun `a quota is not applied again while it is being applied`() = machineTest {
        val gate = CompletableDeferred<Unit>()
        fake.quotaGate = gate
        fake.settings = ResourceSettings(derivedDataQuotaGigabytes = 1)
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.XCODE_DERIVED_DATA))
        machine.show(MachineResource.XCODE_DERIVED_DATA)
        advanceUntilIdle()
        assertEquals(1, fake.quotaResolutions)

        machine.applyResourceSettings()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, fake.quotaResolutions)
    }

    @Test
    fun `emulator and simulator summaries count what runs, with their pool when it is read`() = machineTest {
        fake.running = Result.success(mapOf("emulator-5554" to EmulatorState.RUNNING, "emulator-5556" to EmulatorState.STOPPED))
        fake.pools = mapOf(ResourceKind.EMULATOR to PoolUsage(ResourceKind.EMULATOR, 2, 2, emptyList()))
        fake.simulatorStates = {
            Result.success(mapOf("/a" to WorktreeSimulator("u1", "a", SimulatorState.BOOTED), "/b" to WorktreeSimulator("u2", "b", SimulatorState.SHUTDOWN)))
        }
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.ANDROID_EMULATORS, MachineResource.IOS_SIMULATORS))

        machine.refreshSummaries()

        assertEquals(MachineSummary(1, poolInUse = 0, poolLimit = 2), machine.summaries[MachineResource.ANDROID_EMULATORS])
        assertEquals(MachineSummary(1), machine.summaries[MachineResource.IOS_SIMULATORS])

        fake.pools = mapOf(ResourceKind.IOS_SIMULATOR to PoolUsage(ResourceKind.IOS_SIMULATOR, 3, 3, emptyList()))
        machine.refreshSummaries()
        assertEquals(MachineSummary(1, poolInUse = 0, poolLimit = 3), machine.summaries[MachineResource.IOS_SIMULATORS])

        fake.running = Result.failure(IllegalStateException("adb missing"))
        fake.simulatorStates = { Result.failure(IllegalStateException("simctl missing")) }
        machine.refreshSummaries()

        assertEquals("adb missing", machine.summaryFailures[MachineResource.ANDROID_EMULATORS]?.message)
        assertEquals("simctl missing", machine.summaryFailures[MachineResource.IOS_SIMULATORS]?.message)
    }

    @Test
    fun `emulators are listed per worktree, keep the last running ones and read as unavailable when a project can't be read`() = machineTest {
        val api = worktree("api")
        val web = worktree("web")
        fake.emulatorStates = { config ->
            Result.success(if (config.baseRepositoryPath.endsWith("api")) mapOf(api.path to WorktreeEmulator("emulator-5554", EmulatorState.RUNNING)) else emptyMap())
        }
        fake.running = Result.success(mapOf("emulator-5554" to EmulatorState.RUNNING))
        val machine = machine(
            machineProject("api", listOf(api), MachineResource.ANDROID_EMULATORS),
            machineProject("web", listOf(web), MachineResource.ANDROID_EMULATORS),
            machineProject("unread", null, MachineResource.ANDROID_EMULATORS),
        )
        machine.show(MachineResource.ANDROID_EMULATORS)
        runCurrent()
        val entries = assertIs<MachineLoad.Loaded<List<MachineEmulator>>>(machine.worktreeEmulators).value
        assertEquals(listOf("emulator-5554", null), entries.map { it.emulator?.serial })

        fake.running = Result.failure(IllegalStateException("adb missing"))
        machine.reload()
        runCurrent()
        assertTrue(machine.unownedEmulators.isEmpty())
        assertEquals(1, assertIs<MachineLoad.Loaded<List<MachineEmulator>>>(machine.worktreeEmulators).value.count { it.emulator != null })

        fake.emulatorStates = { Result.failure(IllegalStateException("adb missing")) }
        machine.reload()
        runCurrent()
        assertEquals(MachineLoad.Unavailable, machine.worktreeEmulators)
    }

    @Test
    fun `emulators shown with no declaring project list nothing`() = machineTest {
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.GRADLE_DAEMONS))

        machine.show(MachineResource.ANDROID_EMULATORS)
        runCurrent()

        assertEquals(MachineLoad.Loaded(emptyList<MachineEmulator>()), machine.worktreeEmulators)
        assertTrue(machine.unownedEmulators.isEmpty())
    }

    @Test
    fun `simulators are listed per worktree and keep their orphans when those can't be read`() = machineTest {
        val api = worktree("api")
        val orphan = SimulatorDevice("u9", "old", SimulatorState.SHUTDOWN)
        fake.simulatorStates = { config ->
            Result.success(if (config.baseRepositoryPath.endsWith("api")) mapOf(api.path to WorktreeSimulator("u1", "api", SimulatorState.BOOTED)) else emptyMap())
        }
        fake.orphans = Result.success(listOf(orphan))
        val machine = machine(
            machineProject("api", listOf(api), MachineResource.IOS_SIMULATORS),
            machineProject("web", listOf(worktree("web")), MachineResource.IOS_SIMULATORS),
        )
        machine.show(MachineResource.IOS_SIMULATORS)
        runCurrent()
        val entries = assertIs<MachineLoad.Loaded<List<MachineSimulator>>>(machine.worktreeSimulators).value
        assertEquals(listOf("u1", null), entries.map { it.simulator?.udid })

        fake.orphans = Result.failure(IllegalStateException("simctl missing"))
        fake.simulatorStates = { Result.failure(IllegalStateException("simctl missing")) }
        machine.reload()
        runCurrent()

        assertEquals(MachineLoad.Unavailable, machine.worktreeSimulators)
        assertEquals(listOf(orphan), machine.simulatorOrphans)
    }

    @Test
    fun `simulators shown with no declaring project read no orphans`() = machineTest {
        fake.orphans = Result.success(listOf(SimulatorDevice("u9", "old", SimulatorState.SHUTDOWN)))
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.GRADLE_DAEMONS))

        machine.show(MachineResource.IOS_SIMULATORS)
        runCurrent()

        assertEquals(MachineLoad.Loaded(emptyList<MachineSimulator>()), machine.worktreeSimulators)
        assertTrue(machine.simulatorOrphans.isEmpty())
    }

    @Test
    fun `compose summaries count the projects, pass no blank root and report why docker can't be read`() = machineTest {
        fake.composeProjects = Result.success(listOf(WorktreeComposeProject(ComposeProject("api", "running", emptyList()), ComposeOwner.RemovedWorktree)))
        val machine = machine(
            machineProject("api", listOf(worktree("api")), MachineResource.COMPOSE_PROJECTS, worktreesRoot = ""),
            machineProject("unread", null, MachineResource.COMPOSE_PROJECTS),
        )

        machine.refreshSummaries()
        assertEquals(MachineSummary(1), machine.summaries[MachineResource.COMPOSE_PROJECTS])
        assertEquals(listOf<String?>(null), fake.composeRoots)

        fake.composeProjects = Result.failure(IllegalStateException("compose failed"))
        machine.refreshSummaries()
        assertEquals("compose failed", machine.composeUnavailableReason)
        assertEquals("compose failed", machine.summaryFailures[MachineResource.COMPOSE_PROJECTS]?.message)

        fake.composeProjects = Result.failure(WorktreeError.DockerUnavailable("not running"))
        machine.show(MachineResource.COMPOSE_PROJECTS)
        runCurrent()
        assertEquals("not running", machine.composeUnavailableReason)
        assertEquals(MachineLoad.Unavailable, machine.composeProjectList)

        fake.composeProjects = Result.failure(WorktreeError.DockerUnavailable(null))
        machine.reload()
        runCurrent()
        assertEquals("Docker isn't available", machine.composeUnavailableReason)
    }

    @Test
    fun `leftovers that can't be read are none, and leftovers of a project gone are not removed`() = machineTest {
        val leftover = ComposeResource(ComposeResourceKind.NETWORK, "n1", "api_default", "api")
        fake.leftovers = Result.failure(IllegalStateException("docker failed"))
        var projects = listOf(machineProject("api", listOf(worktree("api")), MachineResource.COMPOSE_PROJECTS))
        val machine = machineOf({ projects })
        machine.show(MachineResource.COMPOSE_PROJECTS)
        runCurrent()
        assertTrue(machine.composeLeftovers.isEmpty())

        fake.leftovers = Result.success(listOf(leftover))
        machine.reload()
        runCurrent()
        assertEquals(listOf(MachineComposeLeftover("api", leftover)), machine.composeLeftovers)

        machine.show(null)
        projects = emptyList()
        machine.removeComposeLeftovers(removeVolumes = false)
        machine.removeComposeLeftovers(removeVolumes = false)
        advanceUntilIdle()
        assertTrue(fake.removedLeftovers.isEmpty())
        assertEquals(0, machine.composeLeftoversReport?.removed?.size)
        machine.dismissComposeLeftoversReport()
        assertNull(machine.composeLeftoversReport)
    }

    @Test
    fun `removed compose projects are taken down once at a time`() = machineTest {
        val gate = CompletableDeferred<Unit>()
        fake.deviceGate = gate
        fake.composeProjects = Result.success(listOf(WorktreeComposeProject(ComposeProject("api", "running", emptyList()), ComposeOwner.RemovedWorktree)))
        val machine = machine(machineProject("api", listOf(worktree("api")), MachineResource.COMPOSE_PROJECTS))
        machine.show(MachineResource.COMPOSE_PROJECTS)
        runCurrent()
        machine.show(null)

        machine.takeDownRemovedComposeProjects()
        runCurrent()
        machine.takeDownRemovedComposeProjects()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(fake.downReport, machine.composeDownReport)
        machine.dismissComposeDownReport()
        assertNull(machine.composeDownReport)
    }

    @Test
    fun `daemons that can't be listed read as unavailable and a failed trim records nothing`() = machineTest {
        fake.trim = Result.failure(IllegalStateException("trim failed"))
        fake.daemons = Result.failure(IllegalStateException("jps missing"))
        fake.mavenDaemons = Result.failure(IllegalStateException("mvnd missing"))
        val machine = machine(
            machineProject("app", listOf(worktree("app")), MachineResource.GRADLE_DAEMONS, MachineResource.MAVEN_DAEMONS),
            machineProject("unread", null, MachineResource.GRADLE_DAEMONS),
        )

        machine.refreshSummaries()
        machine.show(MachineResource.GRADLE_DAEMONS)
        runCurrent()
        assertEquals(MachineLoad.Unavailable, machine.gradleDaemons)
        assertTrue(machine.notices.isEmpty())

        machine.show(MachineResource.MAVEN_DAEMONS)
        runCurrent()
        assertEquals(MachineLoad.Unavailable, machine.mavenDaemons)
    }

    @Test
    fun `daemons are not trimmed while hidden when no project declares gradle`() = machineTest {
        val machine = machine(machineProject("app", listOf(worktree("app")), MachineResource.MAVEN_DAEMONS))
        machine.setWindowActivity(WindowActivity.HIDDEN)

        scope.launch { machine.runSummaryTicks() }
        runCurrent()

        assertEquals(0, fake.trims)
    }

    @Test
    fun `trim notices add up while other notices are kept`() = machineTest {
        fake.trim = Result.success(GradleTrim(limit = 2, stopped = listOf(gradleDaemon(10, idle))))
        fake.startedEmulator = Result.success(
            DeviceStart(
                WorktreeEmulator("emulator-5554", EmulatorState.RUNNING),
                ResourceAcquisition(
                    true,
                    listOf(PoolRelease(ResourceKind.EMULATOR, "/home/dev/projects/web", PoolReleaseReason.MAKE_ROOM, "web")),
                ),
            ),
        )
        val api = worktree("api")
        val machine = machine(machineProject("api", listOf(api), MachineResource.GRADLE_DAEMONS, MachineResource.ANDROID_EMULATORS))

        machine.startEmulator("api", api.path)
        advanceUntilIdle()
        machine.refreshSummaries()
        machine.refreshSummaries()

        val trimmed = machine.noticesOf(MachineResource.GRADLE_DAEMONS).single().content
        assertEquals(2, assertIs<PoolNoticeContent.Trimmed>(trimmed).trims)
        assertEquals(1, machine.noticesOf(MachineResource.ANDROID_EMULATORS).size)

        machine.dismissNotices(MachineResource.ANDROID_EMULATORS)
        assertEquals(listOf(MachineResource.GRADLE_DAEMONS), machine.notices.map { it.resource })
    }
}
