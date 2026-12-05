package dev.taxilane.domain

import dev.taxilane.domain.io.ReleaseSource
import dev.taxilane.domain.io.UpdatePreferenceRepository
import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.PublishedRelease
import dev.taxilane.domain.model.UpdatePreferences

class FakeReleaseSource(
    private val responder: () -> Result<List<PublishedRelease>>,
) : ReleaseSource {

    var requests = 0
        private set

    override suspend fun published(): Result<List<PublishedRelease>> {
        requests++
        return responder()
    }
}

class FakeUpdatePreferenceRepository(
    var preferences: UpdatePreferences = UpdatePreferences(),
) : UpdatePreferenceRepository {

    override fun load(): UpdatePreferences = preferences

    override fun setCheckAutomatically(enabled: Boolean) {
        preferences = preferences.copy(checkAutomatically = enabled)
    }

    override fun skip(version: AppVersion) {
        preferences = preferences.copy(skippedVersion = version)
    }
}
