package dev.taxilane.domain.io

import dev.taxilane.domain.model.AppLanguage

interface LanguagePreferenceRepository {
    fun load(): AppLanguage
    fun save(language: AppLanguage)
}
