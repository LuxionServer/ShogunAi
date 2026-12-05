package dev.taxilane.ui.tray

import dev.taxilane.ui.brand.MarkStyle
import dev.taxilane.ui.brand.TaxilaneMark
import dev.taxilane.ui.brand.markTransform
import dev.taxilane.ui.isMacOs
import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrayIconsTest {

    private val trunkMiddle = Point2D.Double(TaxilaneMark.TrunkX, 0.3)

    private fun BufferedImage.opaqueColors(): Set<Int> = buildSet {
        for (x in 0 until width) for (y in 0 until height) {
            val argb = getRGB(x, y)
            if (argb ushr 24 == 0xFF) add(argb and 0xFFFFFF)
        }
    }

    private fun BufferedImage.trunkArgb(style: MarkStyle): Int {
        val mapped = markTransform(style).transform(trunkMiddle, null)
        return getRGB((mapped.x * width).toInt(), (mapped.y * height).toInt())
    }

    @Test
    fun `a dark macOS menu bar gets a white template mark`() {
        val image = trayIconImage(darkMenuBar = true, mac = true)

        assertEquals(44, image.width)
        assertEquals(setOf(0xFFFFFF), image.opaqueColors())
        assertEquals(0, image.getRGB(0, 0) ushr 24)
    }

    @Test
    fun `a light macOS menu bar gets a black template mark`() {
        val image = trayIconImage(darkMenuBar = false, mac = true)

        assertEquals(setOf(0), image.opaqueColors())
    }

    @Test
    fun `the icon follows the system the app runs on`() {
        assertEquals(if (isMacOs) 44 else 64, trayIconImage(darkMenuBar = false).width)
    }

    @Test
    fun `other systems get the colored mark with a yellow trunk on asphalt`() {
        val image = trayIconImage(darkMenuBar = true, mac = false)

        assertEquals(64, image.width)
        val colors = image.opaqueColors()
        assertTrue(TaxilaneMark.asphalt.rgb and 0xFFFFFF in colors)
        assertEquals(TaxilaneMark.yellow.rgb, image.trunkArgb(MarkStyle.Tile))
    }
}
