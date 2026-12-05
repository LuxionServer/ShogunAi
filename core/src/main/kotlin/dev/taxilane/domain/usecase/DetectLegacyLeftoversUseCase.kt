package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.legacyMoveCommand
import dev.taxilane.domain.model.joinPath

class LegacyLocations(
    val home: String,
    val gradleUserHome: String,
    val userSettings: String,
    applicationFolders: List<String>,
) {
    val userFolder: String = joinPath(home, ".taxilane")
    val legacyUserFolder: String = joinPath(home, LegacyNames.USER_FOLDER)
    val initScripts: List<String> = listOf(
        joinPath(gradleUserHome, "init.d", LegacyNames.IOS_SIMULATOR_INIT_SCRIPT),
        joinPath(userFolder, "headless", LegacyNames.HEADLESS_INIT_SCRIPT),
    )
    val macApps: List<String> = applicationFolders.map { joinPath(it, LegacyNames.MAC_APP) }
}

class DetectLegacyLeftoversUseCase(
    private val locations: LegacyLocations,
    private val fileManager: FileManager,
    private val hooks: ClaudeCodeHooks,
    private val legacyLauncher: () -> String?,
    private val hasLegacyHerdrPlugin: suspend () -> Boolean,
    private val installChannel: suspend () -> InstallChannel,
) {

    fun quick(workingDirectory: String): List<LegacyLeftover> = buildList {
        if (fileManager.exists(locations.legacyUserFolder)) {
            add(LegacyLeftover.UserFolder(locations.legacyUserFolder, alongsideCurrent = fileManager.exists(locations.userFolder)))
        }
        val repository = ancestors(workingDirectory).firstOrNull { fileManager.exists(joinPath(it, ".git")) }
        val config = repository?.let { joinPath(it, LegacyNames.REPOSITORY_CONFIG) }
        if (config != null && fileManager.exists(config)) add(LegacyLeftover.RepositoryConfig(config))
        ancestors(workingDirectory).map { joinPath(it, LegacyNames.MULTIREPO_DECLARATION) }.firstOrNull(fileManager::exists)
            ?.let { add(LegacyLeftover.MultirepoDeclaration(it)) }
        addAll(userHooks())
        val projectSettings = repository?.let(ClaudeCodeHooks::projectSettingsPath)
        if (projectSettings != null && hooks.hasLegacyHooks(projectSettings)) add(LegacyLeftover.Hooks(projectSettings, inRepository = true))
        addAll(filesOutsideRepositories())
    }

    suspend fun userIntegrations(): List<LegacyLeftover> =
        userHooks() + filesOutsideRepositories() + listOfNotNull(LegacyLeftover.HerdrPlugin.takeIf { hasLegacyHerdrPlugin() })

    private fun userHooks(): List<LegacyLeftover> =
        listOfNotNull(LegacyLeftover.Hooks(locations.userSettings, inRepository = false).takeIf { hooks.hasLegacyHooks(locations.userSettings) })

    private fun filesOutsideRepositories(): List<LegacyLeftover> =
        locations.initScripts.filter(fileManager::exists).map { LegacyLeftover.InitScript(it) } + listOfNotNull(legacyLauncher()?.let { LegacyLeftover.Launcher(it) })

    suspend fun full(workingDirectory: String): List<LegacyLeftover> = buildList {
        addAll(quick(workingDirectory))
        if (hasLegacyHerdrPlugin()) add(LegacyLeftover.HerdrPlugin)
        locations.macApps.filter(fileManager::exists).forEach { add(LegacyLeftover.MacApp(it)) }
        val channel = installChannel()
        channel.legacyMoveCommand?.let { add(LegacyLeftover.Package(channel, it)) }
    }

    private fun ancestors(directory: String): List<String> =
        generateSequence(directory.trimEnd('/', '\\').ifEmpty { directory }) { parentOf(it) }.toList()

    private fun parentOf(path: String): String? {
        val index = path.lastIndexOfAny(charArrayOf('/', '\\'))
        return if (index <= 0) null else path.substring(0, index)
    }
}
