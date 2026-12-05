package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.executor.CommandTimeouts
import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.model.AvdFailure
import app.luxion.shogunai.domain.model.AvdProblem
import app.luxion.shogunai.domain.model.runSuspendCatching
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths
import java.security.MessageDigest
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.path.writeText

class AvdFolders(
    private val executor: ShellCommandExecutor,
    private val environmentVariable: (String) -> String?,
    private val userHome: String,
    private val osName: String,
) {

    val home: Path
        get() {
            val avdHome = environmentVariable("ANDROID_AVD_HOME").nonBlank()
            if (avdHome != null) return Paths.get(avdHome)
            val parent = environmentVariable("ANDROID_EMULATOR_HOME").nonBlank() ?: environmentVariable("ANDROID_USER_HOME").nonBlank()
            return if (parent != null) Paths.get(parent, AVD_FOLDER) else Paths.get(userHome, ".android", AVD_FOLDER)
        }

    fun cloneName(base: String, worktreePath: String): String = base + WORKTREE_AVD_MARKER + worktreeKey(worktreePath)

    suspend fun clone(base: String, worktreePath: String): String {
        val name = cloneName(base, worktreePath)
        if (home.resolve("$name$INI").exists()) return name
        val baseIni = home.resolve("$base$INI")
        if (!baseIni.exists()) throw AvdFailure(AvdProblem.FolderMissing(base, baseIni.toString()))
        val baseLines = baseIni.readLines()
        val declared = baseLines.valueOf(PATH_KEY)
        val source = if (declared != null) Paths.get(declared) else home.resolve("$base$AVD_SUFFIX")
        if (!source.isDirectory()) throw AvdFailure(AvdProblem.FolderMissing(base, source.toString()))
        val target = home.resolve("$name$AVD_SUFFIX")
        val ini = home.resolve("$name$INI")
        try {
            deleteTree(target)
            copy(base, source, target)
            removeLocks(target)
            renameInConfig(target.resolve(CONFIG_INI), name)
            ini.writeText(cloneIni(baseLines, name, target).joinToString("\n", postfix = "\n"))
        } catch (error: IOException) {
            discard(target, ini)
            throw AvdFailure(AvdProblem.CloneFailed(base, error.toString()))
        } catch (error: AvdFailure) {
            discard(target, ini)
            throw error
        }
        return name
    }

    fun worktreeAvds(worktreePath: String): List<String> {
        val suffix = WORKTREE_AVD_MARKER + worktreeKey(worktreePath)
        val names = Files.list(home.takeIf { it.isDirectory() } ?: return emptyList()).use { entries ->
            entries.toList().map { it.name }
        }
        return names.filter { it.endsWith(INI) || it.endsWith(AVD_SUFFIX) }
            .map { it.removeSuffix(INI).removeSuffix(AVD_SUFFIX) }
            .filter { it.endsWith(suffix) }
            .distinct()
            .sorted()
    }

    fun delete(name: String) {
        if (!isWorktreeAvd(name)) throw AvdFailure(AvdProblem.DeleteFailed(name, "it isn't an AVD made for a worktree"))
        try {
            deleteTree(home.resolve("$name$INI"))
            deleteTree(home.resolve("$name$AVD_SUFFIX"))
        } catch (error: IOException) {
            throw AvdFailure(AvdProblem.DeleteFailed(name, error.toString()))
        }
    }

    private suspend fun copy(base: String, source: Path, target: Path) {
        if (!osName.startsWith("Mac", ignoreCase = true)) {
            copyTree(source, target)
            return
        }
        val command = listOf("cp", "-c", "-R", source.toString(), target.toString())
        val result = try {
            executor.executeWithin(command, CommandTimeouts.INSTALL)
        } catch (error: CommandExecutionException) {
            throw AvdFailure(AvdProblem.CloneFailed(base, error.message))
        }
        if (!result.isSuccess) throw AvdFailure(AvdProblem.CloneFailed(base, result.stderr.trim()))
    }

    private fun copyTree(source: Path, target: Path) {
        walk(source).forEach { path ->
            val destination = target.resolve(source.relativize(path).toString())
            if (path.isDirectory()) Files.createDirectories(destination) else Files.copy(path, destination)
        }
    }

    private fun removeLocks(target: Path) {
        walk(target).filter { it.name.endsWith(LOCK_SUFFIX) }.forEach(::deleteTree)
    }

    private fun renameInConfig(config: Path, name: String) {
        if (!config.exists()) return
        val renamed = config.readLines().map { line ->
            val key = RENAMED_CONFIG_KEYS.firstOrNull { line.startsWith("$it=") }
            if (key != null) "$key=$name" else line
        }
        config.writeText(renamed.joinToString("\n", postfix = "\n"))
    }

    private fun cloneIni(baseLines: List<String>, name: String, target: Path): List<String> {
        val kept = baseLines.filterNot { it.startsWith("$PATH_KEY=") || it.startsWith("$RELATIVE_PATH_KEY=") || it.isBlank() }
        return kept + "$PATH_KEY=$target" + "$RELATIVE_PATH_KEY=$AVD_FOLDER/$name$AVD_SUFFIX"
    }

    private fun discard(vararg paths: Path) {
        paths.forEach { runSuspendCatching { deleteTree(it) } }
    }

    private fun deleteTree(path: Path) {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return
        walk(path).sortedDescending().forEach(Files::deleteIfExists)
    }

    private fun walk(root: Path): List<Path> =
        try {
            Files.walk(root).use { paths -> paths.toList() }
        } catch (error: UncheckedIOException) {
            throw IOException(error.message, error.cause)
        }

    private fun List<String>.valueOf(key: String): String? {
        val line = firstOrNull { it.startsWith("$key=") } ?: return null
        return line.substringAfter('=').trim().nonBlank()
    }

    private fun String?.nonBlank(): String? = this?.takeIf { it.isNotBlank() }

    companion object {
        const val WORKTREE_AVD_MARKER = "__shogun_"
        private const val AVD_FOLDER = "avd"
        private const val INI = ".ini"
        private const val AVD_SUFFIX = ".avd"
        private const val LOCK_SUFFIX = ".lock"
        private const val CONFIG_INI = "config.ini"
        private const val PATH_KEY = "path"
        private const val RELATIVE_PATH_KEY = "path.rel"
        private const val FOLDER_NAME_LENGTH = 40
        private const val HASH_LENGTH = 8
        private val RENAMED_CONFIG_KEYS = listOf("AvdId", "avd.ini.displayname")
        private val NAME_UNSAFE = Regex("[^A-Za-z0-9._-]")

        fun isWorktreeAvd(name: String): Boolean = WORKTREE_AVD_MARKER in name

        fun worktreeKey(worktreePath: String): String {
            val trimmed = worktreePath.trimEnd('/', '\\')
            val folder = trimmed.substringAfterLast('/').substringAfterLast('\\').replace(NAME_UNSAFE, "_").take(FOLDER_NAME_LENGTH)
            val hash = MessageDigest.getInstance("SHA-256").digest(trimmed.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(HASH_LENGTH)
            return "${folder}_$hash"
        }
    }
}
