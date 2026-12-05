package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.io.RepositoryTrust
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.FlutterPubGet
import dev.taxilane.domain.model.NodeDependencies
import dev.taxilane.domain.model.PythonEnvironment
import dev.taxilane.domain.model.PodsPreparation
import dev.taxilane.domain.model.ProvisionedFile
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching

class ProvisionWorktreeUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val provisioningSource: RepositoryProvisioningSource,
    private val environment: WorktreeEnvironmentPreparer = WorktreeEnvironmentPreparer.NONE,
    private val trust: RepositoryTrust = RepositoryTrust.NONE,
    private val approval: RepositoryApproval = RepositoryApproval.SKIP,
    private val records: ProvisioningRecordStore = ProvisioningRecordStore.NONE,
) {
    suspend operator fun invoke(worktreePath: String): Result<ProvisionResult> = runSuspendCatching {
        val worktree = findLinkedWorktree(config, executor, worktreePath)
        val provisioned = checkLocalFilesAndResolve(config, executor, fileManager, provisioningSource)
        val applied = applyProvisionedFiles(config, fileManager, records, worktree.path, provisioned)
        val approved = settleApproval(config, trust, approval, provisioned.approvalSubject)
        val prepared = environment.prepare(config.baseRepositoryPath, worktree.path)
        val skipped = runPostCreateCommandsIfApproved(executor, approved, worktree.path, provisioned.approvalSubject)
        ProvisionResult(
            files = applied.files,
            skippedPostCreateCommands = skipped.commands,
            skippedVariables = skipped.variables,
            removed = applied.removed,
            skippedLinks = provisioned.skippedLinks,
            pods = prepared.pods,
            flutter = prepared.flutter,
            node = prepared.node,
            python = prepared.python,
        )
    }
}

data class ProvisionResult(
    val files: List<ProvisionedFile>,
    val skippedPostCreateCommands: List<List<String>> = emptyList(),
    val skippedVariables: List<String> = emptyList(),
    val removed: List<String> = emptyList(),
    val skippedLinks: List<String> = emptyList(),
    val pods: PodsPreparation = PodsPreparation(),
    val flutter: FlutterPubGet? = null,
    val node: NodeDependencies? = null,
    val python: PythonEnvironment? = null,
)

internal suspend fun findLinkedWorktree(
    config: ProjectConfig,
    executor: ShellCommandExecutor,
    worktreePath: String,
): Worktree {
    val target = normalizePath(worktreePath)
    val worktree = ListWorktreesUseCase(config, executor)().getOrThrow()
        .firstOrNull { normalizePath(it.path) == target }
        ?: throw WorktreeError.NotAWorktree(worktreePath)
    if (worktree.isMain) throw WorktreeError.NotAWorktree(worktreePath)
    return worktree
}
