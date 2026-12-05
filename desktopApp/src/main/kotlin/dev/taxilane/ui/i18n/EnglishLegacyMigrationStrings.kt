package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.usecase.UserFolderMigrationError

object EnglishLegacyMigrationStrings : LegacyMigrationStrings {
    override fun userFolderMigrationFailed(error: UserFolderMigrationError) = when (error) {
        is UserFolderMigrationError.LegacyAppRunning ->
            "${LegacyNames.PRODUCT} is running and still uses ${error.folder}. Quit ${LegacyNames.PRODUCT} and open Taxilane again."
        is UserFolderMigrationError.MoveFailed ->
            "Taxilane couldn't move ${error.from} to ${error.to}: ${error.cause?.message}. Both folders were left as they were."
    }

    override val leftoversNotice =
        "${LegacyNames.PRODUCT} left things behind that stop working after ${LegacyNames.TRANSITION_END}. Migrate them to Taxilane."

    override fun leftover(leftover: LegacyLeftover) = when (leftover) {
        is LegacyLeftover.UserFolder ->
            if (leftover.alongsideCurrent) "${leftover.path}: deleted, because ~/.taxilane already exists" else "${leftover.path}: moved to ~/.taxilane"
        is LegacyLeftover.RepositoryConfig -> "${leftover.path}: renamed to .taxilane.json"
        is LegacyLeftover.MultirepoDeclaration -> "${leftover.path}: renamed to .taxilane-multirepo.json"
        is LegacyLeftover.Hooks -> "${LegacyNames.PRODUCT} hooks in ${leftover.settingsPath}: replaced by taxilane hook commands"
        is LegacyLeftover.InitScript -> "${leftover.path}: replaced by its Taxilane name"
        is LegacyLeftover.Launcher -> "The shogun command at ${leftover.path}: replaced by taxilane and the transition shogun command"
        LegacyLeftover.HerdrPlugin -> "The ${LegacyNames.HERDR_PLUGIN_ID} Herdr plugin: replaced by taxilane.worktrees"
        is LegacyLeftover.MacApp -> "${leftover.path}: moved to the Trash"
        is LegacyLeftover.Package -> "${installation(leftover.channel)}: run it yourself: ${leftover.command}"
    }

    private fun installation(channel: InstallChannel) = when (channel) {
        InstallChannel.LEGACY_SCOOP -> "The installation from Scoop's ${LegacyNames.SCOOP_APP} manifest"
        InstallChannel.LEGACY_WINGET -> "The installation from winget's ${LegacyNames.WINGET_ID}"
        else -> "The installation from the ${LegacyNames.HOMEBREW_CASK} Homebrew cask"
    }

    override fun leftoverFailed(leftover: LegacyLeftover, reason: String) = "Failed: ${leftover(leftover)} ($reason)"
    override val leftoversMigrate = "Migrate"
    override val leftoversMigrating = "Migrating…"
    override val leftoversConfirmTitle = "Migrate from ${LegacyNames.PRODUCT}"
    override val leftoversConfirmIntro = "Taxilane will do this:"
    override val leftoversCancel = "Cancel"
    override fun leftoversCommit(files: List<String>) = "Commit the renamed files: ${files.joinToString(", ")}."
    override val leftoversComplete = "The migration from ${LegacyNames.PRODUCT} is complete."
}
