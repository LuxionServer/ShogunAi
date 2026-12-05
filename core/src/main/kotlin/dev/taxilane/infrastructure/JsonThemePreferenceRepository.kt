package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ThemePreferenceRepository
import dev.taxilane.domain.model.ThemeMode

class JsonThemePreferenceRepository(
    private val settingsFile: JsonSettingsFile,
) : ThemePreferenceRepository {

    override fun load(): ThemeMode = settingsFile.read().themeMode

    override fun save(mode: ThemeMode) {
        settingsFile.update { it.copy(themeMode = mode) }
    }
}
