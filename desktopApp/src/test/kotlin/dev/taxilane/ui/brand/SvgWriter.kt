package dev.taxilane.ui.brand

import java.awt.Color
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.PathIterator
import java.util.Locale

fun markSvg(style: MarkStyle, size: Int): String {
    val scale = AffineTransform.getScaleInstance(size.toDouble(), size.toDouble())
    val markPlacement = AffineTransform(scale).apply { concatenate(markTransform(style)) }
    val tile = tileShape(style)?.let { listOf(svgPath(it, scale, TaxilaneMark.asphalt)) }.orEmpty()
    val mark = markShapes().map { svgPath(it, markPlacement, markColor(style)) }
    return buildString {
        appendLine("""<svg xmlns="http://www.w3.org/2000/svg" width="$size" height="$size" viewBox="0 0 $size $size">""")
        (tile + mark).forEach { appendLine("  $it") }
        appendLine("</svg>")
    }
}

private fun svgPath(shape: Shape, transform: AffineTransform, color: Color): String {
    val iterator = shape.getPathIterator(transform)
    val rule = if (iterator.windingRule == PathIterator.WIND_EVEN_ODD) "evenodd" else "nonzero"
    val data = buildList {
        val coordinates = DoubleArray(6)
        while (!iterator.isDone) {
            add(segment(iterator.currentSegment(coordinates), coordinates))
            iterator.next()
        }
    }.joinToString(" ")
    return """<path fill="${hex(color)}" fill-rule="$rule" d="$data"/>"""
}

private fun segment(type: Int, coordinates: DoubleArray): String = when (type) {
    PathIterator.SEG_MOVETO -> "M${points(coordinates, 1)}"
    PathIterator.SEG_LINETO -> "L${points(coordinates, 1)}"
    PathIterator.SEG_QUADTO -> "Q${points(coordinates, 2)}"
    PathIterator.SEG_CUBICTO -> "C${points(coordinates, 3)}"
    else -> "Z"
}

private fun points(coordinates: DoubleArray, count: Int): String =
    (0 until count * 2).joinToString(" ") { String.format(Locale.ROOT, "%.2f", coordinates[it]) }

private fun hex(color: Color): String = String.format(Locale.ROOT, "#%06X", color.rgb and 0xFFFFFF)
