package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class DeleteBranchUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(branch: String): Result<BranchDeletion> = runSuspendCatching {
        if (isOptionLikeRef(branch)) throw WorktreeError.InvalidRef(branch)
        forceDeleteBranch(executor, config, branch)
    }
}
