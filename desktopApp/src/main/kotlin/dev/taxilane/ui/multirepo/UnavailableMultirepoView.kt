package dev.taxilane.ui.multirepo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.UnavailableMultirepo
import dev.taxilane.ui.components.DangerButton
import dev.taxilane.ui.components.EmptyState
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.StateAction
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings

fun Strings.unavailabilityOf(folder: String, reason: MultirepoUnavailability): String = when (reason) {
    MultirepoUnavailability.FolderUnreachable -> multirepoFolderUnreachable(folder)
    MultirepoUnavailability.DeclarationMissing -> multirepoDeclarationMissing(folder)
    is MultirepoUnavailability.InvalidDeclaration -> multirepoDeclarationInvalid(reason.detail)
}

@Composable
fun UnavailableMultirepoView(multirepo: UnavailableMultirepo, onTryAgain: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    EmptyState(
        icon = Icons.Default.FolderOff,
        title = "${multirepo.name} · ${strings.multirepoUnavailable}",
        message = strings.unavailabilityOf(multirepo.folder, multirepo.reason),
        action = StateAction(strings.tryAgain, onTryAgain),
        link = StateAction(strings.remove, onRemove),
        modifier = modifier.testTag("unavailable-multirepo"),
    )
}

@Composable
fun RemoveMultirepoDialog(multirepo: UnavailableMultirepo, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.removeMultirepoTitle,
        onDismissRequest = onDismiss,
        confirm = { DangerButton(onClick = onConfirm) { Text(strings.remove) } },
        dismiss = { NeutralTextButton(onClick = onDismiss) { Text(strings.cancel) } },
    ) {
        Text(strings.removeMultirepoMessage(multirepo.name))
    }
}
