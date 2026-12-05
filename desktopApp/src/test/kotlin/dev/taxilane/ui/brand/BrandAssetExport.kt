package dev.taxilane.ui.brand

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

private const val AppIconSize = 512
private const val DockIconSize = 1024
private const val LogoSize = 256
private const val FaviconSize = 64
private val IcoSizes = listOf(16, 24, 32, 48, 64, 128, 256)
private val IconsetSizes = listOf(16, 32, 128, 256, 512)

fun main(args: Array<String>) {
    val (repository, iconset) = args.map(::File)
    exportBrandAssets(repository, iconset)
}

fun exportBrandAssets(repository: File, iconset: File) {
    val icons = repository.resolve("desktopApp/icons")
    val appIcon = drawMark(AppIconSize, MarkStyle.Tile)
    writePng(appIcon, icons.resolve("icon.png"))
    writePng(appIcon, repository.resolve("desktopApp/src/main/resources/icons/icon.png"))
    writePng(drawMark(DockIconSize, MarkStyle.MacTile), repository.resolve("desktopApp/src/main/resources/icons/dock.png"))
    icons.resolve("icon.ico").writeBytes(icoBytes(IcoSizes.map { drawMark(it, MarkStyle.Tile) }))
    iconset.deleteRecursively()
    IconsetSizes.forEach { size ->
        writePng(drawMark(size, MarkStyle.MacTile), iconset.resolve("icon_${size}x$size.png"))
        writePng(drawMark(size * 2, MarkStyle.MacTile), iconset.resolve("icon_${size}x$size@2x.png"))
    }
    val assets = repository.resolve("docs/assets")
    assets.mkdirs()
    assets.resolve("logo.svg").writeText(markSvg(MarkStyle.Tile, LogoSize))
    writePng(drawMark(LogoSize, MarkStyle.Tile), assets.resolve("logo.png"))
    writePng(drawMark(FaviconSize, MarkStyle.Tile), assets.resolve("favicon.png"))
}

private fun writePng(image: BufferedImage, file: File) {
    file.parentFile.mkdirs()
    ImageIO.write(image, "png", file)
}
