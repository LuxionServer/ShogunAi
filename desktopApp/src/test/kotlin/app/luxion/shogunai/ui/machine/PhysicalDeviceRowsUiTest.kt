package app.luxion.shogunai.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.DeviceOverview
import app.luxion.shogunai.domain.model.DevicePlatform
import app.luxion.shogunai.domain.model.DeviceRelease
import app.luxion.shogunai.domain.model.RecordedDevice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PhysicalDeviceRowsUiTest {

    private val fixture = PhysicalDevicesFixture()
    private val bare = RecordedDevice("android:BARE0001", DevicePlatform.ANDROID, model = "SM-X100", lent = false, lastSeen = fixture.now.toEpochMilli())
    private val lending = CompletableDeferred<Result<RecordedDevice>>()

    private val watch = PhysicalDevicesWatch(
        read = { Result.success(fixture.state.copy(devices = listOf(DeviceOverview(bare, null, null)), waiting = emptyMap())) },
        actions = PhysicalDeviceActions(
            release = { Result.success(DeviceRelease(emptyList())) },
            lend = { lending.await() },
            withdraw = { Result.success(bare) },
            rename = { _, _ -> Result.success(bare) },
            forget = { Result.success(bare) },
        ),
        shouldRead = { true },
    )

    @Test
    fun `a device without marketing name or system version shows its model, and its actions wait while it is lent`() = runComposeUiTest {
        runBlocking { watch.refresh() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val machine = MachineResources(
            scope = scope,
            useCases = fixture.unusedMachineUseCases(),
            projects = { emptyList() },
            pathExists = { true },
            physicalDevices = watch,
        )
        setContent { MaterialTheme { PhysicalDevicesView(machine) { _, _ -> } } }

        assertEquals(2, onAllNodesWithText("SM-X100").fetchSemanticsNodes().size)
        assertTrue(onAllNodesWithText("Withdrawn").fetchSemanticsNodes().isNotEmpty())
        onNodeWithText("Lend").performClick()
        waitForIdle()

        assertEquals(bare.id, watch.busyDevice)
        assertTrue(onAllNodesWithTag("device-actions-${bare.id}").fetchSemanticsNodes().isEmpty())
        lending.complete(Result.success(bare))
        waitUntil { watch.busyDevice == null }
        scope.cancel()
    }
}
