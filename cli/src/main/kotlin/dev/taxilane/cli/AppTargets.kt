package dev.taxilane.cli

import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.herdrDetail
import dev.taxilane.domain.usecase.orcaDetail

internal fun projectOrWorktreeRequest(createdAt: Long, projectId: String, settings: Boolean, worktree: String?): AppRequest =
    if (worktree != null && !settings) AppRequest.openWorktree(createdAt, projectId, worktree) else AppRequest.openProject(createdAt, projectId, settings)

internal suspend fun linkedWorktreeOf(
    directory: String,
    repository: String,
    topLevel: suspend (String) -> String,
    sameDirectory: (String, String) -> Boolean,
): String? = runSuspendCatching { topLevel(directory) }.getOrNull()?.takeUnless { sameDirectory(it, repository) }

internal fun appOpeningMessage(repository: String?, multirepoName: String?, request: AppRequest): String {
    if (repository == null) return "Opening Taxilane"
    val folder = repository.substringAfterLast('/')
    val worktree = request.worktreePath
    return when {
        multirepoName != null -> "Opening Taxilane; $multirepoName is a multirepo, its workspace repository belongs to it"
        request.settings -> "Opening the settings of $folder in Taxilane"
        worktree != null -> "Opening ${worktree.substringAfterLast('/')} of $folder in Taxilane"
        else -> "Opening $folder in Taxilane"
    }
}

internal fun herdrCloseFailure(path: String, error: WorktreeError) =
    "taxilane: couldn't close the Herdr workspace of $path: ${error.herdrDetail()}"

internal fun orcaCloseFailure(path: String, error: WorktreeError) =
    "taxilane: couldn't close the Orca terminals of $path: ${error.orcaDetail()}"
