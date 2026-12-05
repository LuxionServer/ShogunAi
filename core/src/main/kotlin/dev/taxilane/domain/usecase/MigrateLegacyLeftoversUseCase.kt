package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.KmpTestWiring
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.MULTIREPO_FILE_NAME
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching
import java.io.IOException

class LegacyMigrationSteps(
    val moveUserFolder: () -> Result<UserFolderMigration>,
    val replaceHerdrPlugin: suspend () -> Result<Boolean>,
    val replaceLauncher: suspend () -> Result<Unit>,
    val moveToTrash: (String) -> Unit,
    val registeredRepositories: () -> List<String>,
    val knownMultirepoFolders: () -> List<String>,
    val legacyAppRunning: () -> Boolean,
)

class MigrateLegacyLeftoversUseCase(
    private val detect: DetectLegacyLeftoversUseCase,
    private val fileManager: FileManager,
    private val hooks: ClaudeCodeHooks,
    private val kmpTestWiring: KmpTestWiring,
    private val steps: LegacyMigrationSteps,
) {

    suspend operator fun invoke(workingDirectory: String): LegacyMigrationReport {
        val (cleaned, failed) = clean(detect.full(workingDirectory))
        return LegacyMigrationReport(cleaned, failed, detect.full(workingDirectory), otherProjects(workingDirectory))
    }

    suspend fun leftoversOfMachine(home: String): List<LegacyLeftover> =
        (detect.full(home) + registeredRepositoryLeftovers() + knownMultirepoDeclarations()).distinct()

    suspend fun migrateMachine(home: String): LegacyMigrationReport {
        val (cleaned, failed) = clean(leftoversOfMachine(home))
        return LegacyMigrationReport(cleaned, failed, leftoversOfMachine(home), emptyList())
    }

    private suspend fun registeredRepositoryLeftovers(): List<LegacyLeftover> = registeredRepositories().flatMap { repository ->
        val config = joinPath(repository, LegacyNames.REPOSITORY_CONFIG)
        val settings = ClaudeCodeHooks.projectSettingsPath(repository)
        listOfNotNull(
            LegacyLeftover.RepositoryConfig(config).takeIf { fileManager.exists(config) },
            LegacyLeftover.Hooks(settings, inRepository = true).takeIf { hooks.hasLegacyHooks(settings) },
        )
    }

    private suspend fun knownMultirepoDeclarations(): List<LegacyLeftover> =
        runSuspendCatching { steps.knownMultirepoFolders() }.getOrDefault(emptyList())
            .map { joinPath(it, LegacyNames.MULTIREPO_DECLARATION) }
            .filter(fileManager::exists)
            .map { LegacyLeftover.MultirepoDeclaration(it) }

    private suspend fun registeredRepositories(): List<String> = runSuspendCatching { steps.registeredRepositories() }.getOrDefault(emptyList())

    suspend fun replaceUserIntegrations(): List<LegacyMigrationFailure> = clean(detect.userIntegrations()).second

    private suspend fun clean(leftovers: List<LegacyLeftover>): Pair<List<LegacyLeftover>, List<LegacyMigrationFailure>> {
        val cleaned = mutableListOf<LegacyLeftover>()
        val failed = mutableListOf<LegacyMigrationFailure>()
        leftovers.forEach { leftover ->
            val action = cleanup(leftover) ?: return@forEach
            runSuspendCatching { action() }
                .onSuccess { cleaned += leftover }
                .onFailure { failed += LegacyMigrationFailure(leftover, it.message ?: it.javaClass.simpleName) }
        }
        return cleaned to failed
    }

    private fun cleanup(leftover: LegacyLeftover): (suspend () -> Unit)? = when (leftover) {
        is LegacyLeftover.UserFolder -> {
            { if (leftover.alongsideCurrent) deleteLegacyUserFolder(leftover.path) else steps.moveUserFolder().getOrThrow() }
        }
        is LegacyLeftover.RepositoryConfig -> {
            { rename(leftover.path, LegacyNames.REPOSITORY_CONFIG, RepositoryProvisioning.CONFIG_FILE_NAME) }
        }
        is LegacyLeftover.MultirepoDeclaration -> {
            { rename(leftover.path, LegacyNames.MULTIREPO_DECLARATION, MULTIREPO_FILE_NAME) }
        }
        is LegacyLeftover.Hooks -> {
            { hooks.replaceLegacy(leftover.settingsPath).getOrThrow() }
        }
        is LegacyLeftover.InitScript -> {
            { replaceInitScript(leftover.path) }
        }
        is LegacyLeftover.Launcher -> {
            { steps.replaceLauncher().getOrThrow() }
        }
        LegacyLeftover.HerdrPlugin -> {
            { steps.replaceHerdrPlugin().getOrThrow() }
        }
        is LegacyLeftover.MacApp -> {
            { steps.moveToTrash(leftover.path) }
        }
        is LegacyLeftover.Package -> null
    }

    private fun deleteLegacyUserFolder(path: String) {
        if (steps.legacyAppRunning()) throw UserFolderMigrationError.LegacyAppRunning(path)
        fileManager.deleteRecursively(path)
    }

    private fun rename(legacyPath: String, legacyName: String, newName: String) {
        val target = legacyPath.removeSuffix(legacyName) + newName
        if (!fileManager.exists(target)) {
            fileManager.writeText(target, fileManager.readText(legacyPath) ?: throw IOException("Could not read $legacyPath"))
        }
        fileManager.deleteFile(legacyPath)
    }

    private fun replaceInitScript(path: String) {
        fileManager.deleteFile(path)
        if (path.endsWith(LegacyNames.IOS_SIMULATOR_INIT_SCRIPT)) kmpTestWiring.installInitScript()
    }

    private suspend fun otherProjects(workingDirectory: String): List<String> =
        registeredRepositories()
            .filterNot { workingDirectory == it || workingDirectory.startsWith("$it/") }
            .filter { fileManager.exists(joinPath(it, LegacyNames.REPOSITORY_CONFIG)) }
}
