package dev.taxilane.infrastructure

import dev.taxilane.domain.io.UpdatePreferenceRepository
import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.UpdatePreferences

class JsonUpdatePreferenceRepository(
    private val settingsFile: JsonSettingsFile,
) : UpdatePreferenceRepository {

    override fun load(): UpdatePreferences {
        val settings = settingsFile.read()
        return UpdatePreferences(
            checkAutomatically = settings.checkForUpdates,
            skippedVersion = settings.skippedVersion?.let(AppVersion::parse),
        )
    }

    override fun setCheckAutomatically(enabled: Boolean) {
        settingsFile.update { it.copy(checkForUpdates = enabled) }
    }

    override fun skip(version: AppVersion) {
        settingsFile.update { it.copy(skippedVersion = version.toString()) }
    }
}
