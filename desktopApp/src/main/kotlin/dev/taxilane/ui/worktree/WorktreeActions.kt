package dev.taxilane.ui.worktree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.PerformAction
import dev.taxilane.ui.actions.contextMenuEntries
import dev.taxilane.ui.actions.toMenu
import dev.taxilane.ui.components.ContextMenuBox
import dev.taxilane.ui.components.LocalErrorFixActions
import dev.taxilane.ui.components.MenuEntry
import dev.taxilane.ui.components.copyText
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.launch

@Composable
fun rememberWorktreeActions(holder: ProjectWorktrees, worktree: Worktree, onCopyPath: () -> Unit = {}): PerformAction {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val fixActions = LocalErrorFixActions.current
    return { spec, agent ->
        when (spec.id) {
            ActionId.CopyPath -> scope.launch {
                clipboard.copyText(worktree.path)
                onCopyPath()
            }
            ActionId.SetDefaultRunner -> fixActions?.openPreferences?.invoke()
            else -> holder.perform(worktree, spec.id, agent)
        }
    }
}

@Composable
fun worktreeContextMenu(holder: ProjectWorktrees, worktree: Worktree): () -> List<MenuEntry> {
    val strings = LocalStrings.current
    val perform = rememberWorktreeActions(holder, worktree)
    return { holder.actionCatalog(worktree, strings).contextMenuEntries(strings).toMenu(strings, perform) }
}

@Composable
fun WorktreeContextMenu(entries: () -> List<MenuEntry>, content: @Composable () -> Unit) {
    ContextMenuBox(entries = entries, content = content)
}
