package dev.taxilane.ui.worktree.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.InspectorSection
import dev.taxilane.ui.components.ProgressSize
import dev.taxilane.ui.components.Property
import dev.taxilane.ui.components.PropertyList
import dev.taxilane.ui.components.SecondaryButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.worktree.ProvisioningState

@Composable
fun ProvisioningSection(worktree: Worktree, state: ProvisioningState?, isProvisioning: Boolean, onProvision: () -> Unit) {
    val strings = LocalStrings.current
    val drift = (state as? ProvisioningState.Checked)?.drift.orEmpty()
    InspectorSection(
        id = InspectorSectionId.PROVISIONING,
        title = strings.provisioningTitle,
        state = provisioningSectionState(worktree, state, strings),
    ) {
        PropertyList(drift.map { Property(it.path, strings.provisionDriftState(it.state), isData = false) })
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SecondaryButton(onClick = onProvision, enabled = !isProvisioning) { Text(strings.provisionAction) }
            if (isProvisioning) InlineProgress(size = ProgressSize.Small)
        }
    }
}
