package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.io.AndroidSdk
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.SdkLocation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedDeviceStatesAndroidSdkTest {

    private val location = SdkLocation("/sdk", "/sdk/emulator/emulator", "/sdk/platform-tools/adb")
    private val otherLocation = SdkLocation("/other", "/other/emulator/emulator", "/other/platform-tools/adb")
    private var now = Instant.parse("2026-01-01T00:00:00Z")

    private class FakeAndroidSdk : AndroidSdk {
        var reads = 0
        var attached = mapOf("emulator-5554" to "device", "R5CT10ABCDE" to "device")
        var gate: CompletableDeferred<Unit>? = null
        val stopped = mutableListOf<String>()

        override fun locate(repositoryPath: String) = SdkLocation("/sdk", "/sdk/emulator/emulator", "/sdk/platform-tools/adb")

        override suspend fun listAvds(sdk: SdkLocation) = listOf("Pixel")

        var stateComputations = 0
        val probedSerials = mutableListOf<Set<String>>()

        override suspend fun attachedDevices(sdk: SdkLocation): Map<String, String> {
            reads++
            gate?.await()
            return attached
        }

        override suspend fun emulatorStates(sdk: SdkLocation, attached: Map<String, String>): Map<String, EmulatorState> {
            stateComputations++
            probedSerials += attached.keys
            return attached.filterKeys { it.startsWith("emulator-") }.mapValues { EmulatorState.RUNNING }
        }

        override suspend fun deviceProperties(sdk: SdkLocation, serial: String): Map<String, String>? = mapOf("ro.serialno" to serial)

        override fun startEmulator(sdk: SdkLocation, avd: String, consolePort: Int, noWindow: Boolean, audio: Boolean) =
            app.luxion.shogunai.domain.FakeAndroidSdk.FakeEmulatorProcess()

        override suspend fun cloneAvd(base: String, worktreePath: String) = "${base}__shogun_task"

        override fun worktreeAvds(worktreePath: String) = listOf("Pixel__shogun_task")

        override fun deleteAvd(name: String) {
            stopped += name
        }

        override suspend fun stopEmulator(sdk: SdkLocation, serial: String) {
            stopped += serial
        }
    }

    private val delegate = FakeAndroidSdk()
    private val shared = SharedDeviceStatesAndroidSdk(delegate, clock = { now })

    @Test
    fun `concurrent callers share one read`() = runTest {
        delegate.gate = CompletableDeferred()

        val callers = List(3) { async { shared.deviceStates(location) } }
        runCurrent()
        delegate.gate?.complete(Unit)

        assertEquals(List(3) { mapOf("emulator-5554" to EmulatorState.RUNNING) }, callers.awaitAll())
        assertEquals(1, delegate.reads)
    }

    @Test
    fun `a read within two seconds reuses the last one`() = runTest {
        shared.deviceStates(location)
        now = now.plusMillis(1_999)
        shared.deviceStates(location)

        assertEquals(1, delegate.reads)
    }

    @Test
    fun `a read two seconds later reads again`() = runTest {
        shared.deviceStates(location)
        now = now.plusSeconds(2)
        shared.deviceStates(location)

        assertEquals(2, delegate.reads)
    }

    @Test
    fun `different adb paths don't share a read`() = runTest {
        shared.deviceStates(location)
        shared.deviceStates(otherLocation)

        assertEquals(2, delegate.reads)
    }

    @Test
    fun `stopping an emulator invalidates the cached read and is delegated`() = runTest {
        shared.deviceStates(location)
        shared.stopEmulator(location, "emulator-5554")
        shared.deviceStates(location)

        assertEquals(2, delegate.reads)
        assertEquals(listOf("emulator-5554"), delegate.stopped)
    }

    @Test
    fun `emulator states and attached devices share one adb read`() = runTest {
        val attached = shared.attachedDevices(location)
        val states = shared.deviceStates(location)
        shared.deviceStates(location)

        assertEquals(setOf("emulator-5554", "R5CT10ABCDE"), attached.keys)
        assertEquals(mapOf("emulator-5554" to EmulatorState.RUNNING), states)
        assertEquals(1, delegate.reads)
        assertEquals(1, delegate.stateComputations)
    }

    @Test
    fun `every other call is delegated`() = runTest {
        assertEquals(mapOf("ro.serialno" to "R5CT10ABCDE"), shared.deviceProperties(location, "R5CT10ABCDE"))
        assertEquals(listOf("Pixel"), shared.listAvds(location))
        assertEquals("/sdk", shared.locate("/repo").root)
        assertEquals("Pixel__shogun_task", shared.cloneAvd("Pixel", "/repo/task"))
        assertEquals(listOf("Pixel__shogun_task"), shared.worktreeAvds("/repo/task"))
        shared.deleteAvd("Pixel__shogun_task")
        assertEquals(listOf("Pixel__shogun_task"), delegate.stopped)
    }

    @Test
    fun `states of some serials probe only those when nothing is cached`() = runTest {
        delegate.attached = mapOf("emulator-5554" to "device", "emulator-5560" to "device")
        val states = shared.deviceStates(location, setOf("emulator-5560"))

        assertEquals(mapOf("emulator-5560" to EmulatorState.RUNNING), states)
        assertEquals(listOf(setOf("emulator-5560")), delegate.probedSerials)

        shared.deviceStates(location)
        assertEquals(2, delegate.stateComputations)
    }

    @Test
    fun `states of some serials come from a cached reading when it has them`() = runTest {
        delegate.attached = mapOf("emulator-5554" to "device", "emulator-5560" to "device")
        shared.deviceStates(location)

        assertEquals(mapOf("emulator-5560" to EmulatorState.RUNNING), shared.deviceStates(location, setOf("emulator-5560")))
        assertEquals(1, delegate.stateComputations)
    }
}
