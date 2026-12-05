package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.io.PhysicalDevices
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.DeviceUsability
import dev.taxilane.domain.model.PendingDevice
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.SdkLocation
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AdbPhysicalDevices(
    private val sdk: AndroidSdk,
    private val repositoryPath: () -> String,
) : PhysicalDevices {

    private val mutex = Mutex()
    private val identities = mutableMapOf<String, Identity>()

    override suspend fun list(): PhysicalDeviceListing = mutex.withLock {
        val location = runSuspendCatching { sdk.locate(repositoryPath()) }.getOrNull() ?: return@withLock PhysicalDeviceListing()
        val attached = runSuspendCatching { sdk.attachedDevices(location) }.getOrDefault(emptyMap())
            .filterKeys { !it.startsWith(EMULATOR_PREFIX) }
        identities.keys.retainAll(attached.filterValues { it == ONLINE }.keys)
        val probed = probeUnknown(location, attached.filterValues { it == ONLINE }.keys - identities.keys)
        probed.forEach { (serial, probe) -> if (probe is Probe.Known) identities[serial] = probe.identity }
        val devices = mutableListOf<PhysicalDevice>()
        val pending = mutableListOf<PendingDevice>()
        attached.forEach { (serial, state) ->
            if (state != ONLINE) {
                pending += PendingDevice(DevicePlatform.ANDROID, serial, usabilityOf(state))
                return@forEach
            }
            when (val identity = identities[serial]) {
                null -> pending += PendingDevice(DevicePlatform.ANDROID, serial, probed.getValue(serial).usability())
                Identity.Emulator -> Unit
                is Identity.Device -> devices += identity.toDevice(serial)
            }
        }
        PhysicalDeviceListing(devices, pending)
    }

    private suspend fun probeUnknown(location: SdkLocation, serials: Set<String>): Map<String, Probe> = coroutineScope {
        serials.associateWith { serial -> async { probe(location, serial) } }.mapValues { it.value.await() }
    }

    private suspend fun probe(location: SdkLocation, serial: String): Probe {
        val properties = try {
            sdk.deviceProperties(location, serial)
        } catch (error: CommandExecutionException.TimedOut) {
            return Probe.Unresponsive
        } ?: return Probe.Unknown
        val identity = when {
            properties[QEMU] == "1" -> Identity.Emulator
            else -> properties[SERIAL_NUMBER]?.takeIf { it.isNotBlank() }?.let { Identity.Device(it, properties) } ?: return Probe.Unknown
        }
        return Probe.Known(identity)
    }

    private fun Probe.usability(): DeviceUsability =
        if (this == Probe.Unresponsive) DeviceUsability.UNRESPONSIVE else DeviceUsability.CONNECTING

    private fun Identity.Device.toDevice(serial: String): PhysicalDevice {
        val model = properties[MODEL].orNullIfBlank()
        val marketingName = MARKETING_NAMES.firstNotNullOfOrNull { properties[it].orNullIfBlank() } ?: model
        return PhysicalDevice(
            platform = DevicePlatform.ANDROID,
            identity = serialNumber,
            transport = serial,
            connection = connectionOf(serial),
            name = marketingName,
            manufacturer = properties[MANUFACTURER].orNullIfBlank(),
            model = model,
            marketingName = marketingName,
            osVersion = properties[ANDROID_VERSION].orNullIfBlank(),
        )
    }

    private sealed interface Probe {
        data object Unknown : Probe

        data object Unresponsive : Probe

        data class Known(val identity: Identity) : Probe
    }

    private sealed interface Identity {
        data object Emulator : Identity

        data class Device(val serialNumber: String, val properties: Map<String, String>) : Identity
    }

    private companion object {
        const val EMULATOR_PREFIX = "emulator-"
        const val ONLINE = "device"
        const val QEMU = "ro.kernel.qemu"
        const val SERIAL_NUMBER = "ro.serialno"
        const val MANUFACTURER = "ro.product.manufacturer"
        const val MODEL = "ro.product.model"
        const val ANDROID_VERSION = "ro.build.version.release"
    }
}

private val MARKETING_NAMES = listOf("ro.product.marketname", "ro.config.marketing_name")

internal fun connectionOf(serial: String): DeviceConnection =
    if (':' in serial || serial.contains("._adb-tls-connect.")) DeviceConnection.NETWORK else DeviceConnection.USB

private fun usabilityOf(state: String): DeviceUsability = when (state) {
    "unauthorized" -> DeviceUsability.UNAUTHORIZED
    "offline" -> DeviceUsability.OFFLINE
    else -> DeviceUsability.CONNECTING
}

private fun String?.orNullIfBlank(): String? = this?.takeIf { it.isNotBlank() }
