package dev.taxilane.domain.io

import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.RecordedDevice

fun interface PhysicalDevices {

    suspend fun list(): PhysicalDeviceListing
}

interface PhysicalDeviceInventoryStore {

    fun read(): List<RecordedDevice>

    fun write(devices: List<RecordedDevice>)
}

interface PhysicalDeviceLeaseStore {

    fun read(): DeviceLeases

    fun write(leases: DeviceLeases)
}
