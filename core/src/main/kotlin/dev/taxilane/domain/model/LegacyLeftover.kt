package dev.taxilane.domain.model

sealed interface LegacyLeftover {
    data class UserFolder(val path: String, val alongsideCurrent: Boolean) : LegacyLeftover
    data class RepositoryConfig(val path: String) : LegacyLeftover
    data class MultirepoDeclaration(val path: String) : LegacyLeftover
    data class Hooks(val settingsPath: String, val inRepository: Boolean) : LegacyLeftover
    data class InitScript(val path: String) : LegacyLeftover
    data class Launcher(val path: String) : LegacyLeftover
    data object HerdrPlugin : LegacyLeftover
    data class MacApp(val path: String) : LegacyLeftover
    data class Package(val channel: InstallChannel, val command: String) : LegacyLeftover
}

data class LegacyMigrationReport(
    val cleaned: List<LegacyLeftover>,
    val failed: List<LegacyMigrationFailure>,
    val remaining: List<LegacyLeftover>,
    val otherProjects: List<String>,
) {
    val renamedFiles: List<String>
        get() = cleaned.mapNotNull {
            when (it) {
                is LegacyLeftover.RepositoryConfig -> it.path
                is LegacyLeftover.MultirepoDeclaration -> it.path
                else -> null
            }
        }
}

data class LegacyMigrationFailure(val leftover: LegacyLeftover, val reason: String)
