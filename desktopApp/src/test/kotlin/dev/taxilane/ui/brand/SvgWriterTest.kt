package dev.taxilane.ui.brand

import org.w3c.dom.Element
import java.awt.Color
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SvgWriterTest {

    private fun paths(svg: String): List<Element> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(svg.toByteArray()))
        assertEquals("svg", document.documentElement.tagName)
        val nodes = document.getElementsByTagName("path")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test
    fun `a tile svg is the asphalt tile then the mark in brand yellow`() {
        val svg = markSvg(MarkStyle.Tile, 256)
        val paths = paths(svg)

        assertTrue("viewBox=\"0 0 256 256\"" in svg)
        assertEquals(1 + markShapes().size, paths.size)
        assertEquals("#1B1E24", paths.first().getAttribute("fill"))
        assertTrue(paths.drop(1).all { it.getAttribute("fill") == "#F5C518" })
        assertTrue(paths.all { it.getAttribute("d").startsWith("M") && it.getAttribute("d").endsWith("Z") })
    }

    @Test
    fun `a template svg has only the mark in its color`() {
        val paths = paths(markSvg(MarkStyle.Template(Color.BLACK), 64))

        assertEquals(markShapes().size, paths.size)
        assertTrue(paths.all { it.getAttribute("fill") == "#000000" && it.getAttribute("fill-rule") == "nonzero" })
    }
}
