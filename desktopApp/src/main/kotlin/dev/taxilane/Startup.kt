package dev.taxilane

import dev.taxilane.domain.io.UserFolderStore
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.usecase.MigrateUserFolderUseCase
import dev.taxilane.domain.usecase.UserFolderMigrationError
import dev.taxilane.ui.i18n.strings
import java.nio.file.Path
import javax.swing.JOptionPane

internal fun configureMacApplication() {
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "Taxilane")
}

internal fun userFolderReady(
    home: String,
    store: UserFolderStore,
    loadLanguage: (Path) -> AppLanguage,
    report: (String) -> Unit = ::showStartupError,
): Boolean {
    val migration = MigrateUserFolderUseCase(home, store)
    val error = migration().exceptionOrNull() as? UserFolderMigrationError ?: return true
    val language = runCatching { loadLanguage(Path.of(migration.legacyFolder, "settings.json")) }
    report(language.getOrDefault(AppLanguage.ENGLISH).strings().userFolderMigrationFailed(error))
    return false
}

private fun showStartupError(message: String) {
    JOptionPane.showMessageDialog(null, message, "Taxilane", JOptionPane.ERROR_MESSAGE)
}
