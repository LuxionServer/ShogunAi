package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class ResolveStartPointUseCase(
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(directory: String, ref: String): Result<String> = runSuspendCatching {
        if (isOptionLikeRef(ref)) throw WorktreeError.InvalidRef(ref)
        val result = executor.executeWithin(
            command = listOf("git", "rev-parse", "--verify", "--quiet", "$ref^{commit}"),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = directory,
        )
        val commit = result.stdout.trim()
        if (!result.isSuccess || commit.isEmpty()) {
            throw WorktreeError.StartPointNotFound(ref)
        }
        commit
    }

    suspend fun describe(directory: String, commit: String): String? {
        val result = executor.executeWithin(
            command = listOf("git", "log", "-1", "--format=%h %s", commit),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = directory,
        )
        return result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }
    }
}
