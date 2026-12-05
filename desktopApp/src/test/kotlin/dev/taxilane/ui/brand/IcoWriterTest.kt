package dev.taxilane.ui.brand

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

class IcoWriterTest {

    @Test
    fun `an ico holds one PNG entry per image behind its directory`() {
        val sizes = listOf(16, 32, 256)
        val bytes = icoBytes(sizes.map { drawMark(it, MarkStyle.Tile) })
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals(0, buffer.getShort(0).toInt())
        assertEquals(1, buffer.getShort(2).toInt())
        assertEquals(sizes.size, buffer.getShort(4).toInt())
        var expectedOffset = 6 + 16 * sizes.size
        sizes.forEachIndexed { index, size ->
            val entry = 6 + 16 * index
            assertEquals(size % 256, buffer.get(entry).toInt() and 0xFF)
            assertEquals(size % 256, buffer.get(entry + 1).toInt() and 0xFF)
            assertEquals(1, buffer.getShort(entry + 4).toInt())
            assertEquals(32, buffer.getShort(entry + 6).toInt())
            val length = buffer.getInt(entry + 8)
            val offset = buffer.getInt(entry + 12)
            assertEquals(expectedOffset, offset)
            val image = ImageIO.read(ByteArrayInputStream(bytes, offset, length))
            assertEquals(size, image.width)
            assertEquals(size, image.height)
            expectedOffset += length
        }
        assertEquals(bytes.size, expectedOffset)
    }
}
