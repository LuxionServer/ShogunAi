package dev.taxilane.cli

import dev.taxilane.domain.model.DeviceWaitProgress
import dev.taxilane.domain.model.HolderProtection
import dev.taxilane.domain.model.PoolHolder
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.toLocalClockTime

internal fun waitProgressLine(progress: DeviceWaitProgress): String {
    val device = if (progress.kind == ResourceKind.EMULATOR) "an emulator" else "a simulator"
    val holders = progress.holders.joinToString("; ") { it.waitDescription() }
    val next = progress.nextLeaseExpiry?.let { "; next lease expires at ${it.toLocalClockTime()}" }.orEmpty()
    return "waiting for $device: ${ordinal(progress.position)} of ${progress.waiting} in the queue, " +
        "limit ${progress.limit}: $holders$next"
}

private fun PoolHolder.waitDescription(): String {
    val protectionText = when (protection) {
        HolderProtection.AGENT_WORKING -> ", agent working"
        HolderProtection.LEASED -> ", lease until ${leaseExpiresAt!!.toLocalClockTime()}"
        else -> ""
    }
    return "$displayName ${state.name.lowercase()}$protectionText"
}

internal fun ordinal(position: Int): String {
    val suffix = when {
        position % 100 in 11..13 -> "th"
        position % 10 == 1 -> "st"
        position % 10 == 2 -> "nd"
        position % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$position$suffix"
}

internal fun unresponsiveEmulatorHint(serial: String): String =
    "taxilane: $serial isn't answering adb; wait and check again, or restart it with `taxilane emulator stop` and `taxilane emulator start`"
