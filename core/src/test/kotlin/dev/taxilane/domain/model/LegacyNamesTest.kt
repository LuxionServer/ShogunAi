package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LegacyNamesTest {

    @Test
    fun `device variables are doubled under their legacy names with the same value`() {
        val variables = listOf("PORT" to "20001", TAXILANE_ANDROID_DEVICE_SERIAL to "R5CT10ABCDE", TAXILANE_IOS_DEVICE_UDID to "UDID-1")

        assertEquals(
            variables + listOf("SHOGUN_ANDROID_DEVICE_SERIAL" to "R5CT10ABCDE", "SHOGUN_IOS_DEVICE_UDID" to "UDID-1"),
            LegacyNames.withLegacyDeviceVariables(variables),
        )
    }

    @Test
    fun `variables without a device add nothing`() {
        assertEquals(listOf("PORT" to "20001"), LegacyNames.withLegacyDeviceVariables(listOf("PORT" to "20001")))
    }

    @Test
    fun `legacy hook commands are recognized and translated`() {
        assertTrue(LegacyNames.isLegacyHookCommand("shogun hook session-start"))
        assertFalse(LegacyNames.isLegacyHookCommand("taxilane hook session-start"))
        assertEquals("taxilane hook session-start", LegacyNames.currentHookCommand("shogun hook session-start"))
        assertEquals("my-tool run", LegacyNames.currentHookCommand("my-tool run"))
    }

    @Test
    fun `only the transition command counts as invoked under the legacy name`() {
        assertTrue(LegacyNames.invokedAsLegacyCommand("shogun"))
        assertFalse(LegacyNames.invokedAsLegacyCommand(null))
        assertFalse(LegacyNames.invokedAsLegacyCommand("taxilane"))
    }

    @Test
    fun `every init script has its new name`() {
        assertEquals(
            mapOf(
                "shogunai-ios-simulator.init.gradle.kts" to "taxilane-ios-simulator.init.gradle.kts",
                "shogunai-headless.init.gradle.kts" to "taxilane-headless.init.gradle.kts",
            ),
            LegacyNames.INIT_SCRIPTS,
        )
    }
}
