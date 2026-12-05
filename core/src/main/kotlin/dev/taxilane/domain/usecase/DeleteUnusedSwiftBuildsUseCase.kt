package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.SwiftBuildSource
import dev.taxilane.domain.model.DerivedDataDeletionFailure
import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.SwiftBuildDeletion
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException

class DeleteUnusedSwiftBuildsUseCase(
    private val swiftBuilds: SwiftBuildSource,
    private val now: () -> Instant = Instant::now,
) {
    suspend operator fun invoke(worktrees: List<Worktree>, activeWorktreePaths: Set<String>): Result<SwiftBuildDeletion> = runSuspendCatching {
        val active = activeWorktreePaths.map(::normalizePath).toSet()
        val deleted = mutableListOf<DerivedDataFolder>()
        val inUse = mutableListOf<DerivedDataFolder>()
        val failures = mutableListOf<DerivedDataDeletionFailure>()
        worktrees.mapNotNull { swiftBuilds.folderOf(it.path) }.forEach { folder ->
            if (isInUse(folder, active)) {
                inUse += folder
                return@forEach
            }
            try {
                val measured = folder.copy(sizeBytes = swiftBuilds.size(folder))
                val current = swiftBuilds.folderOf(folder.workspacePath)
                when {
                    current == null -> Unit
                    isInUse(current, active) -> inUse += measured
                    else -> {
                        swiftBuilds.delete(current)
                        deleted += measured
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failures += DerivedDataDeletionFailure(folder.path, error.message ?: "delete failed")
            }
        }
        SwiftBuildDeletion(deleted = deleted, inUse = inUse, failures = failures)
    }

    private fun isInUse(folder: DerivedDataFolder, active: Set<String>): Boolean =
        isWorktreeFolderInUse(folder.workspacePath, active, folder.lastAccessed, now())
}
