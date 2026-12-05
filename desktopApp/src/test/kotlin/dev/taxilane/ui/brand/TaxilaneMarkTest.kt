package dev.taxilane.ui.brand

import java.awt.Color
import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaxilaneMarkTest {

    private val trunkMiddle = Point2D.Double(TaxilaneMark.TrunkX, 0.3)

    private fun BufferedImage.opaqueColors(): Set<Int> = buildSet {
        for (x in 0 until width) for (y in 0 until height) {
            val argb = getRGB(x, y)
            if (argb ushr 24 == 0xFF) add(argb and 0xFFFFFF)
        }
    }

    private fun BufferedImage.argbAt(style: MarkStyle, point: Point2D): Int {
        val mapped = markTransform(style).transform(point, null)
        return getRGB((mapped.x * width).toInt(), (mapped.y * height).toInt())
    }

    private fun BufferedImage.argbAtUnit(x: Double, y: Double): Int = getRGB((x * width).toInt(), (y * height).toInt())

    @Test
    fun `a template draws the mark only in its color on transparency`() {
        val style = MarkStyle.Template(Color.WHITE)
        val image = drawMark(44, style)

        assertEquals(44, image.width)
        assertEquals(setOf(0xFFFFFF), image.opaqueColors())
        assertEquals(0xFFFFFFFF.toInt(), image.argbAt(style, trunkMiddle))
        assertEquals(0, image.argbAtUnit(0.9, 0.9) ushr 24)
    }

    @Test
    fun `a tile draws the yellow mark on asphalt with transparent corners`() {
        val image = drawMark(256, MarkStyle.Tile)

        assertEquals(0, image.argbAtUnit(0.005, 0.005) ushr 24)
        assertEquals(TaxilaneMark.asphalt.rgb, image.argbAtUnit(0.9, 0.9))
        assertEquals(TaxilaneMark.yellow.rgb, image.argbAt(MarkStyle.Tile, trunkMiddle))
        TaxilaneMark.stands.forEach { assertEquals(TaxilaneMark.yellow.rgb, image.argbAt(MarkStyle.Tile, it)) }
    }

    @Test
    fun `a macOS tile is inset to Apple's icon grid`() {
        val image = drawMark(1024, MarkStyle.MacTile)

        assertEquals(0, image.getRGB(95, 512) ushr 24)
        assertEquals(TaxilaneMark.asphalt.rgb, image.getRGB(105, 512))
        assertEquals(TaxilaneMark.asphalt.rgb, image.getRGB(918, 512))
        assertEquals(0, image.getRGB(929, 512) ushr 24)
        assertEquals(TaxilaneMark.yellow.rgb, image.argbAt(MarkStyle.MacTile, trunkMiddle))
        TaxilaneMark.stands.forEach { assertEquals(TaxilaneMark.yellow.rgb, image.argbAt(MarkStyle.MacTile, it)) }
    }

    @Test
    fun `the mark is a trunk, one shape per branch and one per stand`() {
        val shapes = markShapes()

        assertEquals(1 + 2 * TaxilaneMark.stands.size, shapes.size)
        assertTrue(shapes.first().contains(trunkMiddle))
    }

    @Test
    fun `only templates have no tile`() {
        assertEquals(null, tileShape(MarkStyle.Template(Color.BLACK)))
        assertTrue(tileShape(MarkStyle.Tile)!!.width > tileShape(MarkStyle.MacTile)!!.width)
    }
}
