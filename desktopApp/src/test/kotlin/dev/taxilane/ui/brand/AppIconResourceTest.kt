package dev.taxilane.ui.brand

import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AppIconResourceTest {

    private fun assertIsMark(image: BufferedImage, style: MarkStyle) {
        val tile = assertNotNull(tileShape(style))
        val trunk = markTransform(style).transform(Point2D.Double(TaxilaneMark.TrunkX, 0.3), null)
        val insideTile = tile.x + tile.width * 0.92

        assertEquals(0, image.getRGB(1, 1) ushr 24)
        assertEquals(TaxilaneMark.asphalt.rgb, image.getRGB((insideTile * image.width).toInt(), image.height / 2))
        assertEquals(TaxilaneMark.yellow.rgb, image.getRGB((trunk.x * image.width).toInt(), (trunk.y * image.height).toInt()))
    }

    private fun largestIcoEntry(file: File): BufferedImage {
        val bytes = file.readBytes()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val entries = (0 until buffer.getShort(4).toInt()).map { 6 + 16 * it }
        val largest = entries.maxBy { buffer.getInt(it + 8) }
        return ImageIO.read(ByteArrayInputStream(bytes, buffer.getInt(largest + 12), buffer.getInt(largest + 8)))
    }

    @Test
    fun `the window icon resource is the Taxilane mark on its tile`() {
        assertIsMark(ImageIO.read(assertNotNull(javaClass.getResource("/icons/icon.png"))), MarkStyle.Tile)
    }

    @Test
    fun `the dock icon resource is the mark inset to Apple's icon grid`() {
        assertIsMark(ImageIO.read(assertNotNull(javaClass.getResource("/icons/dock.png"))), MarkStyle.MacTile)
    }

    @Test
    fun `the packaging icons are the Taxilane mark on its tile`() {
        assertIsMark(ImageIO.read(File("icons/icon.png")), MarkStyle.Tile)
        assertIsMark(largestIcoEntry(File("icons/icon.ico")), MarkStyle.Tile)
    }
}
