package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DerivedDataSource
import dev.taxilane.domain.model.BYTES_PER_GIGABYTE
import dev.taxilane.domain.model.DerivedDataQuota
import dev.taxilane.domain.model.DerivedDataQuotaMode
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.runSuspendCatching

class ResolveDerivedDataQuotaUseCase(
    private val source: DerivedDataSource,
) {
    suspend operator fun invoke(settings: ResourceSettings, usageBytes: Long): DerivedDataQuota = when (settings.quotaMode) {
        DerivedDataQuotaMode.NONE -> DerivedDataQuota(DerivedDataQuotaMode.NONE, null)
        DerivedDataQuotaMode.FIXED -> DerivedDataQuota(DerivedDataQuotaMode.FIXED, settings.fixedDerivedDataQuotaBytes)
        DerivedDataQuotaMode.AUTOMATIC -> DerivedDataQuota(DerivedDataQuotaMode.AUTOMATIC, runSuspendCatching { source.freeBytes() }.getOrNull()?.let { automatic(it, usageBytes) })
    }

    private fun automatic(freeBytes: Long, usageBytes: Long): Long =
        ((freeBytes + usageBytes) / AUTOMATIC_SHARE_DIVISOR).coerceIn(MIN_AUTOMATIC_QUOTA, MAX_AUTOMATIC_QUOTA)

    private companion object {
        const val AUTOMATIC_SHARE_DIVISOR = 4
        const val MIN_AUTOMATIC_QUOTA = 20 * BYTES_PER_GIGABYTE
        const val MAX_AUTOMATIC_QUOTA = 200 * BYTES_PER_GIGABYTE
    }
}
