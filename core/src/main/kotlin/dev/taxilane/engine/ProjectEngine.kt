package dev.taxilane.engine

import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.usecase.CheckProvisionedFilesUseCase
import dev.taxilane.domain.usecase.CleanUpWorktreesUseCase
import dev.taxilane.domain.usecase.CloseHerdrWorkspacesUseCase
import dev.taxilane.domain.usecase.CreateWorktreeFromBranchUseCase
import dev.taxilane.domain.usecase.CreateWorktreeUseCase
import dev.taxilane.domain.usecase.DeleteBranchUseCase
import dev.taxilane.domain.usecase.FetchRemoteUseCase
import dev.taxilane.domain.usecase.ListBranchesUseCase
import dev.taxilane.domain.usecase.ListWorktreesUseCase
import dev.taxilane.domain.usecase.ProvisionWorktreeUseCase
import dev.taxilane.domain.usecase.ReadBaseBranchesUseCase
import dev.taxilane.domain.usecase.ReadWorktreeOverlapUseCase
import dev.taxilane.domain.usecase.RemoveWorktreeUseCase
import dev.taxilane.domain.usecase.RepairWorktreesUseCase
import dev.taxilane.domain.usecase.ResolveMainBranchUseCase
import dev.taxilane.domain.usecase.ResolveRecordedBasesUseCase
import dev.taxilane.domain.usecase.SetBaseBranchUseCase

class ProjectEngine(
    val config: ProjectConfig,
    private val engine: TaxilaneEngine,
) {
    private val ports = engine.ports
    private val executor = ports.executor
    private val fileManager = ports.fileManager

    val listWorktrees = ListWorktreesUseCase(config, executor, fileManager)
    val listBranches = ListBranchesUseCase(config, executor)
    val fetchRemote = FetchRemoteUseCase(config, executor)
    val resolveMainBranch = ResolveMainBranchUseCase(config, executor)
    val resolveRecordedBases = ResolveRecordedBasesUseCase(config, executor)
    val readBaseBranches = ReadBaseBranchesUseCase(config, executor)
    val readOverlap = ReadWorktreeOverlapUseCase(config, executor, ports.provisioningSource)
    val setBaseBranch = SetBaseBranchUseCase(config, executor)
    val deleteBranch = DeleteBranchUseCase(config, executor)
    val repair = RepairWorktreesUseCase(config, executor, fileManager)
    val closeHerdrWorkspaces = CloseHerdrWorkspacesUseCase(config, ports.herdr)
    val checkProvisioned = CheckProvisionedFilesUseCase(config, executor, fileManager, ports.provisioningSource, ports.provisioningRecords)

    val remove = RemoveWorktreeUseCase(
        config,
        executor,
        closeHerdrWorkspaces,
        fileManager,
        engine.stopHeadlessApp,
        engine.releaseDesktopTurn,
        engine.closeOrcaTerminals,
        engine.releasePhysicalDevice,
        engine.releaseCustomPool,
        engine.removeWorktreeAvds,
    )

    val cleanUp = CleanUpWorktreesUseCase(
        config,
        executor,
        closeHerdrWorkspaces,
        ports.composeProjects,
        fileManager,
        ports.composeRegistry,
        engine.stopHeadlessApp,
        engine.releaseDesktopTurn,
        engine.closeOrcaTerminals,
        engine.releasePhysicalDevice,
        engine.releaseCustomPool,
        engine.removeWorktreeAvds,
    )

    fun create(approval: RepositoryApproval): CreateWorktreeUseCase = CreateWorktreeUseCase(
        config, executor, fileManager, ports.provisioningSource, engine.prepareEnvironment, ports.trust, approval, ports.provisioningRecords,
    )

    fun createFromBranch(approval: RepositoryApproval): CreateWorktreeFromBranchUseCase = CreateWorktreeFromBranchUseCase(
        config, executor, fileManager, ports.provisioningSource, engine.prepareEnvironment, ports.trust, approval, ports.provisioningRecords,
    )

    fun provision(approval: RepositoryApproval): ProvisionWorktreeUseCase = ProvisionWorktreeUseCase(
        config, executor, fileManager, ports.provisioningSource, engine.prepareEnvironment, ports.trust, approval, ports.provisioningRecords,
    )
}
