package dev.taxilane.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ColorSchemeTest {

    private val roleGetters = ColorScheme::class.java.methods
        .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.returnType == Long::class.javaPrimitiveType }

    private fun ColorScheme.roles(): Map<String, Color> =
        roleGetters.associate { it.name.removePrefix("get").substringBefore('-') to Color((it.invoke(this) as Long).toULong()) }

    @Test
    fun `every color role is covered`() {
        assertEquals(EXPECTED_ROLE_COUNT, roleGetters.size)
    }

    @Test
    fun `no light role keeps Material's baseline value`() {
        assertNoBaselineRoles(TaxilaneLightColorScheme, lightColorScheme())
    }

    @Test
    fun `no dark role keeps Material's baseline value`() {
        assertNoBaselineRoles(TaxilaneDarkColorScheme, darkColorScheme())
    }

    @Test
    fun `no role uses the brand yellow`() {
        val brand = setOf(BrandYellow, BrandYellowLightScheme)
        listOf(TaxilaneLightColorScheme, TaxilaneDarkColorScheme).forEach { scheme ->
            val yellow = scheme.roles().filterValues { it in brand }
            assertTrue(yellow.isEmpty(), "Roles in the brand yellow: ${yellow.keys}")
        }
    }

    @Test
    fun `the brand differs from every warning color of its scheme`() {
        listOf(LightTaxilaneColors to LightStatusColors, DarkTaxilaneColors to DarkStatusColors).forEach { (colors, status) ->
            val warning = status.warning
            listOf(warning.color, warning.container, warning.onContainer).forEach {
                assertTrue(hueDistance(it, colors.brand) >= MIN_BRAND_WARNING_HUE_DISTANCE, "Brand ${colors.brand} too close to warning $it")
            }
        }
    }

    @Test
    fun `primary container is not the danger container`() {
        assertNotEquals(LightStatusColors.danger.container, TaxilaneLightColorScheme.primaryContainer)
        assertNotEquals(DarkStatusColors.danger.container, TaxilaneDarkColorScheme.primaryContainer)
    }

    @Test
    fun `brand and accent tokens follow the scheme`() {
        assertEquals(BrandYellowLightScheme, LightTaxilaneColors.brand)
        assertEquals(BrandYellow, DarkTaxilaneColors.brand)
        assertEquals(TaxilaneLightColorScheme.tertiary, LightTaxilaneColors.accent)
        assertEquals(TaxilaneDarkColorScheme.tertiary, DarkTaxilaneColors.accent)
    }

    @Test
    fun `semantic aliases name the warning and info colors`() {
        listOf(LightStatusColors, DarkStatusColors).forEach { status ->
            assertEquals(status.warning, status.attention)
            assertEquals(status.info, status.active)
        }
    }

    @Test
    fun `scrim keeps its alpha`() {
        listOf(LightTaxilaneColors, DarkTaxilaneColors).forEach { assertEquals(ScrimAlpha, it.scrim.alpha, 0.01f) }
    }

    private fun assertNoBaselineRoles(scheme: ColorScheme, baseline: ColorScheme) {
        val baselineRoles = baseline.roles()
        val kept = scheme.roles().filter { (role, color) -> color == baselineRoles.getValue(role) && color != Color.White }
        assertTrue(kept.isEmpty(), "Roles left on Material's baseline: ${kept.keys}")
    }

    private fun hueDistance(first: Color, second: Color): Float {
        val distance = abs(hueDegrees(first) - hueDegrees(second))
        return minOf(distance, 360f - distance)
    }

    private fun hueDegrees(color: Color): Float {
        val argb = color.toArgb()
        return java.awt.Color.RGBtoHSB(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF, null)[0] * 360f
    }

    private companion object {
        const val EXPECTED_ROLE_COUNT = 48
        const val MIN_BRAND_WARNING_HUE_DISTANCE = 5f
    }
}
