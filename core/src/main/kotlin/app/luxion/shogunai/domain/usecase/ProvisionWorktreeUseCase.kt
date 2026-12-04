package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.io.ProvisioningRecordStore
import app.luxion.shogunai.domain.io.RepositoryApproval
import app.luxion.shogunai.domain.io.RepositoryTrust
import app.luxion.shogunai.domain.io.RepositoryProvisioningSource
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.FlutterPubGet
import app.luxion.shogunai.domain.model.NodeDependencies
import app.luxion.shogunai.domain.model.PythonEnvironment
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.domain.model.ProvisionedFile
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.normalizePath
import app.luxion.shogunai.domain.model.runSuspendCatching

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
