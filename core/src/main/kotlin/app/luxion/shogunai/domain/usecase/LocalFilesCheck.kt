package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.io.RepositoryProvisioningSource
import app.luxion.shogunai.domain.model.LocalFileOrigin
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.UnavailableLocalFile
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.domain.model.isLocalPattern

internal data class LocalFilesCheck(val provisioned: ProvisionedFiles, val unavailable: List<UnavailableLocalFile>) {
    val checked: Int get() = (provisioned.copied + provisioned.linked).distinct().size + provisioned.linkedFolders.size
}

internal suspend fun checkLocalFiles(
    config: ProjectConfig,
    executor: ShellCommandExecutor,
    fileManager: FileManager,
    provisioningSource: RepositoryProvisioningSource,
): LocalFilesCheck {
    val missing = missingLocalEntries(config, fileManager)
    val provisioned = resolveProvisionedFiles(config, executor, fileManager, provisioningSource)
    return LocalFilesCheck(provisioned, missing + unavailableProvisionedFiles(config, fileManager, provisioned, missing.map { it.path }.toSet()))
}

internal fun missingLocalEntries(config: ProjectConfig, fileManager: FileManager): List<UnavailableLocalFile> =
    config.secretFiles
        .filterNot(::isLocalPattern)
        .filterNot { fileManager.exists(config.baseSecretPath(it)) }
        .map { unavailableLocalFile(config, it, LocalFileOrigin.PROJECT, UnavailableReason.Missing) }

private fun unavailableProvisionedFiles(
    config: ProjectConfig,
    fileManager: FileManager,
    provisioned: ProvisionedFiles,
    alreadyReported: Set<String>,
): List<UnavailableLocalFile> {
    val origin = { file: String -> if (file in provisioned.repositoryFiles) LocalFileOrigin.REPOSITORY else LocalFileOrigin.PROJECT }
    val files = (provisioned.copied + provisioned.linked).distinct().filterNot { it in alreadyReported }
    val unavailableFiles = files.mapNotNull { file ->
        fileManager.unavailableReason(config.baseSecretPath(file))?.let { unavailableLocalFile(config, file, origin(file), it) }
    }
    val unreadableEntries = provisioned.unreadableInFolders.map { entry ->
        val reason = fileManager.unavailableReason(config.baseSecretPath(entry)) ?: UnavailableReason.Unreadable(null)
        unavailableLocalFile(config, entry, LocalFileOrigin.PROJECT, reason)
    }
    return unavailableFiles + unreadableEntries
}

private fun unavailableLocalFile(config: ProjectConfig, path: String, origin: LocalFileOrigin, reason: UnavailableReason) =
    UnavailableLocalFile(path, config.baseSecretPath(path), origin, reason)
