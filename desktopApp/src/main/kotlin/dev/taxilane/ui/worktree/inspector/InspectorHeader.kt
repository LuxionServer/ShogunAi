package dev.taxilane.ui.worktree.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeOrigin
import dev.taxilane.ui.components.InlineConfirmIconAction
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.StatusChip
import dev.taxilane.ui.components.WithTooltip
import dev.taxilane.ui.components.copyText
import dev.taxilane.ui.components.rememberInlineConfirm
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.theme.TaxilaneTheme
import dev.taxilane.ui.theme.Status
import dev.taxilane.ui.worktree.originLabel
import kotlinx.coroutines.launch

@Composable
fun InspectorHeader(worktree: Worktree, origin: WorktreeOrigin?, projectName: String?, worktreesRoot: String, home: String) {
    val strings = LocalStrings.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        projectName?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(
                worktree.branch ?: strings.detachedHead,
                style = TaxilaneTheme.typography.data,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (worktree.isMain) StatusChip(Status.NEUTRAL, strings.mainWorktree)
            origin?.takeIf { it != WorktreeOrigin.TAXILANE }?.let { StatusChip(Status.NEUTRAL, originLabel(it, strings)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            WithTooltip(label = worktree.path, modifier = Modifier.weight(1f)) {
                Text(
                    displayPath(worktree.path, worktreesRoot, home),
                    style = TaxilaneTheme.typography.dataSmall,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.testTag(InspectorPathTag),
                )
            }
            InlineConfirmIconAction(
                label = strings.copyPath,
                onClick = { scope.launch { clipboard.copyText(worktree.path) } },
                state = key(worktree.path) { rememberInlineConfirm() },
            )
        }
    }
}

internal const val InspectorPathTag = "inspector-path"
