package app.luxion.shogunai.ui.machine

import app.luxion.shogunai.domain.model.DerivedDataDeletion
import app.luxion.shogunai.domain.model.MavenDaemonStopReport
import app.luxion.shogunai.domain.model.PoolRelease
import app.luxion.shogunai.domain.model.PoolReleaseReason
import app.luxion.shogunai.domain.model.ResourceKind
import app.luxion.shogunai.domain.model.SimulatorDevice
import app.luxion.shogunai.domain.model.SimulatorState
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.DeviceStart
import app.luxion.shogunai.domain.usecase.ResourceAcquisition
import app.luxion.shogunai.ui.machine.MachineFake.Companion.machineProject
import app.luxion.shogunai.ui.machine.MachineFake.Companion.worktree
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MachineResourcesActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val fake = MachineFake()
    private val api = worktree("api")
    private val orphan = SimulatorDevice("u9", "old", SimulatorState.SHUTDOWN)

    private fun machineTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            scope.coroutineContext[Job]?.cancelChildren()
        }
    }

    private fun machine(vararg declares: MachineResource) = MachineResources(
        scope = scope,
        useCases = fake.useCases(),
        projects = { listOf(machineProject("api", listOf(api), *declares)) },
        pathExists = { false },
        ioDispatcher = dispatcher,
    )

    private fun gated(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { fake.deviceGate = it }

    @Test
    fun `each stop or deletion runs once at a time`() = machineTest {
        fake.orphans = Result.success(listOf(orphan))
        val machine = machine(MachineResource.GRADLE_DAEMONS, MachineResource.MAVEN_DAEMONS, MachineResource.IOS_SIMULATORS, MachineResource.XCODE_DERIVED_DATA)
        machine.show(MachineResource.IOS_SIMULATORS)
        runCurrent()
        machine.show(null)
        val gate = gated()

        machine.stopIdleGradleDaemons()
        machine.stopIdleMavenDaemons()
        machine.deleteOrphanedDerivedData()
        machine.deleteSimulatorOrphans()
        runCurrent()
        assertTrue(machine.isStoppingDaemons && machine.isStoppingMavenDaemons && machine.isDeletingDerivedData && machine.isDeletingSimulators)
        machine.stopIdleGradleDaemons()
        machine.stopIdleMavenDaemons()
        machine.deleteOrphanedDerivedData()
        machine.deleteSimulatorOrphans()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(MavenDaemonStopReport(), machine.mavenDaemonStopReport)
        assertEquals(DerivedDataDeletion(), machine.derivedDataDeletionReport)
        assertEquals(1, machine.simulatorsDeleted)
        machine.dismissMavenDaemonStopReport()
        machine.dismissDerivedDataDeletionReport()
        machine.dismissSimulatorsDeleted()
        assertNull(machine.mavenDaemonStopReport)
        assertNull(machine.derivedDataDeletionReport)
        assertNull(machine.simulatorsDeleted)
    }

    @Test
    fun `nothing is deleted when there are no simulator orphans`() = machineTest {
        val machine = machine(MachineResource.IOS_SIMULATORS)

        machine.deleteSimulatorOrphans()

        assertEquals(false, machine.isDeletingSimulators)
    }

    @Test
    fun `failed maven, derived data and simulator actions keep an error that retries them`() = machineTest {
        fake.orphans = Result.success(listOf(orphan))
        fake.stopMaven = Result.failure(IllegalStateException("maven failed"))
        fake.deletion = Result.failure(IllegalStateException("deletion failed"))
        fake.deleteSimulators = Result.failure(IllegalStateException("simctl failed"))
        val machine = machine(MachineResource.MAVEN_DAEMONS, MachineResource.IOS_SIMULATORS, MachineResource.XCODE_DERIVED_DATA)
        machine.show(MachineResource.IOS_SIMULATORS)
        runCurrent()
        machine.show(null)

        machine.stopMavenDaemon(10)
        advanceUntilIdle()
        assertEquals("maven failed", machine.error?.message)
        fake.stopMaven = Result.success(MavenDaemonStopReport())
        machine.stopIdleMavenDaemons()
        advanceUntilIdle()
        assertNull(machine.error)
        fake.stopMaven = Result.failure(IllegalStateException("maven failed"))
        machine.stopMavenDaemon(10)
        advanceUntilIdle()
        fake.stopMaven = Result.success(MavenDaemonStopReport())
        machine.retryError()
        advanceUntilIdle()
        assertNull(machine.error)

        machine.deleteOrphanedDerivedData()
        advanceUntilIdle()
        assertEquals("deletion failed", machine.error?.message)
        fake.deletion = Result.success(DerivedDataDeletion())
        machine.retryError()
        advanceUntilIdle()
        assertNull(machine.error)

        machine.deleteSimulatorOrphans()
        advanceUntilIdle()
        assertEquals("simctl failed", machine.error?.message)
        fake.deleteSimulators = null
        machine.retryError()
        advanceUntilIdle()
        assertNull(machine.error)
    }

    @Test
    fun `an error is kept when another action succeeds and there is nothing to retry without one`() = machineTest {
        fake.deletion = Result.failure(IllegalStateException("deletion failed"))
        val machine = machine(MachineResource.GRADLE_DAEMONS, MachineResource.XCODE_DERIVED_DATA)
        machine.retryError()
        assertNull(machine.error)

        machine.deleteOrphanedDerivedData()
        advanceUntilIdle()
        machine.stopIdleGradleDaemons()
        advanceUntilIdle()

        assertEquals("deletion failed", machine.error?.message)
    }

    @Test
    fun `worktree devices are stopped and started once at a time, and only for known projects`() = machineTest {
        val release = PoolRelease(ResourceKind.IOS_SIMULATOR, "/home/dev/projects/web", PoolReleaseReason.MAKE_ROOM, "web")
        fake.startedSimulator = Result.success(DeviceStart(WorktreeSimulator("u1", "api", SimulatorState.BOOTED), ResourceAcquisition(true, listOf(release))))
        val machine = machine(MachineResource.ANDROID_EMULATORS, MachineResource.IOS_SIMULATORS)
        val gate = gated()

        machine.stopEmulator("api", api.path)
        machine.stopEmulator("api", api.path)
        machine.stopEmulator("missing", api.path)
        runCurrent()
        assertEquals(setOf(MachineResources.deviceKey("api", api.path)), machine.startingDevices)
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(machine.startingDevices.isEmpty())

        machine.startSimulator("api", api.path)
        advanceUntilIdle()
        assertEquals(1, machine.noticesOf(MachineResource.IOS_SIMULATORS).size)
    }

    @Test
    fun `an unowned emulator is stopped once at a time and its failure retries it`() = machineTest {
        fake.stopSerials = Result.failure(IllegalStateException("adb failed"))
        val machine = machine(MachineResource.ANDROID_EMULATORS)
        val gate = gated()

        machine.stopUnownedEmulator("emulator-5560")
        machine.stopUnownedEmulator("emulator-5560")
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(listOf("emulator-5560")), fake.stoppedSerials)
        assertEquals("adb failed", machine.error?.message)

        fake.stopSerials = Result.success(emptyList())
        machine.retryError()
        advanceUntilIdle()
        assertNull(machine.error)
        assertEquals(2, fake.stoppedSerials.size)
    }

    @Test
    fun `an unowned emulator isn't stopped when no project declares emulators`() = machineTest {
        val machine = machine(MachineResource.GRADLE_DAEMONS)

        machine.stopUnownedEmulator("emulator-5560")
        advanceUntilIdle()

        assertTrue(fake.stoppedSerials.isEmpty())
    }
}
