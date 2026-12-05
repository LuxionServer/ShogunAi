package dev.taxilane.diagnostics

suspend fun copyDiagnosticReport(build: suspend () -> String, copy: suspend (String) -> Unit, confirm: () -> Unit) {
    copy(build())
    confirm()
}
