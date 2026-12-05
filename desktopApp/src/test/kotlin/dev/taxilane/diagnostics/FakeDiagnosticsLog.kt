package dev.taxilane.diagnostics

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import java.util.concurrent.CopyOnWriteArrayList

class FakeDiagnosticsLog : DiagnosticsLog {
    val entries = CopyOnWriteArrayList<DiagnosticEntry>()
    override fun record(entry: DiagnosticEntry) {
        entries += entry
    }
    override fun recent(limit: Int): List<DiagnosticEntry> = entries.takeLast(limit)
}
