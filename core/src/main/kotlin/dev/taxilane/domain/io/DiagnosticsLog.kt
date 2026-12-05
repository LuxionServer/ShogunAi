package dev.taxilane.domain.io

import dev.taxilane.domain.model.DiagnosticEntry

interface DiagnosticsLog {

    fun record(entry: DiagnosticEntry)

    fun recent(limit: Int): List<DiagnosticEntry>
}
