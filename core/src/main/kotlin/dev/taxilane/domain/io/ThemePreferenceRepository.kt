package dev.taxilane.domain.io

import dev.taxilane.domain.model.ThemeMode

interface ThemePreferenceRepository {
    fun load(): ThemeMode
    fun save(mode: ThemeMode)
}
