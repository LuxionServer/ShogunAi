package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MeasureWorktreeSizeUseCase(
    private val fileManager: FileManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend operator fun invoke(worktree: Worktree, allWorktrees: List<Worktree>): Result<Long?> = runSuspendCatching {
        if (worktree.isPrunable || !fileManager.exists(worktree.path)) return@runSuspendCatching null
        val path = normalizePath(worktree.path)
        val nested = allWorktrees
            .map { it.path }
            .filter { other -> normalizePath(other) != path && isInside(normalizePath(other), path) }
            .toSet()
        withContext(ioDispatcher) { fileManager.directorySize(worktree.path, excluding = nested) }
    }
}
