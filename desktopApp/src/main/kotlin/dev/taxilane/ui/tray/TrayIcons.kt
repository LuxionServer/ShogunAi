package dev.taxilane.ui.tray

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.taxilane.ui.brand.MarkStyle
import dev.taxilane.ui.brand.drawMark
import dev.taxilane.ui.isMacOs
import dev.taxilane.ui.theme.rememberSystemInDarkTheme
import java.awt.Color
import java.awt.image.BufferedImage

private const val MacMenuBarIconSize = 44
private const val ColoredIconSize = 64

@Composable
fun rememberTrayIconPainter(): Painter {
    val systemDark by rememberSystemInDarkTheme()
    val dark = isMacOs && systemDark
    return remember(dark) { BitmapPainter(trayIconImage(dark).toComposeImageBitmap()) }
}

fun trayIconImage(darkMenuBar: Boolean, mac: Boolean = isMacOs): BufferedImage =
    if (mac) {
        drawMark(MacMenuBarIconSize, MarkStyle.Template(if (darkMenuBar) Color.WHITE else Color.BLACK))
    } else {
        drawMark(ColoredIconSize, MarkStyle.Tile)
    }
