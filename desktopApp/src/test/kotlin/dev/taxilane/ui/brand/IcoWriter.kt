package dev.taxilane.ui.brand

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

private const val HeaderBytes = 6
private const val EntryBytes = 16
private const val LargestByteSize = 256

fun icoBytes(images: List<BufferedImage>): ByteArray {
    val payloads = images.map { image -> ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray() }
    val directoryEnd = HeaderBytes + EntryBytes * images.size
    val buffer = ByteBuffer.allocate(directoryEnd + payloads.sumOf { it.size }).order(ByteOrder.LITTLE_ENDIAN)
    buffer.putShort(0).putShort(1).putShort(images.size.toShort())
    var offset = directoryEnd
    images.zip(payloads).forEach { (image, payload) ->
        buffer.put(sizeByte(image.width)).put(sizeByte(image.height)).put(0).put(0)
        buffer.putShort(1).putShort(32).putInt(payload.size).putInt(offset)
        offset += payload.size
    }
    payloads.forEach(buffer::put)
    return buffer.array()
}

private fun sizeByte(pixels: Int): Byte = (if (pixels >= LargestByteSize) 0 else pixels).toByte()
