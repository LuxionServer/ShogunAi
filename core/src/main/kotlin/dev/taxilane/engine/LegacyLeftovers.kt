package dev.taxilane.engine

import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.UserFolderStore
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.DetectInstallChannelUseCase
import dev.taxilane.domain.usecase.DetectLegacyLeftoversUseCase
import dev.taxilane.domain.usecase.HerdrPluginHealth
import dev.taxilane.domain.usecase.LegacyLocations
import dev.taxilane.domain.usecase.LegacyMigrationSteps
import dev.taxilane.domain.usecase.MigrateLegacyLeftoversUseCase
import dev.taxilane.domain.usecase.MigrateUserFolderUseCase

class LegacyLeftovers(
    ports: EnginePorts,
    claudeConfigDirectory: String?,
    applicationFolders: List<String>,
    commandLineTool: CommandLineTool,
    installChannel: DetectInstallChannelUseCase,
    userFolderStore: UserFolderStore,
    moveToTrash: (String) -> Unit,
) {
    private val hooks = ClaudeCodeHooks(ports.fileManager)
    private val herdr = HerdrPluginHealth(ports.herdr)

    val userSettings: String = ClaudeCodeHooks.userSettingsPath(claudeConfigDirectory, ports.userHome)

    val detect = DetectLegacyLeftoversUseCase(
        LegacyLocations(ports.userHome, ports.gradleUserHome, userSettings, applicationFolders),
        ports.fileManager,
        hooks,
        commandLineTool::legacyLauncher,
        herdr::hasLegacyPlugin,
        installChannel::invoke,
    )

    val migrate = MigrateLegacyLeftoversUseCase(
        detect,
        ports.fileManager,
        hooks,
        ports.kmpTestWiring,
        LegacyMigrationSteps(
            moveUserFolder = MigrateUserFolderUseCase(ports.userHome, userFolderStore)::invoke,
            replaceHerdrPlugin = herdr::replaceLegacyPlugin,
            replaceLauncher = commandLineTool::replaceLegacyLauncher,
            moveToTrash = moveToTrash,
            registeredRepositories = { ports.projectRepository.list().map { it.config.baseRepositoryPath } },
        ),
    )

}
