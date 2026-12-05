package dev.taxilane.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.taxilane.ui.components.rememberAppIconPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import dev.taxilane.BuildInfo
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.theme.TaxilaneTheme

internal const val RepositoryUrl = "https://github.com/CiroFeliu/Taxilane"
private val AboutWindowSize = DpSize(360.dp, 340.dp)
private val AboutIconSize = 72.dp

@Composable
fun AboutWindow(appearance: Appearance, onClose: () -> Unit) {
    DialogWindow(
        onCloseRequest = onClose,
        title = appearance.strings.aboutTitle,
        icon = rememberAppIconPainter(),
        resizable = false,
        state = rememberDialogState(size = AboutWindowSize),
    ) {
        AppearanceScope(appearance) {
            AboutContent(openUrl = ::openInBrowser)
        }
    }
}

@Composable
internal fun AboutContent(openUrl: (String) -> Unit) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically),
    ) {
        Image(rememberAppIconPainter(), contentDescription = null, modifier = Modifier.size(AboutIconSize))
        Text("Taxilane", style = MaterialTheme.typography.titleLarge)
        Text(
            strings.aboutTagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            strings.aboutVersion(BuildInfo.VERSION),
            style = TaxilaneTheme.typography.dataSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeutralTextButton(onClick = { openUrl(RepositoryUrl) }) { Text(strings.aboutRepositoryLink) }
    }
}
