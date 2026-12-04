package app.luxion.shogunai.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import app.luxion.shogunai.ui.i18n.LocalStrings

internal const val AndroidCliMetricsTag = "android-cli-metrics"

@Composable
internal fun AndroidCliChoice(android: AndroidCliPreferences) {
    val strings = LocalStrings.current
    Text(strings.androidCliLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    android.installation?.let { installation ->
        val location = installation.location
        Text(
            if (location == null) strings.androidCliNotInstalled else strings.androidCliFound(installation.version, location),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = android.metricsAllowed, role = Role.Checkbox, onValueChange = android::changeMetrics)
            .testTag(AndroidCliMetricsTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = android.metricsAllowed, onCheckedChange = null)
        Text(strings.androidCliMetrics, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    Text(strings.androidCliMetricsHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
