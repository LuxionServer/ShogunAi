package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.MachineCapacity
import dev.taxilane.domain.io.PowerSource
import dev.taxilane.domain.io.ResourceLimitsRepository
import dev.taxilane.domain.model.BYTES_PER_GIGABYTE
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.RefreshCadence
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.runSuspendCatching

class ResolveRefreshCadenceUseCase(
    private val repository: ResourceLimitsRepository,
    private val capacity: MachineCapacity,
    private val powerSource: PowerSource = PowerSource.UNKNOWN,
    private val now: () -> Long = System::currentTimeMillis,
) {
    @Volatile
    private var lastPowerRead: PowerRead? = null

    suspend operator fun invoke(): RefreshCadence =
        when (runSuspendCatching { repository.load() }.getOrDefault(ResourceSettings()).profile) {
            CapacityProfile.LIGHT -> RefreshCadence.LIGHT
            CapacityProfile.BALANCED, CapacityProfile.CUSTOM -> RefreshCadence.BALANCED
            CapacityProfile.PER_WORKTREE -> RefreshCadence.PER_WORKTREE
            CapacityProfile.AUTOMATIC -> automatic()
        }

    private suspend fun automatic(): RefreshCadence {
        if (isOnBattery()) return RefreshCadence.LIGHT
        val memory = capacity.totalMemoryBytes() ?: return RefreshCadence.LIGHT
        return if (memory >= BALANCED_MINIMUM_GIGABYTES * BYTES_PER_GIGABYTE) RefreshCadence.BALANCED else RefreshCadence.LIGHT
    }

    private suspend fun isOnBattery(): Boolean {
        val cached = lastPowerRead
        if (cached != null && now() - cached.readAt < POWER_READ_INTERVAL_MILLIS) return cached.onBattery
        val onBattery = runSuspendCatching { powerSource.isOnBattery() }.getOrNull() ?: false
        lastPowerRead = PowerRead(onBattery, now())
        return onBattery
    }

    private data class PowerRead(val onBattery: Boolean, val readAt: Long)

    private companion object {
        const val BALANCED_MINIMUM_GIGABYTES = 16L
        const val POWER_READ_INTERVAL_MILLIS = 60_000L
    }
}
