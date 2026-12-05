package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.io.ToolDetector
import dev.taxilane.domain.io.ToolPreferenceRepository
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.TerminalId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ToolsPreferences(
    private val repository: ToolPreferenceRepository,
    private val detector: ToolDetector,
    val android: AndroidCliPreferences = AndroidCliPreferences.NONE,
) {
    var detected by mutableStateOf<DetectedTools?>(null)
        private set
    var chosenTerminal by mutableStateOf(repository.loadTerminal())
        private set
    var chosenEditor by mutableStateOf(repository.loadEditor())
        private set
    var chosenRunner by mutableStateOf(repository.loadRunner())
        private set

    val installedRunners: List<RunnerId>
        get() = detected?.let { tools -> RunnerId.entries.filter { it in tools.runners } } ?: RunnerId.entries

    val defaultRunner: RunnerId?
        get() = (chosenRunner ?: RunnerId.HERDR).takeIf { it in installedRunners } ?: installedRunners.firstOrNull()

    val availableTerminals: List<TerminalId> get() = detected?.terminals.orEmpty()
    val availableEditors: List<EditorId> get() = detected?.editors.orEmpty()

    val claudeDesktopAvailable: Boolean get() = detected?.claudeDesktop == true

    val terminalInUse: TerminalId? get() = chosenTerminal?.takeIf { it in availableTerminals }

    val terminalShown: TerminalId? get() = terminalInUse ?: availableTerminals.firstOrNull()

    val editorShown: EditorId? get() = chosenEditor?.takeIf { it in availableEditors } ?: availableEditors.firstOrNull()

    fun editorFor(override: EditorId?): EditorId? = override?.takeIf { it in availableEditors } ?: editorShown

    suspend fun refresh() {
        detected = withContext(Dispatchers.IO) { detector.detect() }
        android.refresh()
    }

    fun chooseTerminal(terminal: TerminalId) {
        chosenTerminal = terminal
        repository.saveTerminal(terminal)
    }

    fun chooseRunner(runner: RunnerId) {
        chosenRunner = runner
        repository.saveRunner(runner)
    }

    fun chooseEditor(editor: EditorId) {
        chosenEditor = editor
        repository.saveEditor(editor)
    }

    companion object {
        val NONE = ToolsPreferences(repository = NoToolPreferences, detector = NoToolDetector)
    }
}

internal object NoToolPreferences : ToolPreferenceRepository {
    override fun loadTerminal(): TerminalId? = null
    override fun saveTerminal(terminal: TerminalId?) = Unit
    override fun loadEditor(): EditorId? = null
    override fun saveEditor(editor: EditorId?) = Unit
    override fun loadRunner(): RunnerId? = null
    override fun saveRunner(runner: RunnerId?) = Unit
}

internal object NoToolDetector : ToolDetector {
    override suspend fun detect() = DetectedTools()
}
