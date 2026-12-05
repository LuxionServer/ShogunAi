package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.io.RepositoryTrust
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.REMOTE_PREFIX
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class CreateWorktreeFromBranchUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val provisioningSource: RepositoryProvisioningSource,
    private val environment: WorktreeEnvironmentPreparer = WorktreeEnvironmentPreparer.NONE,
    private val trust: RepositoryTrust = RepositoryTrust.NONE,
    private val approval: RepositoryApproval = RepositoryApproval.SKIP,
    private val records: ProvisioningRecordStore = ProvisioningRecordStore.NONE,
) {
    suspend operator fun invoke(branch: String): Result<Worktree> =
        runSuspendCatching {
            val branchName = branch.trim()
            require(branchName.isNotEmpty()) { "Branch must not be blank" }
            if (isOptionLikeRef(branchName)) throw WorktreeError.InvalidRef(branchName)

            if (!fileManager.exists(config.baseRepositoryPath)) {
                throw WorktreeError.BaseRepositoryNotFound(config.baseRepositoryPath)
            }

            requireFreeWorktreePath(branchName)
            val source = resolveSource(branchName) ?: throw WorktreeError.BranchNotFound(branchName)
            val worktreePath = requireFreeWorktreePath(source.localName)

            val provisioned = checkLocalFilesAndResolve(config, executor, fileManager, provisioningSource)

            addWorktreeAndCopySecrets(
                config = config,
                executor = executor,
                fileManager = fileManager,
                worktreePath = worktreePath,
                branch = source.localName,
                addArgs = source.addArgs(worktreePath),
                createdBranch = source.localName.takeIf { source.isRemote },
                provisioned = provisioned,
                environment = environment,
                trust = trust,
                approval = approval,
                records = records,
            )
        }

    private fun requireFreeWorktreePath(branch: String): String {
        val worktreePath = config.worktreePathForBranch(branch)
        if (fileManager.exists(worktreePath)) {
            throw WorktreeError.WorktreeAlreadyExists(worktreePath)
        }
        return worktreePath
    }

    private suspend fun resolveSource(name: String): BranchSource? = when {
        refExists("refs/heads/$name") -> BranchSource(name, isRemote = false)
        name.startsWith(REMOTE_PREFIX) && refExists("refs/remotes/$name") ->
            BranchSource(name.removePrefix(REMOTE_PREFIX), isRemote = true)
        refExists("refs/remotes/$REMOTE_PREFIX$name") -> BranchSource(name, isRemote = true)
        else -> null
    }

    private suspend fun refExists(ref: String): Boolean =
        executor.executeWithin(
            command = listOf("git", "show-ref", "--verify", "--quiet", ref),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = config.baseRepositoryPath,
        ).isSuccess

    private class BranchSource(val localName: String, val isRemote: Boolean) {
        fun addArgs(worktreePath: String): List<String> =
            if (isRemote) {
                listOf("git", "worktree", "add", "--track", "-b", localName, worktreePath, "$REMOTE_PREFIX$localName")
            } else {
                listOf("git", "worktree", "add", worktreePath, localName)
            }
    }
}
