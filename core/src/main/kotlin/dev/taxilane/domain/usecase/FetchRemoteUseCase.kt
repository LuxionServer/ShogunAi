package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class FetchRemoteUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(): Result<Unit> = runSuspendCatching {
        val fetch = executor.executeWithin(
            command = listOf("git", "fetch", "--prune", "origin"),
            timeout = CommandTimeouts.NETWORK,
            workingDirectory = config.baseRepositoryPath,
        )
        if (!fetch.isSuccess) {
            throw WorktreeError.GitCommandFailed(fetch.command, fetch.exitCode, fetch.stderr)
        }
    }

    suspend fun hasOrigin(): Boolean = runSuspendCatching {
        executor.executeWithin(
            command = listOf("git", "remote", "get-url", "origin"),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = config.baseRepositoryPath,
        ).isSuccess
    }.getOrDefault(false)
}
