package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DerivedDataSource
import dev.taxilane.domain.io.SwiftBuildSource
import dev.taxilane.domain.model.AttributedDerivedData
import dev.taxilane.domain.model.DerivedDataDeletionFailure
import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.DerivedDataKind
import dev.taxilane.domain.model.DerivedDataListing
import dev.taxilane.domain.model.DerivedDataOwner
import dev.taxilane.domain.model.DerivedDataQuotaMode
import dev.taxilane.domain.model.DerivedDataTrim
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException

class TrimDerivedDataUseCase(
    private val source: DerivedDataSource,
    private val list: ListDerivedDataUseCase,
    swiftBuilds: SwiftBuildSource = SwiftBuildSource.NONE,
    private val now: () -> Instant = Instant::now,
) {
    private val folders = DerivedDataFolders(source, swiftBuilds)

    suspend operator fun invoke(
        quotaBytes: Long?,
        worktrees: List<Worktree>,
        activeWorktreePaths: Set<String>,
        dryRun: Boolean = false,
        measured: DerivedDataListing? = null,
        quotaMode: DerivedDataQuotaMode = DerivedDataQuotaMode.FIXED,
    ): Result<DerivedDataTrim> = runSuspendCatching {
        if (quotaBytes == null) return@runSuspendCatching DerivedDataTrim(null, 0L, 0L, dryRun = dryRun, quotaMode = quotaMode)
        val active = activeWorktreePaths.map(::normalizePath).toSet()
        val listing = measured
            ?: list(worktrees, includeCompilationCache = false, measure = DerivedDataMeasure.ALL).getOrThrow()
        val usageBefore = listing.folders.sumOf { it.folder.sizeBytes ?: 0L }
        val inUse = listing.folders.filter { entry ->
            val owner = entry.owner
            owner is DerivedDataOwner.Worktree && isInUse(owner, active, entry.folder.lastAccessed)
        }
        val candidates = candidatesOf(listing.folders, inUse)

        var usage = usageBefore
        val released = mutableListOf<AttributedDerivedData>()
        val failures = mutableListOf<DerivedDataDeletionFailure>()
        for (candidate in candidates) {
            if (usage <= quotaBytes) break
            if (!dryRun && !stillReleasable(candidate, worktrees, active)) continue
            try {
                if (!dryRun) folders.delete(candidate.folder)
                released += candidate
                usage -= candidate.folder.sizeBytes ?: 0L
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failures += DerivedDataDeletionFailure(candidate.folder.path, error.message ?: "delete failed")
            }
        }
        DerivedDataTrim(quotaBytes, usageBefore, usage, released, inUse, failures, dryRun, quotaMode)
    }

    private fun candidatesOf(folders: List<AttributedDerivedData>, inUse: List<AttributedDerivedData>): List<AttributedDerivedData> {
        val byAccess = compareBy<AttributedDerivedData, Instant?>(nullsFirst()) { it.folder.lastAccessed }
        val orphans = folders.filter { it.owner == DerivedDataOwner.Orphaned }.sortedWith(byAccess)
        val unused = folders.filter { it.owner is DerivedDataOwner.Worktree && it !in inUse }.sortedWith(byAccess)
        return orphans + unused
    }

    private suspend fun stillReleasable(candidate: AttributedDerivedData, worktrees: List<Worktree>, active: Set<String>): Boolean {
        val current = folders.current(candidate.folder) ?: return false
        val candidateOwner = candidate.owner
        if (candidateOwner !is DerivedDataOwner.Worktree) return !source.projectExists(current.workspacePath)
        val sameOwner = current.kind == DerivedDataKind.SWIFT_BUILD || ownerOf(current, worktrees) == candidateOwner
        return sameOwner && !isInUse(candidateOwner, active, current.lastAccessed)
    }

    private fun ownerOf(folder: DerivedDataFolder, worktrees: List<Worktree>): DerivedDataOwner? =
        if (!source.projectExists(folder.workspacePath)) null
        else owningWorktree(folder.workspacePath, worktrees)?.let { DerivedDataOwner.Worktree(it.path) }

    private fun isInUse(owner: DerivedDataOwner.Worktree, active: Set<String>, lastAccessed: Instant?): Boolean =
        isWorktreeFolderInUse(owner.path, active, lastAccessed, now())
}
