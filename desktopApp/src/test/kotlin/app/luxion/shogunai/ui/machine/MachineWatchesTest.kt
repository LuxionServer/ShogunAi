package app.luxion.shogunai.ui.machine

import app.luxion.shogunai.domain.model.DerivedDataFolder
import app.luxion.shogunai.domain.model.DerivedDataOwner
import app.luxion.shogunai.domain.model.DesktopTurn
import app.luxion.shogunai.domain.model.DesktopTurnRelease
import app.luxion.shogunai.domain.model.DesktopTurnState
import app.luxion.shogunai.domain.model.DevicePlatform
import app.luxion.shogunai.domain.model.SimulatorStorage
import app.luxion.shogunai.domain.model.UnavailableDeletion
import app.luxion.shogunai.ui.i18n.EnglishStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MachineWatchesTest {

    private val holder = DesktopTurn("/home/dev/projects/main-repo/.git/worktrees/TASK-1", "/home/dev/projects/TASK-1", 0, 600_000)

    @Test
    fun `a desktop turn that can't be read keeps the last one and a release can be cancelled`() = runTest {
        var read = Result.success(DesktopTurnState(holder, emptyList()))
        val watch = DesktopTurnWatch(read = { read }, forceRelease = { Result.success(DesktopTurnRelease.NobodyHolds) })
        watch.refresh()

        read = Result.failure(IllegalStateException("unreadable"))
        watch.refresh()
        watch.requestRelease()
        watch.cancelRelease()

        assertEquals(holder, watch.state.holder)
        assertNull(watch.pendingRelease)
    }

    @Test
    fun `no desktop turn reads as free`() = runTest {
        val watch = DesktopTurnWatch.NONE

        watch.refresh()
        watch.confirmRelease()

        assertEquals(false, watch.isActive)
        assertNull(watch.error)
    }

    @Test
    fun `no physical devices read as none and every action fails`() = runTest {
        val watch = PhysicalDevicesWatch.NONE
        val actions = PhysicalDeviceActions.NONE

        watch.refresh()

        assertNull(watch.state)
        assertTrue(watch.waiting(DevicePlatform.ANDROID).isEmpty())
        assertTrue(watch.waitsOf("/home/dev/projects/TASK-1").isEmpty())
        assertTrue(actions.release("android:1").getOrThrow().released.isEmpty())
        assertTrue(listOf(actions.lend("android:1"), actions.withdraw("android:1"), actions.rename("android:1", "a"), actions.forget("android:1")).all { it.isFailure })
    }

    @Test
    fun `physical devices that can't be read keep the last ones, and a platform nobody waits for has no queue`() = runTest {
        val fixture = PhysicalDevicesFixture()
        var failing = false
        val watch = PhysicalDevicesWatch(
            read = { if (failing) Result.failure(IllegalStateException("unreadable")) else Result.success(fixture.state.copy(waiting = emptyMap())) },
            actions = PhysicalDeviceActions.NONE,
            shouldRead = { true },
        )
        watch.refresh()

        failing = true
        watch.refresh()

        assertEquals(2, watch.devices.size)
        assertTrue(watch.waiting(DevicePlatform.IOS).isEmpty())
    }

    @Test
    fun `swift builds can be deleted unless they are being deleted`() {
        assertNull(swiftBuildDeleteBlock(deleting = false, EnglishStrings))
        assertEquals(true, swiftBuildDeleteBlock(deleting = true, EnglishStrings)?.running)
    }

    @Test
    fun `derived data on a volume that isn't mounted has no project`() {
        val folder = DerivedDataFolder("/Volumes/External/DerivedData/App", "/Volumes/External/App.xcworkspace", null, null)

        assertEquals(MachineDerivedDataOwner.UnavailableVolume, derivedOwnerOf(DerivedDataOwner.UnavailableVolume, folder, emptyList()))
    }

    @Test
    fun `a failed deletion of unavailable simulators keeps its error`() {
        val job = Job()
        val storage = MachineSimulatorStorage(
            CoroutineScope(Dispatchers.Unconfined + job),
            SimulatorStorageActions(
                supported = true,
                list = { Result.success(SimulatorStorage(supported = true)) },
                deleteRuntime = { Result.failure(IllegalStateException("unused")) },
                deleteUnavailable = { Result.failure<UnavailableDeletion>(IllegalStateException("simctl failed")) },
            ),
        )

        storage.deleteUnavailable()

        assertEquals("simctl failed", storage.error?.message)
        assertNull(storage.report)
        job.cancel()
    }
}
