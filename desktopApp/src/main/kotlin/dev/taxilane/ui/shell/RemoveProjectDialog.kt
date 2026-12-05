package dev.taxilane.ui.shell

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.taxilane.domain.model.Project
import dev.taxilane.ui.components.DangerButton
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.i18n.LocalStrings

@Composable
internal fun RemoveProjectDialog(project: Project, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.removeProjectTitle,
        onDismissRequest = onDismiss,
        confirm = { DangerButton(onClick = onConfirm) { Text(strings.remove) } },
        dismiss = { NeutralTextButton(onClick = onDismiss) { Text(strings.cancel) } },
    ) {
        Text(strings.removeProjectMessage(project.name))
    }
}
