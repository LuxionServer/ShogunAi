package dev.taxilane.domain.io

import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.UpdatePreferences

interface UpdatePreferenceRepository {
    fun load(): UpdatePreferences
    fun setCheckAutomatically(enabled: Boolean)
    fun skip(version: AppVersion)
}
