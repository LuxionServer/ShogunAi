package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import kotlinx.coroutines.launch

@Composable
fun LegacyLeftoversNotice(state: LegacyLeftoversState, modifier: Modifier = Modifier) {
    LaunchedEffect(state) { state.start() }
    if (!state.visible) return
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val report = state.report
    if (report != null && report.remaining.isEmpty() && report.failed.isEmpty()) {
        Notice(NoticeKind.SUCCESS, strings.leftoversComplete, onDismiss = state::dismissReport, modifier = modifier, details = { CommitLine(report, strings) })
        return
    }
    Notice(
        kind = NoticeKind.WARNING,
        message = strings.leftoversNotice,
        onDismiss = null,
        modifier = modifier,
        details = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                state.failures.forEach { Text(strings.leftoverFailed(it.leftover, it.reason), style = MaterialTheme.typography.bodySmall) }
                state.leftovers.forEach { Text(strings.leftover(it), style = MaterialTheme.typography.bodySmall) }
                report?.let { CommitLine(it, strings) }
                PrimaryButton(onClick = state::requestMigration, enabled = !state.migrating && state.leftovers.isNotEmpty()) {
                    Text(if (state.migrating) strings.leftoversMigrating else strings.leftoversMigrate)
                }
            }
        },
    )
    if (state.confirming) {
        TaxilaneDialog(
            title = strings.leftoversConfirmTitle,
            onDismissRequest = state::cancel,
            confirm = { PrimaryButton(onClick = { scope.launch { state.migrate() } }) { Text(strings.leftoversMigrate) } },
            dismiss = { NeutralTextButton(onClick = state::cancel) { Text(strings.leftoversCancel) } },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(strings.leftoversConfirmIntro, style = MaterialTheme.typography.bodyMedium)
                state.leftovers.forEach { Text(strings.leftover(it), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun CommitLine(report: LegacyMigrationReport, strings: Strings) {
    if (report.renamedFiles.isNotEmpty()) Text(strings.leftoversCommit(report.renamedFiles), style = MaterialTheme.typography.bodySmall)
}
