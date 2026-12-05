package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.HerdrOutcome
import app.luxion.shogunai.domain.model.OrcaOutcome
import app.luxion.shogunai.ui.i18n.Strings
import app.luxion.shogunai.ui.shell.MessageAction
import java.io.File

internal fun Strings.successMessage(success: WorktreeSuccess): String = when (success) {
    is WorktreeSuccess.Created -> listOfNotNull(
        if (success.commandsSkipped) worktreeCreatedCommandsSkipped(File(success.path).name) else worktreeCreated(File(success.path).name),
        podsNotice(success.pods),
    ).joinToString(" · ")
    WorktreeSuccess.RepairedAfterMove -> worktreesRepairedAfterMove
    is WorktreeSuccess.BranchDeleted -> branchDeleted(success.branch)
    is WorktreeSuccess.OpenedInHerdr -> {
        val name = File(success.path).name
        when (success.outcome) {
            HerdrOutcome.OPENED -> openedInHerdr(name)
            HerdrOutcome.STARTED_AGENT -> agentStartedInHerdr(name)
            HerdrOutcome.FOCUSED -> focusedInHerdr(name)
        }
    }
    is WorktreeSuccess.OpenedInOrca -> {
        val name = File(success.path).name
        when (success.outcome) {
            OrcaOutcome.STARTED_AGENT -> agentStartedInOrca(name)
            OrcaOutcome.FOCUSED -> focusedInOrca(name)
        }
    }
    is WorktreeSuccess.CleanedUp -> listOfNotNull(
        worktreesCleanedUp(success.removedCount),
        if (success.stoppedDaemons + success.keptDaemons > 0) {
            daemonsStopped(success.stoppedDaemons, success.keptDaemons, failed = 0)
        } else {
            null
        },
        success.stoppedEmulators.takeIf { it > 0 }?.let(::emulatorsStopped),
        success.deletedSimulators.takeIf { it > 0 }?.let(::simulatorsDeleted),
        success.deletedAvds.takeIf { it > 0 }?.let(::avdsDeleted),
        success.deletedDerivedDataFolders.takeIf { it > 0 }?.let {
            derivedDataDeleted(it, formatSize(success.derivedDataBytesFreed))
        },
        success.takenDownComposeProjects.takeIf { it > 0 }?.let(::composeProjectsTakenDown),
        success.removedComposeResources.takeIf { it > 0 }?.let(::composeResourcesRemoved),
    ).joinToString(" · ")
}

internal fun PendingSuccess.action(strings: Strings, board: WorktreeBoard): MessageAction? = when (success) {
    is WorktreeSuccess.Created -> projectId?.let(board::holder)?.let { holder ->
        MessageAction(strings.copyLaunchCommand) { holder.copyLastCreatedLaunchCommand() }
    }
    else -> null
}
