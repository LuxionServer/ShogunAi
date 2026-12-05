package dev.taxilane.ui.multirepo

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.taxilane.domain.io.ApprovalDecision
import dev.taxilane.domain.model.BranchType
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.usecase.GroupRepositoryOutcome
import dev.taxilane.domain.usecase.GroupRepositoryResult
import dev.taxilane.ui.components.DialogSize
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.Field
import dev.taxilane.ui.components.FieldLabel
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.SegmentedSelector
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.handPointer
import dev.taxilane.ui.components.onEnterKey
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.i18n.describe
import dev.taxilane.ui.theme.TaxilaneTheme
import dev.taxilane.ui.worktree.DialogRepositoryApproval
import dev.taxilane.ui.worktree.RepositoryApprovalStep
import dev.taxilane.ui.worktree.podsNotice

@Composable
fun NewChangeDialog(
    change: NewChange,
    approval: DialogRepositoryApproval,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val busy = change.isCreating
    val done = change.results != null
    val approvalRequest = approval.pending
    TaxilaneDialog(
        title = strings.newChange,
        onDismissRequest = onDismiss,
        dismissible = !busy,
        size = DialogSize.Medium,
        dismiss = {
            if (busy) InlineProgress()
            if (approvalRequest != null) {
                NeutralTextButton(onClick = { approval.resolve(ApprovalDecision.SKIP) }) { Text(strings.skipCommands) }
            } else {
                NeutralTextButton(onClick = onDismiss, enabled = !busy) { Text(if (done) strings.close else strings.cancel) }
            }
        },
        confirm = {
            if (approvalRequest != null) {
                PrimaryButton(onClick = { approval.resolve(ApprovalDecision.APPROVE) }) { Text(strings.runAndRemember) }
            } else if (!done) {
                PrimaryButton(onClick = onConfirm, enabled = change.canConfirm) { Text(strings.createChange) }
            }
        },
    ) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        val isInvalid = change.taskId.isNotBlank() && !change.isTaskIdValid
        Field(
            value = change.taskId,
            onValueChange = change::updateTaskId,
            label = strings.taskIdLabel,
            help = strings.taskIdHint,
            error = strings.invalidTaskId.takeIf { isInvalid },
            textStyle = TaxilaneTheme.typography.data,
            enabled = !busy && !done,
            modifier = Modifier.fillMaxWidth(),
            inputModifier = Modifier
                .focusRequester(focusRequester)
                .onEnterKey(enabled = change.canConfirm, action = onConfirm),
        )
        SegmentedSelector(
            options = BranchType.entries,
            selected = change.branchType,
            onSelect = { change.branchType = it },
            label = { it.prefix },
            enabled = !busy && !done,
        )
        FieldLabel(strings.newChangeRepositories)
        change.aliases.forEach { alias ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = alias in change.selected,
                    onCheckedChange = { change.toggle(alias) },
                    enabled = !busy && !done,
                    modifier = Modifier.handPointer(!busy && !done),
                )
                Text(alias, style = TaxilaneTheme.typography.data)
                change.results?.firstOrNull { it.alias == alias }?.let { result ->
                    Text(
                        result.label(strings),
                        style = TaxilaneTheme.typography.dataSmall,
                        color = if (result.outcome == GroupRepositoryOutcome.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                change.openings?.get(alias)?.let { opening ->
                    Text(
                        opening.label(strings),
                        style = TaxilaneTheme.typography.dataSmall,
                        color = if (opening.isFailure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = change.fetchFirst,
                onCheckedChange = { change.fetchFirst = it },
                enabled = !busy && !done,
                modifier = Modifier.handPointer(!busy && !done),
            )
            Text(strings.fetchFirstLabel)
        }
        if (change.runners.isNotEmpty()) {
            FieldLabel(strings.openNewChangeIn)
            SegmentedSelector(
                options = change.runners,
                selected = change.runner,
                onSelect = { change.runner = it },
                label = { it.label(strings) },
                enabled = !busy && !done,
            )
        }
        if (approvalRequest != null) RepositoryApprovalStep(approvalRequest, approval)
        change.error?.let { ErrorNotice(error = it, onDismiss = null) }
    }
}

internal fun GroupRepositoryResult.label(strings: Strings): String = when (outcome) {
    GroupRepositoryOutcome.CREATED -> listOfNotNull(strings.groupRepositoryCreated, strings.podsNotice(pods)).joinToString(" · ")
    GroupRepositoryOutcome.EXISTING -> strings.groupRepositoryExisting
    GroupRepositoryOutcome.FAILED -> strings.groupRepositoryFailed(error?.let { strings.describe(it).summary }.orEmpty())
    GroupRepositoryOutcome.SKIPPED -> strings.groupRepositorySkipped(blockedBy)
}

fun Strings.multirepoNoticeMessage(notice: MultirepoNotice): String = when (notice) {
    is MultirepoNotice.AddedToGroup -> repositoryAddedToGroup(notice.alias, notice.title)
    is MultirepoNotice.ChangeCreated -> changeCreated(notice.title, notice.aliases)
    is MultirepoNotice.AgentOpened -> when (notice.runner) {
        RunnerId.HERDR -> when (notice.outcome) {
            RunnerOutcome.OPENED -> multirepoAgentOpened
            RunnerOutcome.STARTED_AGENT -> multirepoAgentStarted
            RunnerOutcome.FOCUSED -> multirepoAgentFocused
        }
        RunnerId.ORCA -> when (notice.outcome) {
            RunnerOutcome.OPENED, RunnerOutcome.STARTED_AGENT -> multirepoAgentStartedInOrca
            RunnerOutcome.FOCUSED -> multirepoAgentFocusedInOrca
        }
    }
    is MultirepoNotice.GroupOpenedInOrca -> groupOpenedInOrca(
        notice.title,
        notice.outcomes.filter { it.second != RunnerOutcome.FOCUSED }.map { it.first },
        notice.outcomes.filter { it.second == RunnerOutcome.FOCUSED }.map { it.first },
    )
    is MultirepoNotice.Failed -> describe(notice.error).summary
}

private fun Result<RunnerOpening>.label(strings: Strings): String = fold(
    onSuccess = { opening ->
        when (opening.outcome) {
            RunnerOutcome.OPENED -> strings.runnerOpened
            RunnerOutcome.STARTED_AGENT -> strings.runnerAgentStarted
            RunnerOutcome.FOCUSED -> strings.runnerAgentFocused
        }
    },
    onFailure = { strings.runnerOpenFailed(strings.describe(it).summary) },
)

private fun RunnerId?.label(strings: Strings): String = if (this == null) strings.dontOpen else displayName
