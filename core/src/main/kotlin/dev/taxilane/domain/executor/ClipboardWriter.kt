package dev.taxilane.domain.executor

interface ClipboardWriter {

    fun write(text: String): Result<Unit>
}
