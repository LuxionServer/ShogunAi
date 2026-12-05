package dev.taxilane.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import dev.taxilane.ui.theme.TaxilaneTheme

@Composable
fun ViewTitle(text: String, modifier: Modifier = Modifier) {
    HeadingText(text, TaxilaneTheme.typography.viewTitle, modifier)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    HeadingText(text, TaxilaneTheme.typography.sectionTitle, modifier, maxLines = Int.MAX_VALUE)
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    HeadingText(text, TaxilaneTheme.typography.sectionTitle, modifier, color = color)
}

@Composable
private fun HeadingText(text: String, style: TextStyle, modifier: Modifier, maxLines: Int = 1, color: Color = Color.Unspecified) {
    Text(
        text,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}
