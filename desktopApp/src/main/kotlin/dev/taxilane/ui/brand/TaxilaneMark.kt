package dev.taxilane.ui.brand

import androidx.compose.ui.graphics.toArgb
import dev.taxilane.ui.theme.BrandYellow
import dev.taxilane.ui.theme.Neutral11
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

sealed interface MarkStyle {
    data class Template(val color: Color) : MarkStyle

    data object Tile : MarkStyle

    data object MacTile : MarkStyle
}

object TaxilaneMark {
    const val StrokeWidth = 0.1
    const val StandDiameter = 0.19
    const val TrunkX = 0.25
    val trunkTop: Point2D = Point2D.Double(TrunkX, 0.12)
    val trunkBottom: Point2D = Point2D.Double(TrunkX, 0.88)
    val branchStartHeights = listOf(0.8, 0.54)
    val stands: List<Point2D> = listOf(Point2D.Double(0.75, 0.5), Point2D.Double(0.61, 0.22))
    val asphalt = Color(Neutral11.toArgb())
    val yellow = Color(BrandYellow.toArgb())
}

private const val TileMargin = 0.03
private const val MacTileInset = 100.0 / 1024
private const val CornerArcRatio = 0.45
private const val MarkScaleInTile = 0.8

fun markShapes(): List<Shape> {
    val stroke = BasicStroke(TaxilaneMark.StrokeWidth.toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    val trunk = stroke.createStrokedShape(Line2D.Double(TaxilaneMark.trunkTop, TaxilaneMark.trunkBottom))
    val branches = TaxilaneMark.branchStartHeights.zip(TaxilaneMark.stands) { startY, stand ->
        stroke.createStrokedShape(branch(startY, stand))
    }
    val radius = TaxilaneMark.StandDiameter / 2
    val stands = TaxilaneMark.stands.map { Ellipse2D.Double(it.x - radius, it.y - radius, TaxilaneMark.StandDiameter, TaxilaneMark.StandDiameter) }
    return listOf(trunk) + branches + stands
}

private fun branch(startY: Double, stand: Point2D) = Path2D.Double().apply {
    val rise = startY - stand.y
    val run = stand.x - TaxilaneMark.TrunkX
    moveTo(TaxilaneMark.TrunkX, startY)
    curveTo(TaxilaneMark.TrunkX, startY - rise * 0.6, stand.x - run * 0.6, stand.y, stand.x, stand.y)
}

fun tileShape(style: MarkStyle): RoundRectangle2D? = when (style) {
    is MarkStyle.Template -> null
    MarkStyle.Tile -> squircle(TileMargin)
    MarkStyle.MacTile -> squircle(MacTileInset)
}

private fun squircle(inset: Double): RoundRectangle2D {
    val side = 1 - 2 * inset
    return RoundRectangle2D.Double(inset, inset, side, side, side * CornerArcRatio, side * CornerArcRatio)
}

fun markTransform(style: MarkStyle): AffineTransform {
    val tile = tileShape(style) ?: return AffineTransform()
    return AffineTransform().apply {
        translate(tile.centerX, tile.centerY)
        scale(tile.width * MarkScaleInTile, tile.height * MarkScaleInTile)
        translate(-0.5, -0.5)
    }
}

fun markColor(style: MarkStyle): Color = if (style is MarkStyle.Template) style.color else TaxilaneMark.yellow

fun drawMark(size: Int, style: MarkStyle): BufferedImage {
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
    graphics.scale(size.toDouble(), size.toDouble())
    tileShape(style)?.let {
        graphics.color = TaxilaneMark.asphalt
        graphics.fill(it)
    }
    graphics.color = markColor(style)
    graphics.transform(markTransform(style))
    markShapes().forEach(graphics::fill)
    graphics.dispose()
    return image
}
