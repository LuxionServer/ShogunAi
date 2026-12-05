package dev.taxilane.ui.palette

import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.machine.MachineResource
import dev.taxilane.ui.shell.ShellDestination
import dev.taxilane.ui.worktree.StateBadgeKind
import dev.taxilane.ui.worktree.WorktreeRef

enum class PaletteKind { VIEW, SETTING, PROJECT, WORKTREE, ACTION }

enum class PaletteCommand { ADD_PROJECT, CLEAN_UP, RELOAD, TOGGLE_SIDEBAR, OPEN_PREFERENCES }

sealed interface PaletteAction {
    data class Open(val destination: ShellDestination) : PaletteAction
    data class SelectWorktree(val ref: WorktreeRef) : PaletteAction
    data class CopyLaunchCommand(val ref: WorktreeRef) : PaletteAction
    data class NewWorktreeIn(val projectId: String) : PaletteAction
    data class RunSelected(val id: ActionId, val agent: String?) : PaletteAction
    data class Run(val command: PaletteCommand) : PaletteAction
}

data class PaletteItem(
    val id: String,
    val kind: PaletteKind,
    val title: String,
    val keys: List<String>,
    val contextKeys: List<String> = emptyList(),
    val context: String? = null,
    val shortcut: String? = null,
    val indicator: StateBadgeKind? = null,
    val machineResource: MachineResource? = null,
    val primary: PaletteAction,
    val secondary: PaletteAction? = null,
)

fun paletteFooter(item: PaletteItem, strings: Strings, secondaryShortcut: String): String =
    listOfNotNull(
        "↵ ${item.primary.hint(strings)}",
        item.secondary?.let { "$secondaryShortcut ${it.hint(strings)}" },
    ).joinToString(" · ")

private fun PaletteAction.hint(strings: Strings): String = when (this) {
    is PaletteAction.Open -> strings.paletteEnterOpen
    is PaletteAction.SelectWorktree -> strings.paletteEnterShowWorktree
    is PaletteAction.CopyLaunchCommand -> strings.copyLaunchCommand
    is PaletteAction.NewWorktreeIn, is PaletteAction.RunSelected, is PaletteAction.Run -> strings.paletteEnterRun
}
