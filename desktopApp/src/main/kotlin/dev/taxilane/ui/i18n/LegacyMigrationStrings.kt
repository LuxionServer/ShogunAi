package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.usecase.UserFolderMigrationError

interface LegacyMigrationStrings {
    fun userFolderMigrationFailed(error: UserFolderMigrationError): String
    val leftoversNotice: String
    fun leftover(leftover: LegacyLeftover): String
    fun leftoverFailed(leftover: LegacyLeftover, reason: String): String
    val leftoversMigrate: String
    val leftoversMigrating: String
    val leftoversConfirmTitle: String
    val leftoversConfirmIntro: String
    val leftoversCancel: String
    fun leftoversCommit(files: List<String>): String
    val leftoversComplete: String
}
