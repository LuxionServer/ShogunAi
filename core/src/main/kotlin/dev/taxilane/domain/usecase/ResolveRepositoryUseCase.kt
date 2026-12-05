package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching
import java.nio.file.Path

class ResolveRepositoryUseCase(
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(directory: String): Result<String> = runSuspendCatching {
        val layout = git(directory, "rev-parse", "--path-format=absolute", "--git-common-dir", "--is-bare-repository")
        val lines = layout.stdout.lines().map { it.trim() }
        val commonDir = normalizePath(lines.first())
        if (!layout.isSuccess || commonDir.isEmpty()) throw WorktreeError.RepositoryNotFound(directory)
        if (lines.getOrNull(1) == "true") throw WorktreeError.BareRepositoryNotSupported(directory)
        if (commonDir.endsWith("/.git")) return@runSuspendCatching commonDir.removeSuffix("/.git")
        if (isBare(directory)) throw WorktreeError.BareRepositoryNotSupported(directory)
        mainWorktree(directory, commonDir)
    }

    private suspend fun isBare(directory: String): Boolean =
        git(directory, "config", "--bool", "core.bare").stdout.trim() == "true"

    private suspend fun mainWorktree(directory: String, commonDir: String): String {
        val configured = git(directory, "config", "--get", "core.worktree").stdout.trim()
        if (configured.isNotEmpty()) return normalizePath(Path.of(commonDir).resolve(configured).normalize().toString())
        val listing = git(directory, "worktree", "list", "--porcelain")
        if (!listing.isSuccess) throw WorktreeError.RepositoryNotFound(directory)
        val main = parseWorktreeList(listing.stdout).firstOrNull() ?: throw WorktreeError.RepositoryNotFound(directory)
        return main.path
    }

    private suspend fun git(directory: String, vararg args: String): CommandResult =
        executor.executeWithin(listOf("git", *args), CommandTimeouts.GIT_READ, directory)
}
