package dev.taxilane.domain.io

import dev.taxilane.domain.model.NotificationPreferences

interface NotificationPreferenceRepository {
    fun load(): NotificationPreferences
    fun save(preferences: NotificationPreferences)
}
