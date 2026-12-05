package dev.taxilane.domain.io

import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.TerminalId

interface ToolPreferenceRepository {
    fun loadTerminal(): TerminalId?
    fun saveTerminal(terminal: TerminalId?)
    fun loadEditor(): EditorId?
    fun saveEditor(editor: EditorId?)
    fun loadRunner(): RunnerId?
    fun saveRunner(runner: RunnerId?)
}
