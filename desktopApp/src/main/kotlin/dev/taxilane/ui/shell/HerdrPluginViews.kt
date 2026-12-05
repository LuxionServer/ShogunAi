package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.launch

@Composable
fun HerdrPluginPart(settings: HerdrPluginSettings) {
    val status = settings.status ?: return
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.padding(top = Spacing.sm)) {
        Text(strings.herdrPluginLabel, style = MaterialTheme.typography.labelLarge)
        Text(strings.herdrPluginStatus(status.state), style = MaterialTheme.typography.bodyMedium)
        status.error?.let { Text(strings.herdrPluginWarning(it), style = MaterialTheme.typography.bodySmall) }
        if (status.state == HerdrPluginState.BROKEN) {
            Text(strings.herdrPluginBrokenHint, style = MaterialTheme.typography.bodySmall)
        }
        status.plugin?.warnings.orEmpty().forEach { Text(strings.herdrPluginWarning(it), style = MaterialTheme.typography.bodySmall) }
        settings.error?.let { ErrorNotice(error = it, onDismiss = settings::dismissError) }
        settings.action?.let { action ->
            val label = if (action == HerdrPluginState.BROKEN) strings.herdrPluginReinstall else strings.herdrPluginInstall
            PrimaryButton(onClick = settings::request, enabled = !settings.running) { Text(label) }
        }
    }
    settings.pending?.let { steps -> HerdrPluginConfirmDialog(status.state, steps, settings, onConfirm = { scope.launch { settings.confirm() } }) }
}

@Composable
private fun HerdrPluginConfirmDialog(
    state: HerdrPluginState,
    steps: List<HerdrPluginStep>,
    settings: HerdrPluginSettings,
    onConfirm: () -> Unit,
) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.herdrPluginDialogTitle(state),
        onDismissRequest = settings::cancel,
        confirm = { PrimaryButton(onClick = onConfirm) { Text(strings.herdrPluginRun) } },
        dismiss = { NeutralTextButton(onClick = settings::cancel) { Text(strings.claudeHooksCancel) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(strings.herdrPluginDialogIntro, style = MaterialTheme.typography.bodyMedium)
            steps.forEach { step ->
                Text((listOf("herdr") + step.arguments).joinToString(" "), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
