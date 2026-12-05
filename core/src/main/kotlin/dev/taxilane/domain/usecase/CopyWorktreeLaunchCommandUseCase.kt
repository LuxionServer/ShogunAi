package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ClipboardWriter
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ShellQuoting
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class CopyWorktreeLaunchCommandUseCase(
    private val config: ProjectConfig,
    private val clipboard: ClipboardWriter,
    private val windows: Boolean = System.getProperty("os.name", "").startsWith("Windows", ignoreCase = true),
) {
    suspend operator fun invoke(worktreePath: String,
        agent: AgentLaunchConfig = config.agentLaunchConfig,
    ): Result<Unit> = runSuspendCatching {
        val directory = if (windows) ShellQuoting.windows(worktreePath) else ShellQuoting.posix(worktreePath)
        val command = "cd $directory && ${agent.resolvedCommand()}"
        clipboard.write(command).getOrElse { throw WorktreeError.ClipboardWriteFailed(it) }
    }
}
