package dev.taxilane.domain

import dev.taxilane.domain.io.EditorLauncher
import dev.taxilane.domain.io.FolderLauncher
import dev.taxilane.domain.io.TerminalLauncher
import dev.taxilane.domain.io.ToolDetector
import dev.taxilane.domain.io.ToolPreferenceRepository
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.TerminalId
import dev.taxilane.domain.model.TerminalLaunch

class FakeTerminalLauncher(
    override val terminal: TerminalId,
    var failure: Throwable? = null,
) : TerminalLauncher {

    val launches = mutableListOf<TerminalLaunch>()

    override suspend fun open(launch: TerminalLaunch): Result<Unit> {
        launches += launch
        return failure?.let { Result.failure(it) } ?: Result.success(Unit)
    }
}

class FakeEditorLauncher(
    override val editor: EditorId,
    var failure: Throwable? = null,
) : EditorLauncher {

    val opened = mutableListOf<String>()

    override suspend fun open(path: String): Result<Unit> {
        opened += path
        return failure?.let { Result.failure(it) } ?: Result.success(Unit)
    }
}

class FakeFolderLauncher(var failure: Throwable? = null) : FolderLauncher {

    val opened = mutableListOf<String>()

    override suspend fun open(path: String): Result<Unit> {
        opened += path
        return failure?.let { Result.failure(it) } ?: Result.success(Unit)
    }
}

class FakeToolDetector(var tools: DetectedTools = DetectedTools()) : ToolDetector {

    override suspend fun detect(): DetectedTools = tools
}

class FakeToolPreferenceRepository(
    var terminal: TerminalId? = null,
    var editor: EditorId? = null,
    var runner: RunnerId? = null,
) : ToolPreferenceRepository {

    override fun loadTerminal(): TerminalId? = terminal

    override fun saveTerminal(terminal: TerminalId?) {
        this.terminal = terminal
    }

    override fun loadEditor(): EditorId? = editor

    override fun saveEditor(editor: EditorId?) {
        this.editor = editor
    }

    override fun loadRunner(): RunnerId? = runner

    override fun saveRunner(runner: RunnerId?) {
        this.runner = runner
    }
}
