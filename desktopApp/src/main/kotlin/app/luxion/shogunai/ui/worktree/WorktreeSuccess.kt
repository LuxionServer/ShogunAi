package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.HerdrOutcome
import app.luxion.shogunai.domain.model.OrcaOutcome
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.domain.model.Worktree

sealed interface WorktreeSuccess {
    data class Created(
        val path: String,
        val commandsSkipped: Boolean = false,
        val pods: PodsPreparation = PodsPreparation(),
    ) : WorktreeSuccess {
        companion object {
            fun of(worktree: Worktree) = Created(
                worktree.path,
                worktree.skippedPostCreateCommands.isNotEmpty() || worktree.skippedVariables.isNotEmpty(),
                worktree.pods,
            )
        }
    }
    data object RepairedAfterMove : WorktreeSuccess
    data class OpenedInHerdr(val path: String, val outcome: HerdrOutcome) : WorktreeSuccess
    data class OpenedInOrca(val path: String, val outcome: OrcaOutcome) : WorktreeSuccess
    data class BranchDeleted(val branch: String) : WorktreeSuccess
    data class CleanedUp(
        val removedCount: Int,
        val stoppedDaemons: Int = 0,
        val keptDaemons: Int = 0,
        val stoppedEmulators: Int = 0,
        val deletedSimulators: Int = 0,
        val deletedAvds: Int = 0,
        val deletedDerivedDataFolders: Int = 0,
        val derivedDataBytesFreed: Long = 0,
        val takenDownComposeProjects: Int = 0,
        val removedComposeResources: Int = 0,
    ) : WorktreeSuccess {
        operator fun plus(other: CleanedUp) = CleanedUp(
            removedCount = removedCount + other.removedCount,
            stoppedDaemons = stoppedDaemons + other.stoppedDaemons,
            keptDaemons = keptDaemons + other.keptDaemons,
            stoppedEmulators = stoppedEmulators + other.stoppedEmulators,
            deletedSimulators = deletedSimulators + other.deletedSimulators,
            deletedAvds = deletedAvds + other.deletedAvds,
            deletedDerivedDataFolders = deletedDerivedDataFolders + other.deletedDerivedDataFolders,
            derivedDataBytesFreed = derivedDataBytesFreed + other.derivedDataBytesFreed,
            takenDownComposeProjects = takenDownComposeProjects + other.takenDownComposeProjects,
            removedComposeResources = removedComposeResources + other.removedComposeResources,
        )
    }
}

