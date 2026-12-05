package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.taxilane.ui.actions.ActionEntry
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.GroupCatalog
import dev.taxilane.ui.actions.toMenu
import dev.taxilane.ui.components.ActionSlot
import dev.taxilane.ui.components.AgentIndicator
import dev.taxilane.ui.components.AgentIndicatorModel
import dev.taxilane.ui.components.DataCell
import dev.taxilane.ui.components.DataRow
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.MenuEntry
import dev.taxilane.ui.components.MoreMenuButton
import dev.taxilane.ui.components.ProgressSize
import dev.taxilane.ui.components.WithTooltip
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.theme.TaxilaneTheme

internal const val ActiveChangeTag = "active-change-row"
internal const val ActiveChangeDetailTag = "active-change-detail"

fun changeRowMenu(
    catalog: GroupCatalog,
    strings: Strings,
    onAction: (ActionId) -> Unit,
    onShowInMultirepo: () -> Unit,
): List<MenuEntry> {
    val actions = listOfNotNull(catalog.primary?.let { ActionEntry.Run(it) }) + catalog.overflowEntries(strings)
    return actions.toMenu(strings) { spec, _ -> onAction(spec.id) } + MenuEntry.Separator + MenuEntry.Item(strings.showInMultirepo, onShowInMultirepo)
}

fun changeDetail(group: ChangeGroup): String = listOf(group.branch, group.aliases.joinToString(", ")).joinToString(" · ")

@Composable
internal fun ActiveChangeRow(
    group: ChangeGroup,
    expanded: Boolean,
    agent: AgentIndicatorModel?,
    menu: () -> List<MenuEntry>,
    isBusy: Boolean,
    compact: Boolean,
    showExecution: Boolean,
    onToggle: () -> Unit,
) {
    val strings = LocalStrings.current
    WorktreeContextMenu(entries = menu) {
        DataRow(
            modifier = Modifier.testTag(ActiveChangeTag),
            cells = listOfNotNull(
                DataCell(BadgeColumn) { StateBadgeCell(StateBadge(group.state, group.state.label(strings))) },
                if (showExecution) DataCell(ExecutionColumn) { compact -> agent?.let { AgentIndicator(it, compact = compact) } } else null,
                DataCell(NameColumn) { ChangeNameCell(group, expanded) },
                DataCell(GitColumn) {},
                DataCell(TimeColumn) { if (isBusy) InlineProgress(size = ProgressSize.Small) },
            ),
            compact = compact,
            onSelect = onToggle,
            actions = ActionSlot(width = RowActionSlotSize, alwaysVisible = true) {
                MoreMenuButton(label = strings.moreActions, entries = menu())
            },
        )
    }
}

@Composable
private fun ChangeNameCell(group: ChangeGroup, expanded: Boolean) {
    val strings = LocalStrings.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        CellLine {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                contentDescription = if (expanded) strings.collapse else strings.expand,
                tint = secondary,
                modifier = Modifier.size(ChevronSize),
            )
            Text(
                group.title,
                style = TaxilaneTheme.typography.data,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CellLine {
            val detail = changeDetail(group)
            WithTooltip(label = detail) {
                Text(
                    detail,
                    style = TaxilaneTheme.typography.dataSmall,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(ActiveChangeDetailTag),
                )
            }
        }
    }
}

private val ChevronSize = 16.dp
