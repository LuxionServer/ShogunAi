package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.PowerSource
import dev.taxilane.domain.model.runSuspendCatching

class PmsetPowerSource(private val executor: ShellCommandExecutor) : PowerSource {

    override suspend fun isOnBattery(): Boolean? {
        val result = runSuspendCatching { executor.executeWithin(listOf("pmset", "-g", "batt"), CommandTimeouts.LISTING) }.getOrNull()
        if (result == null || !result.isSuccess) return null
        return parsePowerSource(result.stdout)
    }
}

internal fun parsePowerSource(output: String): Boolean? {
    val firstLine = output.lineSequence().first()
    return when {
        "'Battery Power'" in firstLine -> true
        "'AC Power'" in firstLine -> false
        else -> null
    }
}
