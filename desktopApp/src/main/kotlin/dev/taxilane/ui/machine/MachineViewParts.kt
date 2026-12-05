package dev.taxilane.ui.machine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.usecase.ProjectOwner
import dev.taxilane.ui.components.ColumnSpec
import dev.taxilane.ui.components.DataCell
import dev.taxilane.ui.components.DataHeader
import dev.taxilane.ui.components.DataRow
import dev.taxilane.ui.components.GroupedNotice
import dev.taxilane.ui.components.RowLines
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.DangerButton
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.LocalErrorFixActions
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.StatusChip
import dev.taxilane.ui.components.ViewTitle
import dev.taxilane.ui.theme.Status
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.interactive
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.theme.TaxilaneTheme

val MachineActionColumnWidth: Dp = 96.dp
val MachineOwnerColumnWidth: Dp = 220.dp
val MachineStateColumnWidth: Dp = 110.dp

@Composable
fun MachineViewFrame(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        ViewTitle(title)
        content()
    }
}

@Composable
fun <T> MachineLoadContent(state: MachineLoad<T>, unavailable: @Composable () -> Unit, loaded: @Composable (T) -> Unit) {
    when (state) {
        MachineLoad.Loading -> InlineProgress()
        MachineLoad.Unavailable -> unavailable()
        is MachineLoad.Loaded -> loaded(state.value)
    }
}

@Composable
fun PoolUsageSection(machine: MachineResources, resource: MachineResource) {
    val strings = LocalStrings.current
    val usage = machine.poolOf(resource)
    if (usage != null) {
        val buildsHolding = buildsHoldingPool(usage)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MachineDataText(strings.poolUsage(usage.inUse, usage.effectiveLimit))
                MachineStateText(" · " + strings.profileName(machine.profile))
            }
            when {
                buildsHolding != null -> StatusChip(Status.INFO, strings.overLimitBuildsRunningChip)
                usage.isOverLimit -> StatusChip(Status.WARNING, strings.overLimitChip)
            }
            LocalErrorFixActions.current?.let { actions ->
                NeutralTextButton(onClick = actions.openPreferences) {
                    Text(strings.changeInPreferences)
                }
            }
        }
        buildsHolding?.let { MachineSecondaryText(strings.overLimitNothingIdle(it.busy, it.unknown)) }
    }
    poolNoticeBanner(machine.noticesOf(resource), strings)?.let { banner ->
        GroupedNotice(
            kind = NoticeKind.INFO,
            summary = banner.summary,
            details = banner.details,
            onDismiss = { machine.dismissNotices(resource) },
        )
    }
}

@Composable
fun MachineErrorNotice(error: Throwable?, onDismiss: () -> Unit, onRetry: (() -> Unit)? = null) {
    if (error == null) return
    ErrorNotice(error = error, onDismiss = onDismiss, onRetry = onRetry)
}

@Composable
fun MachineSecondaryText(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
fun MachineDataText(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = TaxilaneTheme.typography.dataSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun DeviceLabelText(label: DeviceLabel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        label.note?.let { MachineStateText(it) }
        if (label.note != null && label.data != null) MachineStateText(" · ")
        label.data?.let { MachineDataText(it) }
    }
}

@Composable
fun MachineStateText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

val MachineMainColumn = ColumnSpec()
val MachineOwnerColumn = ColumnSpec(width = MachineOwnerColumnWidth)
val MachineStateColumn = ColumnSpec(width = MachineStateColumnWidth)
val MachineActionColumn = ColumnSpec(width = MachineActionColumnWidth)
val MachineSizeColumn = ColumnSpec(width = 80.dp)
val MachineDaemonStateColumn = ColumnSpec(width = 170.dp)

fun machineCell(spec: ColumnSpec, content: @Composable () -> Unit): DataCell = DataCell(spec) { content() }

fun machineActionCell(content: @Composable () -> Unit): DataCell = DataCell(MachineActionColumn) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
fun MachineRow(vararg cells: DataCell) {
    DataRow(cells = cells.toList(), lines = RowLines.ONE)
}

@Composable
fun MachineColumnHeader() {
    val strings = LocalStrings.current
    DataHeader(
        listOf(
            MachineMainColumn to strings.machineColumnDevice,
            MachineOwnerColumn to strings.machineColumnWorktree,
            MachineStateColumn to strings.machineColumnState,
            MachineActionColumn to "",
        ),
    )
}

@Composable
fun OwnerCell(
    owner: ProjectOwner?,
    projectName: (String) -> String,
    onOpenWorktree: (projectId: String, path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    if (owner == null) {
        MachineStateText(strings.ownerUnknown, modifier.testTag("owner-unknown"))
        return
    }
    val label = owner.label(strings, projectName)
    if (owner is ProjectOwner.Owned) {
        Text(
            label,
            style = TaxilaneTheme.typography.dataSmall,
            color = TaxilaneTheme.colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.interactive { onOpenWorktree(owner.projectId, owner.worktreePath) },
        )
    } else {
        MachineDataText(label, modifier)
    }
}

@Composable
fun MachineBusy(isBusy: Boolean) {
    if (isBusy) InlineProgress()
}

@Composable
fun ConfirmDeleteOrphansDialog(message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.confirmDeleteOrphansTitle,
        onDismissRequest = onDismiss,
        confirm = { DangerButton(onClick = onConfirm) { Text(strings.deleteOrphans) } },
        dismiss = { NeutralTextButton(onClick = onDismiss) { Text(strings.cancel) } },
    ) {
        Text(message)
    }
}
