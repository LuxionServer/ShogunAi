package dev.taxilane.infrastructure

import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.model.AppLanguage

class JsonLanguagePreferenceRepository(
    private val settingsFile: JsonSettingsFile,
) : LanguagePreferenceRepository {

    override fun load(): AppLanguage = settingsFile.read().language

    override fun save(language: AppLanguage) {
        settingsFile.update { it.copy(language = language) }
    }
}
