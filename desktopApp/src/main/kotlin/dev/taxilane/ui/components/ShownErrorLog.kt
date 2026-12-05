package dev.taxilane.ui.components

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import java.time.Instant

class ShownErrorLog(
    private val log: DiagnosticsLog,
    private val now: () -> Instant = Instant::now,
    private val remembered: Int = REMEMBERED_ERRORS,
) {
    private val recorded = ArrayDeque<Throwable>()

    fun record(error: Throwable, summary: String, details: String?) {
        if (!remember(error)) return
        log.record(DiagnosticEntry(now(), DiagnosticKind.SHOWN_ERROR, summary, details?.takeIf { it.isNotBlank() } ?: error.stackTraceToString()))
    }

    private fun remember(error: Throwable): Boolean = synchronized(recorded) {
        if (recorded.any { it === error }) return false
        recorded.addLast(error)
        if (recorded.size > remembered) recorded.removeFirst()
        true
    }

    private companion object {
        const val REMEMBERED_ERRORS = 256
    }
}
