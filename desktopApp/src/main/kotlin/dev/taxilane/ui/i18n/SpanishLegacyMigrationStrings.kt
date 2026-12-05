package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.usecase.UserFolderMigrationError

object SpanishLegacyMigrationStrings : LegacyMigrationStrings {
    override fun userFolderMigrationFailed(error: UserFolderMigrationError) = when (error) {
        is UserFolderMigrationError.LegacyAppRunning ->
            "${LegacyNames.PRODUCT} está abierto y sigue usando ${error.folder}. Cierra ${LegacyNames.PRODUCT} y vuelve a abrir Taxilane."
        is UserFolderMigrationError.MoveFailed ->
            "Taxilane no ha podido mover ${error.from} a ${error.to}: ${error.cause?.message}. Las dos carpetas se han quedado como estaban."
    }

    override val leftoversNotice =
        "${LegacyNames.PRODUCT} ha dejado cosas que dejan de funcionar después del 10 de enero de 2027. Mígralas a Taxilane."

    override fun leftover(leftover: LegacyLeftover) = when (leftover) {
        is LegacyLeftover.UserFolder ->
            if (leftover.alongsideCurrent) "${leftover.path}: se borra, porque ya existe ~/.taxilane" else "${leftover.path}: se mueve a ~/.taxilane"
        is LegacyLeftover.RepositoryConfig -> "${leftover.path}: se renombra a .taxilane.json"
        is LegacyLeftover.MultirepoDeclaration -> "${leftover.path}: se renombra a .taxilane-multirepo.json"
        is LegacyLeftover.Hooks -> "Hooks de ${LegacyNames.PRODUCT} en ${leftover.settingsPath}: se sustituyen por comandos taxilane hook"
        is LegacyLeftover.InitScript -> "${leftover.path}: se sustituye por su nombre de Taxilane"
        is LegacyLeftover.Launcher -> "El comando shogun de ${leftover.path}: se sustituye por taxilane y el comando shogun de transición"
        LegacyLeftover.HerdrPlugin -> "El plugin ${LegacyNames.HERDR_PLUGIN_ID} de Herdr: se sustituye por taxilane.worktrees"
        is LegacyLeftover.MacApp -> "${leftover.path}: se mueve a la Papelera"
        is LegacyLeftover.Package -> "${installation(leftover.channel)}: ejecútalo tú: ${leftover.command}"
    }

    private fun installation(channel: InstallChannel) = when (channel) {
        InstallChannel.LEGACY_SCOOP -> "La instalación desde el manifiesto ${LegacyNames.SCOOP_APP} de Scoop"
        InstallChannel.LEGACY_WINGET -> "La instalación desde ${LegacyNames.WINGET_ID} de winget"
        else -> "La instalación desde el cask ${LegacyNames.HOMEBREW_CASK} de Homebrew"
    }

    override fun leftoverFailed(leftover: LegacyLeftover, reason: String) = "Ha fallado: ${leftover(leftover)} ($reason)"
    override val leftoversMigrate = "Migrar"
    override val leftoversMigrating = "Migrando…"
    override val leftoversConfirmTitle = "Migrar desde ${LegacyNames.PRODUCT}"
    override val leftoversConfirmIntro = "Taxilane hará esto:"
    override val leftoversCancel = "Cancelar"
    override fun leftoversCommit(files: List<String>) = "Haz commit de los ficheros renombrados: ${files.joinToString(", ")}."
    override val leftoversComplete = "La migración desde ${LegacyNames.PRODUCT} ha terminado."
}
