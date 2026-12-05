package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching

class RepairWorktreesUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
) {
    suspend operator fun invoke(previousWorktreesRoot: String? = null): Result<List<String>> = runSuspendCatching {
        if (!fileManager.exists(config.baseRepositoryPath)) {
            throw WorktreeError.BaseRepositoryNotFound(config.baseRepositoryPath)
        }

        val list = executor.executeWithin(
            command = listOf("git", "worktree", "list", "--porcelain"),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = config.baseRepositoryPath,
        )
        if (!list.isSuccess) {
            throw WorktreeError.GitCommandFailed(list.command, list.exitCode, list.stderr)
        }

        val movedWorktreePaths = parseWorktreeList(list.stdout).withoutBaseRepositoryEntry()
            .filterNot { fileManager.exists(it.path) }
            .mapNotNull { relocatedPath(it.path, previousWorktreesRoot) }
            .filter { fileManager.exists(it) }

        val repair = executor.executeWithin(
            command = listOf("git", "worktree", "repair") + movedWorktreePaths,
            timeout = CommandTimeouts.LOCAL_WORK,
            workingDirectory = config.baseRepositoryPath,
        )
        if (!repair.isSuccess) {
            throw WorktreeError.GitCommandFailed(repair.command, repair.exitCode, repair.stderr)
        }
        movedWorktreePaths
    }

    private fun List<Worktree>.withoutBaseRepositoryEntry(): List<Worktree> = drop(1)

    private fun relocatedPath(oldPath: String, previousWorktreesRoot: String?): String? {
        val previousRoot = (previousWorktreesRoot ?: oldPath.substringBeforeLast('/', "")).trimEnd('/')
        if (previousRoot.isEmpty() || previousRoot == config.worktreesRoot.trimEnd('/')) return null
        if (!oldPath.startsWith("$previousRoot/")) return null
        return joinPath(config.worktreesRoot, oldPath.removePrefix("$previousRoot/"))
    }
}
