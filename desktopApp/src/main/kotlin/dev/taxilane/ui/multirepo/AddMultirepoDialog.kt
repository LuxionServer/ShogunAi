package dev.taxilane.ui.multirepo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.taxilane.ui.LocalPathPicker
import dev.taxilane.ui.components.DialogSize
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.Field
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.SecondaryButton
import dev.taxilane.ui.components.SectionTitle
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.handPointer
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.theme.TaxilaneTheme
import kotlinx.coroutines.launch

private val AliasFieldWidth = 140.dp

@Composable
fun AddMultirepoDialog(
    state: AddMultirepoState,
    onDismiss: () -> Unit,
    onAdded: (String) -> Unit,
    pickFolder: suspend (String, String) -> String? = LocalPathPicker.current::pickDirectory,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    TaxilaneDialog(
        title = strings.addMultirepo,
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        dismissible = !state.isSaving,
        size = DialogSize.Large,
        dismiss = {
            if (state.isSaving) InlineProgress()
            NeutralTextButton(onClick = onDismiss, enabled = !state.isSaving) { Text(strings.cancel) }
        },
        confirm = { PrimaryButton(onClick = { state.confirm(onAdded) }, enabled = state.canConfirm) { Text(strings.addMultirepo) } },
        notices = state.error?.let { error -> { ErrorNotice(error = error, onDismiss = null) } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                state.folder ?: strings.multirepoFolderPlaceholder,
                style = TaxilaneTheme.typography.data,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(onClick = { scope.launch { pickFolder(state.folder.orEmpty(), strings.addMultirepo)?.let(state::choose) } }, enabled = !state.isSaving) {
                Text(strings.chooseFolder)
            }
        }
        AddMultirepoContent(state, pickFolder)
    }
}

@Composable
private fun AddMultirepoContent(state: AddMultirepoState, pickFolder: suspend (String, String) -> String?) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    if (state.folder == null) {
        Text(strings.addMultirepoExplanation, style = MaterialTheme.typography.bodyMedium, color = secondary)
        return
    }
    state.enclosingRepository?.let { repository ->
        Notice(kind = NoticeKind.ERROR, message = strings.multirepoInsideRepository(repository), onDismiss = null)
        return
    }
    if (state.isInspecting) {
        InlineProgress()
        return
    }
    state.existing?.let { existing ->
        SectionTitle(strings.existingDeclarationTitle)
        if (!existing.approved) Notice(kind = NoticeKind.WARNING, message = strings.multirepoNeedsReviewExplanation, onDismiss = null)
        MultirepoReviewDetails(existing)
    }
    SectionTitle(strings.multirepoRepositoriesTitle)
    if (state.candidates.isEmpty()) Text(strings.noRepositoriesFound, style = MaterialTheme.typography.bodyMedium, color = secondary)
    val problems = state.aliasProblems
    state.candidates.forEach { candidate ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Checkbox(
                checked = candidate.included,
                onCheckedChange = { state.setIncluded(candidate.path, it) },
                enabled = !state.isSaving,
                modifier = Modifier.handPointer(!state.isSaving).testTag("include-${candidate.name}"),
            )
            Field(
                value = candidate.alias,
                onValueChange = { state.setAlias(candidate.path, it) },
                textStyle = TaxilaneTheme.typography.data,
                enabled = candidate.included && !state.isSaving,
                isError = candidate.path in problems,
                label = strings.multirepoAliasLabel,
                modifier = Modifier.width(AliasFieldWidth),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    listOfNotNull(candidate.name, strings.alreadyAProject.takeIf { candidate.project != null }).joinToString(" · "),
                    style = TaxilaneTheme.typography.data,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = candidate.useProposedFolder,
                        onCheckedChange = { state.setUseProposedFolder(candidate.path, it) },
                        enabled = candidate.included && !state.isSaving,
                        modifier = Modifier.handPointer(candidate.included && !state.isSaving).testTag("proposed-${candidate.name}"),
                    )
                    Text(
                        strings.useWorktreesFolder(state.proposedFolder(candidate)),
                        style = TaxilaneTheme.typography.dataSmall,
                        color = secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                problems[candidate.path]?.let { problem ->
                    Text(
                        if (problem == AliasProblem.DUPLICATED) strings.multirepoAliasDuplicated else strings.multirepoAliasInvalid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
    NeutralTextButton(onClick = { scope.launch { pickFolder(state.folder.orEmpty(), strings.addRepositoryFromElsewhere)?.let(state::addFromElsewhere) } }) {
        Text(strings.addRepositoryFromElsewhere)
    }
    state.notRepository?.let { Text(strings.notARepository(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    SectionTitle(strings.detectedGroupsTitle)
    if (state.groups.isEmpty()) {
        Text(strings.noGroupsDetected, style = MaterialTheme.typography.bodyMedium, color = secondary)
    } else {
        state.groups.forEach { group ->
            Text("${group.branch} · ${group.aliases.joinToString(", ")}", style = TaxilaneTheme.typography.data)
        }
    }
}
