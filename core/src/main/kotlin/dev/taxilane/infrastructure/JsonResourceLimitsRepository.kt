package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ResourceLimitsRepository
import dev.taxilane.domain.model.ResourceSettings

class JsonResourceLimitsRepository(
    private val settingsFile: JsonSettingsFile,
) : ResourceLimitsRepository {

    override fun load(): ResourceSettings = settingsFile.read().resources

    override fun save(settings: ResourceSettings) {
        settingsFile.update { it.copy(resources = settings) }
    }
}
