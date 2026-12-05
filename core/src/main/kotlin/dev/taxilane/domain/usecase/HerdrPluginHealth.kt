package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.model.HerdrPluginStatus
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import kotlin.coroutines.cancellation.CancellationException

class HerdrPluginHealth(private val herdr: HerdrClient) {

    suspend fun status(): HerdrPluginStatus? {
        if (!herdr.isInstalled()) return null
        val plugins = try {
            herdr.listPlugins()
        } catch (error: WorktreeError) {
            return HerdrPluginStatus(HerdrPluginState.UNKNOWN, error = error.herdrDetail())
        }
        val plugin = plugins.firstOrNull { it.id == HerdrPlugin.TAXILANE_PLUGIN_ID }
            ?: return HerdrPluginStatus(HerdrPluginState.MISSING)
        val state = when {
            plugin.warnings.isNotEmpty() -> HerdrPluginState.BROKEN
            plugin.enabled -> HerdrPluginState.INSTALLED
            else -> HerdrPluginState.DISABLED
        }
        return HerdrPluginStatus(state, plugin)
    }

    fun reinstallSteps(status: HerdrPluginStatus): List<HerdrPluginStep> {
        val install = HerdrPluginStep.Install(HerdrPlugin.TAXILANE_PLUGIN_SOURCE)
        return when (status.state) {
            HerdrPluginState.MISSING -> listOf(install)
            HerdrPluginState.BROKEN -> listOfNotNull(status.plugin?.let(::removal)) + install
            else -> emptyList()
        }
    }

    suspend fun reinstall(steps: List<HerdrPluginStep>): Result<HerdrPluginStatus?> {
        try {
            steps.forEach { herdr.changePlugins(it) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            return Result.failure(error)
        }
        return Result.success(status())
    }

    suspend fun hasLegacyPlugin(): Boolean =
        herdr.isInstalled() && runSuspendCatching { herdr.listPlugins().any { it.id == LegacyNames.HERDR_PLUGIN_ID } }.getOrDefault(false)

    suspend fun replaceLegacyPlugin(): Result<Boolean> = runSuspendCatching {
        if (!herdr.isInstalled()) return@runSuspendCatching false
        val plugins = herdr.listPlugins()
        val legacy = plugins.firstOrNull { it.id == LegacyNames.HERDR_PLUGIN_ID } ?: return@runSuspendCatching false
        val install = HerdrPluginStep.Install(HerdrPlugin.TAXILANE_PLUGIN_SOURCE).takeIf { plugins.none { it.id == HerdrPlugin.TAXILANE_PLUGIN_ID } }
        listOfNotNull(install, removal(legacy)).forEach { herdr.changePlugins(it) }
        true
    }

    private fun removal(plugin: HerdrPlugin): HerdrPluginStep =
        if (plugin.isLinked) HerdrPluginStep.Unlink(plugin.id) else HerdrPluginStep.Uninstall(plugin.id)
}
