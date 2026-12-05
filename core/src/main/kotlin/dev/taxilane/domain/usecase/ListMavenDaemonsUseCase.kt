package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.MavenDaemonSource
import dev.taxilane.domain.model.DaemonOwner
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.MavenDaemon
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching

class ListMavenDaemonsUseCase(
    private val source: MavenDaemonSource,
    private val fileManager: FileManager,
) {
    suspend operator fun invoke(worktrees: List<Worktree>?, worktreesRoot: String? = null): Result<List<MavenDaemon>> = runSuspendCatching {
        source.list().map { process -> MavenDaemon(process, worktrees?.let { ownerOf(process, it, worktreesRoot) }) }
    }

    private fun ownerOf(process: MavenDaemonProcess, worktrees: List<Worktree>, worktreesRoot: String?): DaemonOwner? {
        val directory = process.workingDirectory ?: return null
        owningWorktree(directory, worktrees)?.let { return DaemonOwner.Worktree(it.path) }
        if (fileManager.exists(directory)) return DaemonOwner.OtherProject
        val insideWorktreesFolder = worktreesRoot?.let { isInside(normalizePath(directory), normalizePath(it)) } == true
        return if (insideWorktreesFolder) DaemonOwner.RemovedWorktree else DaemonOwner.OtherProject
    }
}

fun idleMavenDaemonsOfRemovedWorktrees(
    daemons: List<MavenDaemon>,
    worktreesBeforeCleanup: List<Worktree>,
    removedPaths: List<String>,
): List<Long> {
    val removed = removedPaths.map(::normalizePath).toSet()
    return daemons
        .filter { it.process.state is DaemonState.Idle }
        .filter { daemon ->
            val directory = daemon.process.workingDirectory ?: return@filter false
            val owner = owningWorktree(directory, worktreesBeforeCleanup) ?: return@filter false
            normalizePath(owner.path) in removed
        }
        .map { it.pid }
}

fun totalMavenResidentMemory(daemons: List<MavenDaemon>): Long = daemons.sumOf { it.process.residentMemoryBytes }
