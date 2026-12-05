package dev.taxilane.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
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
    fun `no role uses the brand red`() {
        val brand = setOf(BrandRed, BrandRedLightScheme, BrandRedDarkScheme)
        listOf(TaxilaneLightColorScheme, TaxilaneDarkColorScheme).forEach { scheme ->
            val red = scheme.roles().filterValues { it in brand }
            assertTrue(red.isEmpty(), "Roles in the brand red: ${red.keys}")
        }
    }

    @Test
    fun `primary container is not the danger container`() {
        assertNotEquals(LightStatusColors.danger.container, TaxilaneLightColorScheme.primaryContainer)
        assertNotEquals(DarkStatusColors.danger.container, TaxilaneDarkColorScheme.primaryContainer)
    }

    @Test
    fun `brand and accent tokens follow the scheme`() {
        assertEquals(BrandRedLightScheme, LightTaxilaneColors.brand)
        assertEquals(BrandRedDarkScheme, DarkTaxilaneColors.brand)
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

    private companion object {
        const val EXPECTED_ROLE_COUNT = 48
    }
}
