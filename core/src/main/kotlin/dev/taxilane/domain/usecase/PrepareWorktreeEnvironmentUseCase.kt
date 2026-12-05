package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.FlutterPubGet
import dev.taxilane.domain.model.NodeDependencies
import dev.taxilane.domain.model.PodsPreparation
import dev.taxilane.domain.model.PythonEnvironment
import dev.taxilane.domain.model.WorktreeEnvironment
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching

data class PreparedWorktree(
    val pods: PodsPreparation = PodsPreparation(),
    val flutter: FlutterPubGet? = null,
    val node: NodeDependencies? = null,
    val python: PythonEnvironment? = null,
)

fun interface WorktreeEnvironmentPreparer {
    suspend fun prepare(repositoryPath: String, worktreePath: String): PreparedWorktree

    companion object {
        val NONE = WorktreeEnvironmentPreparer { _, _ -> PreparedWorktree() }
    }
}

class PrepareWorktreeEnvironmentUseCase(
    private val resolve: ResolveWorktreeEnvironmentUseCase,
    private val writeEnvironmentFile: WriteEnvironmentFileUseCase,
    private val pods: CocoaPodsPreparer = CocoaPodsPreparer.NONE,
    private val flutterPackages: FlutterPackagesPreparer = FlutterPackagesPreparer.NONE,
    private val nodeDependencies: NodeDependenciesPreparer = NodeDependenciesPreparer.NONE,
    private val pythonEnvironment: PythonEnvironmentPreparer = PythonEnvironmentPreparer.NONE,
) : WorktreeEnvironmentPreparer {

    override suspend fun prepare(repositoryPath: String, worktreePath: String): PreparedWorktree {
        val environment = resolve(repositoryPath, worktreePath).getOrThrow()
        writeEnvironmentFile(repositoryPath, worktreePath, environment).getOrThrow()
        return PreparedWorktree(
            pods = pods.prepare(repositoryPath, worktreePath),
            flutter = flutterPackages.prepare(repositoryPath, worktreePath),
            node = nodeDependencies.prepare(repositoryPath, worktreePath, environment.declarationApproved),
            python = pythonEnvironment.prepare(repositoryPath, worktreePath, environment.declarationApproved),
        )
    }
}

class WriteEnvironmentFileUseCase(
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val provisioningSource: RepositoryProvisioningSource,
) {
    suspend operator fun invoke(
        repositoryPath: String,
        worktreePath: String,
        environment: WorktreeEnvironment,
    ): Result<String?> = runSuspendCatching {
        if (!environment.declarationApproved) return@runSuspendCatching null
        val envFile = provisioningSource.read(repositoryPath).environment.envFile ?: return@runSuspendCatching null
        val tracked = executor.executeWithin(
            command = listOf("git", "ls-files", "--error-unmatch", "--", envFile),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = worktreePath,
        )
        if (tracked.isSuccess) throw WorktreeError.EnvironmentFileTracked(envFile)
        val path = joinPath(worktreePath, envFile)
        if (!fileManager.isInside(worktreePath, path)) throw WorktreeError.EnvironmentFileOutsideWorktree(envFile)
        runSuspendCatching { fileManager.writeText(path, formatEnvironment(environment, EnvironmentFormat.DOTENV)) }
            .getOrElse { throw WorktreeError.EnvironmentFileWriteFailed(path, it) }
        path
    }
}
