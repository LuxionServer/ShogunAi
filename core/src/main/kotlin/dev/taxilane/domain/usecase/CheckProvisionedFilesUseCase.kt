package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProvisionDrift
import dev.taxilane.domain.model.ProvisionDriftState
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching

class CheckProvisionedFilesUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val provisioningSource: RepositoryProvisioningSource,
    private val records: ProvisioningRecordStore = ProvisioningRecordStore.NONE,
) {
    suspend operator fun invoke(worktreePath: String): Result<List<ProvisionDrift>> = runSuspendCatching {
        val worktree = findLinkedWorktree(config, executor, worktreePath)
        val provisioned = checkProvisioningAndResolveFiles(config, executor, fileManager, provisioningSource)
        val copiedDrift = provisioned.copied.mapNotNull { fileName ->
            val destination = joinPath(worktree.path, fileName)
            when {
                !fileManager.exists(destination) -> ProvisionDrift(fileName, ProvisionDriftState.MISSING)
                !fileManager.hasSameContent(config.baseSecretPath(fileName), destination) ->
                    ProvisionDrift(fileName, ProvisionDriftState.DIFFERS)
                else -> null
            }
        }
        val linkedDrift = provisioned.linked.mapNotNull { fileName ->
            val destination = joinPath(worktree.path, fileName)
            when {
                !fileManager.exists(destination) -> ProvisionDrift(fileName, ProvisionDriftState.MISSING)
                !fileManager.isSymbolicLinkTo(destination, config.baseSecretPath(fileName)) ->
                    ProvisionDrift(fileName, ProvisionDriftState.NOT_LINKED)
                else -> null
            }
        }
        val linkedFolderDrift = provisioned.linkedFolders.keys.mapNotNull { folder ->
            val destination = joinPath(worktree.path, folder)
            when {
                !fileManager.exists(destination) -> ProvisionDrift(folder, ProvisionDriftState.MISSING)
                !fileManager.isSymbolicLinkTo(destination, config.baseSecretPath(folder)) ->
                    ProvisionDrift(folder, ProvisionDriftState.NOT_LINKED)
                else -> null
            }
        }
        val previous = records.read(worktree.path)
        val deletedDrift = provisioned.copiedFolders.flatMap { (folder, files) -> deletedFromBase(folder, files, previous) }
            .filter { fileManager.exists(joinPath(worktree.path, it)) }
            .map { ProvisionDrift(it, ProvisionDriftState.DELETED_IN_BASE) }
        copiedDrift + linkedDrift + linkedFolderDrift + deletedDrift
    }
}
