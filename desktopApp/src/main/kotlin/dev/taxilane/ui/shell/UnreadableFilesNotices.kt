package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.Spacing

@Composable
fun UnreadableFilesNotices(viewModel: ShellViewModel, modifier: Modifier = Modifier) {
    if (viewModel.unreadableFiles.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        viewModel.unreadableFiles.forEach { problem ->
            ErrorNotice(error = problem, onDismiss = viewModel::dismissUnreadableFiles)
        }
    }
}
