package dev.taxilane.e2e

import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.model.HostOs
import dev.taxilane.infrastructure.ProcessBuilderShellCommandExecutor
import dev.taxilane.infrastructure.SystemHostEnvironment
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.fail

class E2eEnvironment private constructor(val home: File, private val bin: File, val workspace: File) {

    val taxilaneFolder: File get() = home.resolve(".taxilane")

    val claudeSettings: File get() = home.resolve(".claude").resolve("settings.json")

    fun repository(name: String, files: Map<String, String> = emptyMap(), ignored: Map<String, String> = emptyMap()): File {
        val repository = workspace.resolve(name).apply { mkdirs() }
        git(repository, "init", "-b", MAIN_BRANCH)
        write(repository, "README.md", "# $name\n")
        files.forEach { (path, text) -> write(repository, path, text) }
        if (ignored.isNotEmpty()) write(repository, ".gitignore", ignored.keys.joinToString("\n", postfix = "\n"))
        git(repository, "add", "-A")
        git(repository, "commit", "-m", "Start $name")
        ignored.forEach { (path, text) -> write(repository, path, text) }
        return repository
    }

    fun hostEnvironment(): HostEnvironment =
        SystemHostEnvironment(HostOs.current(), System.getenv(), home.absolutePath, loginShell = null, userBinFolders = listOf(bin.absolutePath),
            applicationFolders = listOf(home.resolve("Applications").absolutePath),
            homebrewCaskrooms = listOf(home.resolve("Caskroom").absolutePath))

    fun dockHostEnvironment(): HostEnvironment {
        val loginShell = bin.parentFile.resolve("login-shell")
        val loginPath = (listOf(bin.absolutePath) + System.getenv("PATH").orEmpty().split(File.pathSeparator)).joinToString(File.pathSeparator)
        loginShell.writeText("#!/bin/sh\nprintf '\\n__TAXILANE_PATH__%s__TAXILANE_PATH__\\n' '$loginPath'\n")
        loginShell.setExecutable(true)
        val variables = System.getenv() + mapOf("PATH" to DOCK_PATH, "SHELL" to loginShell.absolutePath)
        return SystemHostEnvironment(
            HostOs.current(),
            variables,
            home.absolutePath,
            ProcessBuilderShellCommandExecutor(path = null),
            userBinFolders = listOf(bin.absolutePath),
            applicationFolders = listOf(home.resolve("Applications").absolutePath),
            homebrewCaskrooms = listOf(home.resolve("Caskroom").absolutePath),
        )
    }

    fun installFakeTaxilane(): File {
        val launcher = bin.resolve(if (isWindows) "taxilane.cmd" else "taxilane")
        launcher.writeText(if (isWindows) "@echo off\r\n" else "#!/bin/sh\n")
        launcher.setExecutable(true)
        return launcher
    }

    fun git(directory: File, vararg arguments: String): String {
        val process = ProcessBuilder(listOf("git") + arguments)
            .directory(directory)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        if (!process.waitFor(GIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            fail("git ${arguments.joinToString(" ")} timed out in $directory")
        }
        if (process.exitValue() != 0) fail("git ${arguments.joinToString(" ")} failed in $directory:\n$output")
        return output.trim()
    }

    private fun write(directory: File, path: String, text: String) {
        directory.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
    }

    companion object {
        const val MAIN_BRANCH = "main"
        const val DOCK_PATH = "/usr/bin:/bin:/usr/sbin:/sbin"
        private const val GIT_TIMEOUT_SECONDS = 30L
        private const val TASK = "./gradlew :desktopApp:desktopE2eTest"
        private val isWindows = System.getProperty("os.name").startsWith("Windows")

        fun prepare(): E2eEnvironment {
            val isolatedHome = System.getProperty("taxilane.e2e.home")
                ?: fail("End-to-end tests run only in their isolated environment: $TASK")
            val home = File(isolatedHome)
            if (File(System.getProperty("user.home")).canonicalFile != home.canonicalFile) {
                fail("user.home isn't the isolated home $isolatedHome: run $TASK")
            }
            val bin = File(System.getProperty("taxilane.e2e.bin"))
            listOf(home, bin).forEach { folder ->
                folder.deleteRecursively()
                folder.mkdirs()
            }
            home.resolve(".gitconfig").writeText(
                """
                [user]
                	name = Taxilane Test
                	email = test@example.com
                [init]
                	defaultBranch = $MAIN_BRANCH
                [commit]
                	gpgsign = false
                """.trimIndent() + "\n",
            )
            val workspace = Files.createTempDirectory("e2e-").toFile().canonicalFile
            return E2eEnvironment(home, bin, workspace)
        }
    }
}
