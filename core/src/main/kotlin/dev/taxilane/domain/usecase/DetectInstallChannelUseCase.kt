package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.HostFolders
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.UpdateCommands
import dev.taxilane.domain.model.runSuspendCatching

class DetectInstallChannelUseCase(
    private val os: HostOs,
    private val appLocation: String,
    private val pathExists: (String) -> Boolean,
    private val executor: ShellCommandExecutor,
    private val caskrooms: List<String> = HostFolders.HOMEBREW_CASKROOMS,
) {
    suspend operator fun invoke(): InstallChannel = when (os) {
        HostOs.MACOS -> when {
            installedWithHomebrew(CURRENT_CASK) -> InstallChannel.HOMEBREW
            installedWithHomebrew(LegacyNames.HOMEBREW_CASK) -> InstallChannel.LEGACY_HOMEBREW
            else -> InstallChannel.DMG
        }
        HostOs.WINDOWS -> when {
            installedWithScoop(CURRENT_SCOOP_APP) -> InstallChannel.SCOOP
            installedWithScoop(LegacyNames.SCOOP_APP) -> InstallChannel.LEGACY_SCOOP
            listedByWinget(UpdateCommands.WINGET_ID) -> InstallChannel.WINGET
            listedByWinget(LegacyNames.WINGET_ID) -> InstallChannel.LEGACY_WINGET
            else -> InstallChannel.MSI
        }
        HostOs.LINUX -> if (appLocation.startsWith(LinuxPackageRoot)) InstallChannel.DEB else InstallChannel.UNKNOWN
    }

    private fun installedWithHomebrew(cask: String) = caskrooms.any { pathExists("$it/$cask") }

    private fun installedWithScoop(app: String) =
        appLocation.replace('/', '\\').contains("\\scoop\\apps\\$app\\", ignoreCase = true)

    private suspend fun listedByWinget(id: String): Boolean = runSuspendCatching {
        val listing = executor.executeWithin(
            command = listOf("winget", "list", "--id", id, "--exact"),
            timeout = CommandTimeouts.LISTING,
        )
        listing.isSuccess && listing.stdout.contains(id, ignoreCase = true)
    }.getOrDefault(false)

    private companion object {
        const val LinuxPackageRoot = "/opt/taxilane"
        const val CURRENT_CASK = "taxilane"
        const val CURRENT_SCOOP_APP = "taxilane"
    }
}
