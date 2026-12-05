package dev.taxilane.ui.projectconfig

import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.ui.i18n.Strings

internal fun settingsTitle(strings: Strings, isNewProject: Boolean, savedName: String): String =
    if (isNewProject) strings.addProjectTitle else strings.projectSettingsTitle(savedName)

internal fun provisioningRows(
    declared: RepositoryProvisioning?,
    pendingPatterns: List<String>,
    strings: Strings,
    pendingLinkPatterns: List<String> = emptyList(),
): List<Pair<String, String>> {
    val config = RepositoryProvisioning.CONFIG_FILE_NAME
    return declared?.copyPatterns.orEmpty().map { it to config } +
        declared?.linkPatterns.orEmpty().map { it to "$config · ${strings.linkedPattern}" } +
        declared?.worktreeIncludePatterns.orEmpty().map { it to RepositoryProvisioning.WORKTREE_INCLUDE_FILE_NAME } +
        pendingPatterns.map { it to "$config · ${strings.pendingSave}" } +
        pendingLinkPatterns.map { it to "$config · ${strings.linkedPattern} · ${strings.pendingSave}" }
}
