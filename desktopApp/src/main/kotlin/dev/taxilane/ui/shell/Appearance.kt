package dev.taxilane.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.io.ThemePreferenceRepository
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.ThemeMode
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.i18n.strings
import dev.taxilane.ui.theme.AppTheme

class Appearance(
    private val themeRepository: ThemePreferenceRepository,
    private val languageRepository: LanguagePreferenceRepository,
) {
    var themeMode by mutableStateOf(themeRepository.load())
        private set
    var language by mutableStateOf(languageRepository.load())
        private set

    val strings: Strings get() = language.strings()

    fun changeThemeMode(mode: ThemeMode) {
        themeMode = mode
        themeRepository.save(mode)
    }

    fun changeLanguage(selected: AppLanguage) {
        language = selected
        languageRepository.save(selected)
    }
}

@Composable
fun AppearanceScope(appearance: Appearance, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStrings provides appearance.strings) {
        AppTheme(appearance.themeMode, content)
    }
}
