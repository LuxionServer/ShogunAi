package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.TerminalLauncher
import dev.taxilane.domain.model.TerminalId
import dev.taxilane.domain.model.TerminalLaunch
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class WindowsTerminalLauncher(private val executor: ShellCommandExecutor) : TerminalLauncher {

    override val terminal = TerminalId.WINDOWS_TERMINAL

    override suspend fun open(launch: TerminalLaunch): Result<Unit> = runSuspendCatching {
        val command = listOf(
            "wt.exe", "-w", "0", "new-tab", "-d", escape(launch.worktreePath),
            "powershell.exe", "-NoExit", "-Command", escape(launch.line),
        )
        try {
            executor.runTool(command, CommandTimeouts.LOCAL_TOOL)
        } catch (failure: ToolCommandFailed) {
            throw WorktreeError.TerminalLaunchFailed(terminal, failure.detail)
        }
    }

    private fun escape(value: String): String = value.replace(";", "\\;")
}
