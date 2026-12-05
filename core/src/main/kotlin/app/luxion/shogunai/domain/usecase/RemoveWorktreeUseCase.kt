package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.runSuspendCatching

data class WorktreeRemoval(
    val herdrFailure: WorktreeError? = null,
    val branch: BranchDeletion? = null,
    val headlessAppFailure: WorktreeError? = null,
    val orcaFailure: WorktreeError? = null,
    val poolReleaseFailures: List<WorktreeError> = emptyList(),
    val avds: AvdDeletion = AvdDeletion(),
)

class RemoveWorktreeUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val closeHerdrWorkspaces: CloseHerdrWorkspacesUseCase? = null,
    private val fileManager: FileManager? = null,
    stopHeadlessApp: StopHeadlessAppUseCase? = null,
    releaseDesktopTurn: ReleaseDesktopTurnUseCase? = null,
    private val closeOrcaTerminals: CloseOrcaTerminalsUseCase? = null,
    releasePhysicalDevices: ReleasePhysicalDeviceUseCase? = null,
    releaseCustomPools: ReleaseCustomPoolUseCase? = null,
    removeAvds: WorktreeAvdRemoval? = null,
) {
    private val folderRemoval = WorktreeFolderRemoval(
        config, executor, fileManager, closeHerdrWorkspaces, stopHeadlessApp, releaseDesktopTurn, closeOrcaTerminals, releasePhysicalDevices, releaseCustomPools,
        removeAvds,
    )

    suspend operator fun invoke(
        worktreePath: String,
        branchToDelete: String? = null,
        force: Boolean = false,
        forceBranchDeletion: Boolean = false,
    ): Result<WorktreeRemoval> = runSuspendCatching {
        val workspaces = closeHerdrWorkspaces?.openWorkspaces(listOf(worktreePath)).orEmpty()
        val orcaTerminals = closeOrcaTerminals?.withTerminals(listOf(worktreePath)).orEmpty()
        val closing = folderRemoval.remove(worktreePath, force, workspaces[worktreePath], worktreePath in orcaTerminals)
        val remaining = if (closing.closedWorkspace) emptyMap() else workspaces
        val closeFailure = closeHerdrWorkspaces?.close(remaining, listOf(worktreePath)).orEmpty().firstOrNull()
        val herdrFailure = if (closeFailure != null) closeFailure.error else closing.failure
        val orcaFailure = closing.orcaFailure
            ?: if (closing.closedOrcaTerminals) null else closeOrcaTerminals?.close(orcaTerminals, listOf(worktreePath)).orEmpty().firstOrNull()?.error

        val branch = branchToDelete?.let { deleteBranch(it, forceBranchDeletion) }
        WorktreeRemoval(herdrFailure, branch, closing.headlessAppFailure, orcaFailure, closing.poolReleaseFailures, closing.avds)
    }

    private suspend fun deleteBranch(branch: String, forced: Boolean): BranchDeletion {
        if (isOptionLikeRef(branch)) return BranchDeletion.KeptFailed(WorktreeError.InvalidRef(branch).message)
        if (forced) return forceDeleteBranch(executor, config, branch)
        val mainBranch = ResolveMainBranchUseCase(config, executor)().getOrNull()
        return deleteBranchIfContained(executor, config, branch, mainBranch)
    }
}
