package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.LauncherFiles
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.runSuspendCatching

data class CommandLineToolStatus(
    val state: CommandLineToolState,
    val launcher: String? = null,
    val folder: String? = null,
    val restartNeeded: Boolean = false,
    val canInstall: Boolean = false,
    val installedByApp: Boolean = false,
) {
    val usableByHooks: Boolean
        get() = state == CommandLineToolState.AVAILABLE || (state == CommandLineToolState.INSTALLED_NOT_ON_PATH && restartNeeded)
}

data class CommandLineToolInstallation(val launcher: String, val folder: String, val restartNeeded: Boolean, val folderOnPath: Boolean)

sealed class CommandLineToolError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NotPackaged : CommandLineToolError("This copy of Taxilane isn't an installed app, so it has no launcher to expose")
    class ForeignFile(val path: String) : CommandLineToolError("$path already exists and wasn't created by Taxilane")
    class WriteFailed(val path: String, cause: Throwable) : CommandLineToolError("Could not write $path: ${cause.message}", cause)
}

class CommandLineTool(
    private val os: HostOs,
    private val appLauncher: String?,
    private val home: String,
    private val pathFolders: () -> List<String>,
    private val userBinFolders: List<String>,
    private val findTaxilane: () -> String?,
    private val files: LauncherFiles,
    private val userPath: UserPathEntries,
    private val transitionCommand: String? = null,
) {
    private val separator = if (os == HostOs.WINDOWS) "\\" else "/"
    private val windowsFolder = "$home\\.taxilane\\bin"
    private val legacyWindowsFolder = "$home\\${LegacyNames.USER_FOLDER}\\bin"
    private var legacyPathEntryRemoved = false

    suspend fun status(): CommandLineToolStatus {
        val canInstall = appLauncher != null
        val owned = ownedLauncher()
        if (owned != null && owned.target?.let(files::exists) != true) {
            return CommandLineToolStatus(CommandLineToolState.BROKEN, owned.path, folderOf(owned.path), canInstall = canInstall, installedByApp = true)
        }
        val found = if (owned != null) owned.path else findTaxilane()
        if (found == null) return CommandLineToolStatus(CommandLineToolState.MISSING, canInstall = canInstall)
        val folder = folderOf(found)
        if (isOnPath(folder)) return CommandLineToolStatus(CommandLineToolState.AVAILABLE, found, folder, canInstall = canInstall, installedByApp = owned != null)
        val restartNeeded = os == HostOs.WINDOWS && userPath.contains(folder)
        return CommandLineToolStatus(CommandLineToolState.INSTALLED_NOT_ON_PATH, found, folder, restartNeeded, canInstall, installedByApp = owned != null)
    }

    suspend fun install(): Result<CommandLineToolInstallation> = runSuspendCatching {
        val launcher = appLauncher ?: throw CommandLineToolError.NotPackaged()
        if (os == HostOs.WINDOWS) installShim(launcher) else installLink(launcher)
    }

    suspend fun remove(): Result<Unit> = runSuspendCatching {
        val owned = ownedLauncher() ?: return@runSuspendCatching
        runSuspendCatching { files.delete(owned.path) }.getOrElse { throw CommandLineToolError.WriteFailed(owned.path, it) }
        if (os == HostOs.WINDOWS) userPath.remove(folderOf(owned.path))
    }

    fun legacyLauncher(): String? =
        if (os == HostOs.WINDOWS) legacyWindowsLauncher() else legacyLinks().firstOrNull()

    suspend fun replaceLegacyLauncher(): Result<Unit> = runSuspendCatching {
        if (os == HostOs.WINDOWS) {
            install().getOrThrow()
            val shim = "$windowsFolder\\${LegacyNames.COMMAND}.cmd"
            val transition = transitionCommand?.let(files::readText)
            if (transition != null) files.writeText(shim, transition) else if (legacyWindowsLauncher() == shim) files.delete(shim)
            userPath.remove(legacyWindowsFolder)
            legacyPathEntryRemoved = true
        } else {
            install().getOrThrow()
            legacyLinks().forEach { link ->
                files.delete(link)
                transitionCommand?.let {
                    files.makeExecutable(it)
                    files.createLink(it, link)
                }
            }
        }
    }

    private fun legacyWindowsLauncher(): String? {
        val shim = "$windowsFolder\\${LegacyNames.COMMAND}.cmd"
        return when {
            !legacyPathEntryRemoved && isOnPath(legacyWindowsFolder) -> legacyWindowsFolder
            files.readText(shim)?.contains(LegacyNames.WINDOWS_SHIM_MARKER) == true -> shim
            else -> null
        }
    }

    private fun legacyLinks(): List<String> =
        (linkFolders() + "$home/.local/bin").distinct().map { "$it/${LegacyNames.COMMAND}" }.filter { link ->
            files.linkTarget(link)?.let { it.substringAfterLast('/').startsWith(LegacyNames.MAC_APP_LAUNCHER, ignoreCase = true) } == true
        }

    private fun installLink(launcher: String): CommandLineToolInstallation {
        val folder = linkFolders().firstOrNull { files.isWritableFolder(it) && isOnPath(it) } ?: "$home/.local/bin"
        val link = "$folder/taxilane"
        if (files.exists(link) || files.linkTarget(link) != null) {
            if (!isOwnLink(link)) throw CommandLineToolError.ForeignFile(link)
        }
        runSuspendCatching { files.createLink(launcher, link) }.getOrElse { throw CommandLineToolError.WriteFailed(link, it) }
        return CommandLineToolInstallation(link, folder, restartNeeded = false, folderOnPath = isOnPath(folder))
    }

    private suspend fun installShim(launcher: String): CommandLineToolInstallation {
        val shim = "$windowsFolder\\taxilane.cmd"
        val installFolder = launcher.substringBeforeLast('\\')
        if (files.exists(shim) && files.readText(shim)?.contains(ShimMarker) != true) throw CommandLineToolError.ForeignFile(shim)
        val body = "@\"$installFolder\\runtime\\bin\\java.exe\" -cp \"$installFolder\\app\\*\" $ShimMarker %*\r\n"
        runSuspendCatching { files.writeText(shim, body) }.getOrElse { throw CommandLineToolError.WriteFailed(shim, it) }
        if (!userPath.contains(windowsFolder)) userPath.add(windowsFolder)
        return CommandLineToolInstallation(shim, windowsFolder, restartNeeded = true, folderOnPath = isOnPath(windowsFolder))
    }

    private fun linkFolders(): List<String> = userBinFolders

    private class OwnedLauncher(val path: String, val target: String?)

    private fun ownedLauncher(): OwnedLauncher? =
        if (os == HostOs.WINDOWS) ownedShim()
        else (linkFolders() + "$home/.local/bin").distinct().firstNotNullOfOrNull { ownedLink("$it/taxilane") }

    private fun ownedShim(): OwnedLauncher? {
        val shim = "$windowsFolder\\taxilane.cmd"
        val body = files.readText(shim)?.takeIf { it.contains(ShimMarker) } ?: return null
        return OwnedLauncher(shim, windowsJava(body))
    }

    private fun ownedLink(link: String): OwnedLauncher? {
        val target = files.linkTarget(link)?.takeIf { it.substringAfterLast('/') == AppLauncherName } ?: return null
        return OwnedLauncher(link, target)
    }

    private fun isOwnLink(link: String): Boolean = ownedLink(link) != null

    private fun windowsJava(body: String): String? = Regex("@\"([^\"]+java\\.exe)\"").find(body)?.let { it.groupValues[1] }

    private fun isOnPath(folder: String): Boolean {
        val wanted = normalize(folder)
        return pathFolders().any { normalize(it) == wanted }
    }

    private fun normalize(folder: String): String {
        val trimmed = folder.trimEnd('/', '\\')
        return if (os == HostOs.WINDOWS) trimmed.replace('/', '\\').lowercase() else trimmed
    }

    private fun folderOf(path: String): String = path.substringBeforeLast(separator)

    private companion object {
        const val AppLauncherName = "Taxilane"
        const val ShimMarker = "dev.taxilane.MainKt"
    }
}
