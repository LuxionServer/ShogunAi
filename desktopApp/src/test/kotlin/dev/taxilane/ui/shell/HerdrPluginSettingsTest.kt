package dev.taxilane.ui.shell

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.usecase.HerdrPluginHealth
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HerdrPluginSettingsTest {

    private val installed = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "local", root = "/home/dev/projects/herdr")

    private fun settings(plugins: List<HerdrPlugin>) =
        HerdrPluginSettings(HerdrPluginHealth(FakeHerdrClient(plugins = plugins))).also { runBlocking { it.refresh() } }

    @Test
    fun `nothing is offered before the plugin is read`() {
        assertNull(HerdrPluginSettings(HerdrPluginHealth(FakeHerdrClient())).action)
    }

    @Test
    fun `a missing plugin offers to install it`() {
        assertEquals(HerdrPluginState.MISSING, settings(emptyList()).action)
    }

    @Test
    fun `an installed plugin offers nothing`() {
        val settings = settings(listOf(installed))

        assertEquals(HerdrPluginState.INSTALLED, settings.status?.state)
        assertNull(settings.action)
    }
}
