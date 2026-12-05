package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HostOs
import dev.taxilane.infrastructure.SystemHostEnvironment
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandLineToolTest {

    private val files = FakeLauncherFiles()
    private val userPath = FakeUserPath()

    private fun unix(
        launcher: String? = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
        path: List<String> = listOf("/usr/bin", "/usr/local/bin"),
        found: String? = null,
        transition: String? = null,
    ) = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = launcher,
        home = "/home/dev",
        pathFolders = { path },
        userBinFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin"),
        findTaxilane = { found ?: files.links.keys.firstOrNull { it.endsWith("/taxilane") } },
        files = files,
        userPath = userPath,
        transitionCommand = transition,
    )

    private fun windows(
        launcher: String? = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\Taxilane.exe",
        path: List<String> = listOf("C:\\Windows"),
        found: String? = null,
        transition: String? = null,
    ) = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = launcher,
        home = "C:\\Users\\dev",
        pathFolders = { path },
        userBinFolders = emptyList(),
        findTaxilane = { found },
        files = files,
        userPath = userPath,
        transitionCommand = transition,
    )

    private fun openedFromDock(found: String? = null): CommandLineTool {
        val shell = FakeShellCommandExecutor {
            FakeShellCommandExecutor.success(it, "__TAXILANE_PATH__/opt/homebrew/bin:/usr/bin:/bin__TAXILANE_PATH__")
        }
        val environment = SystemHostEnvironment(
            HostOs.MACOS,
            mapOf("PATH" to "/usr/bin:/bin:/usr/sbin:/sbin", "SHELL" to "/bin/zsh"),
            "/home/dev",
            shell,
        )
        return CommandLineTool(
            os = HostOs.MACOS,
            appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
            home = "/home/dev",
            pathFolders = { environment.path.folders },
            userBinFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin"),
            findTaxilane = { found },
            files = files,
            userPath = userPath,
        )
    }

    @Test
    fun `is available from the Dock when the login shell PATH has the Homebrew taxilane`() = runTest {
        val status = openedFromDock(found = "/opt/homebrew/bin/taxilane").status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `installs from the Dock into a writable folder on the login shell PATH`() = runTest {
        files.writable += setOf("/opt/homebrew/bin", "/home/dev/.local/bin")

        val installed = openedFromDock().install().getOrThrow()

        assertEquals("/opt/homebrew/bin/taxilane", installed.launcher)
        assertTrue(installed.folderOnPath)
    }

    @Test
    fun `is missing when nothing provides taxilane`() = runTest {
        val status = unix().status()

        assertEquals(CommandLineToolState.MISSING, status.state)
        assertTrue(status.canInstall)
        assertFalse(status.usableByHooks)
    }

    @Test
    fun `is available when taxilane is on PATH, whoever installed it`() = runTest {
        val status = unix(found = "/usr/local/bin/taxilane").status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `is installed but not on PATH when its folder isn't on PATH`() = runTest {
        val status = unix(found = "/home/dev/.local/bin/taxilane").status()

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, status.state)
        assertEquals("/home/dev/.local/bin", status.folder)
        assertFalse(status.usableByHooks)
    }

    @Test
    fun `is broken when the link it created points at an app that is gone`() = runTest {
        files.links["/usr/local/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"

        assertEquals(CommandLineToolState.BROKEN, unix().status().state)
    }

    @Test
    fun `installs a link in a writable folder already on PATH`() = runTest {
        files.writable += setOf("/usr/local/bin", "/home/dev/.local/bin")

        val installed = unix().install().getOrThrow()

        assertEquals("/usr/local/bin/taxilane", installed.launcher)
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", files.links["/usr/local/bin/taxilane"])
        assertTrue(installed.folderOnPath)
    }

    @Test
    fun `falls back to the local bin folder when no folder on PATH is writable`() = runTest {
        val installed = unix().install().getOrThrow()

        assertEquals("/home/dev/.local/bin/taxilane", installed.launcher)
        assertFalse(installed.folderOnPath)
    }

    @Test
    fun `installing twice leaves a single link`() = runTest {
        files.writable += "/usr/local/bin"
        files.others += "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        val tool = unix()

        tool.install().getOrThrow()
        tool.install().getOrThrow()

        assertEquals(listOf("/usr/local/bin/taxilane"), files.links.keys.toList())
    }

    @Test
    fun `never overwrites a taxilane it did not create`() = runTest {
        files.writable += "/usr/local/bin"
        files.others += "/usr/local/bin/taxilane"

        val error = unix().install().exceptionOrNull()

        assertIs<CommandLineToolError.ForeignFile>(error)
    }

    @Test
    fun `reports the path it could not write`() = runTest {
        files.writable += "/usr/local/bin"
        files.failWrites = true

        val error = unix().install().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("/usr/local/bin/taxilane", error.path)
    }

    @Test
    fun `cannot install from a build that is not an installed app`() = runTest {
        val tool = unix(launcher = null)

        assertFalse(tool.status().canInstall)
        assertIs<CommandLineToolError.NotPackaged>(tool.install().exceptionOrNull())
    }

    @Test
    fun `writes a Windows script that runs the bundled runtime and adds its folder to the user PATH`() = runTest {
        val installed = windows().install().getOrThrow()

        val body = files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"]
        assertEquals(
            "@\"C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe\" -cp \"C:\\Users\\dev\\AppData\\Local\\Taxilane\\app\\*\" dev.taxilane.MainKt %*\r\n",
            body,
        )
        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath.entries)
        assertTrue(installed.restartNeeded)
    }

    @Test
    fun `installing on Windows twice adds the folder to PATH once`() = runTest {
        val tool = windows()

        tool.install().getOrThrow()
        tool.install().getOrThrow()

        assertEquals(1, userPath.entries.size)
    }

    @Test
    fun `Windows script is usable by the hooks once its folder is in the user PATH`() = runTest {
        windows().install().getOrThrow()
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"

        val status = windows().status()

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, status.state)
        assertTrue(status.restartNeeded)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `Windows script is available once the running PATH has its folder`() = runTest {
        windows().install().getOrThrow()
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"

        val status = windows(path = listOf("C:\\Windows", "c:\\users\\dev\\.taxilane\\bin\\")).status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
    }

    @Test
    fun `Windows script is broken when the runtime it points at is gone`() = runTest {
        windows().install().getOrThrow()

        assertEquals(CommandLineToolState.BROKEN, windows().status().state)
    }

    @Test
    fun `does not overwrite a Windows script it did not write`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo hi"

        assertIs<CommandLineToolError.ForeignFile>(windows().install().exceptionOrNull())
    }

    @Test
    fun `removes the Windows script and its PATH entry`() = runTest {
        val tool = windows()
        tool.install().getOrThrow()

        tool.remove().getOrThrow()

        assertNull(files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"])
        assertTrue(userPath.entries.isEmpty())
    }

    @Test
    fun `removing leaves a taxilane from another install method untouched`() = runTest {
        files.others += "/opt/homebrew/bin/taxilane"

        unix().remove().getOrThrow()

        assertTrue("/opt/homebrew/bin/taxilane" in files.others)
    }

    @Test
    fun `removes the link it created`() = runTest {
        files.links["/home/dev/.local/bin/taxilane"] = "/opt/taxilane/bin/Taxilane"

        unix().remove().getOrThrow()

        assertTrue(files.links.isEmpty())
    }

    @Test
    fun `reports the Windows script it could not write`() = runTest {
        files.failWrites = true

        val error = windows().install().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd", error.path)
    }

    @Test
    fun `reports the link it could not remove`() = runTest {
        files.links["/home/dev/.local/bin/taxilane"] = "/opt/taxilane/bin/Taxilane"
        files.failWrites = true

        val error = unix().remove().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("/home/dev/.local/bin/taxilane", error.path)
    }
    @Test
    fun `a Windows script that can't be read isn't Taxilane's`() = runTest {
        files.others += "C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"

        assertIs<CommandLineToolError.ForeignFile>(windows().install().exceptionOrNull())
        assertEquals(CommandLineToolState.MISSING, windows().status().state)
    }

    @Test
    fun `a Windows script that doesn't name its runtime is broken`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo dev.taxilane.MainKt"

        assertEquals(CommandLineToolState.BROKEN, windows().status().state)
    }
    @Test
    fun `scripts and links that aren't Taxilane's are found but not owned`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo hi"
        files.links["/usr/local/bin/taxilane"] = "/opt/tools/taxilane/bin/taxilane"
        files.writable += "/usr/local/bin"

        assertEquals(CommandLineToolState.MISSING, windows().status().state)
        assertEquals(false, unix(found = "/usr/local/bin/taxilane").status().installedByApp)
        assertIs<CommandLineToolError.ForeignFile>(unix().install().exceptionOrNull())
        unix().remove().getOrThrow()
        assertEquals("/opt/tools/taxilane/bin/taxilane", files.links["/usr/local/bin/taxilane"])
    }

    @Test
    fun `the shogun link keeps working when the taxilane link can't be created`() = runTest {
        val legacyTarget = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.links["/usr/local/bin/shogun"] = legacyTarget
        files.others += "/usr/local/bin/taxilane"
        files.writable += "/usr/local/bin"
        val transition = "/Applications/Taxilane.app/Contents/app/resources/shogun"

        assertIs<CommandLineToolError.ForeignFile>(unix(transition = transition).replaceLegacyLauncher().exceptionOrNull())
        assertIs<CommandLineToolError.NotPackaged>(unix(launcher = null, transition = transition).replaceLegacyLauncher().exceptionOrNull())

        assertEquals(legacyTarget, files.links["/usr/local/bin/shogun"])
    }

    @Test
    fun `the Windows launcher is no longer legacy right after it was replaced, with the old PATH still in the process`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"
        val tool = windows(path = listOf("C:\\Windows", "C:\\Users\\dev\\.shogunai\\bin"))

        tool.replaceLegacyLauncher().getOrThrow()

        assertNull(tool.legacyLauncher())
    }

    @Test
    fun `the shogun link ShogunAi created is turned into the transition command next to a taxilane link`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.writable += "/usr/local/bin"
        val transition = "/Applications/Taxilane.app/Contents/app/resources/shogun"
        val tool = unix(transition = transition)

        assertEquals("/usr/local/bin/shogun", tool.legacyLauncher())
        tool.replaceLegacyLauncher().getOrThrow()

        assertEquals(transition, files.links["/usr/local/bin/shogun"])
        assertTrue(transition in files.executables)
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", files.links["/usr/local/bin/taxilane"])
        assertNull(tool.legacyLauncher())
    }

    @Test
    fun `a shogun link that isn't ShogunAi's or the transition command isn't legacy`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/opt/other/runner"

        assertNull(unix().legacyLauncher())
    }

    @Test
    fun `on Linux without the transition command the old link is only removed`() = runTest {
        files.links["/home/dev/.local/bin/shogun"] = "/opt/shogunai/bin/ShogunAi"

        unix(launcher = "/opt/taxilane/bin/Taxilane").replaceLegacyLauncher().getOrThrow()

        assertNull(files.links["/home/dev/.local/bin/shogun"])
        assertEquals("/opt/taxilane/bin/Taxilane", files.links["/home/dev/.local/bin/taxilane"])
    }

    @Test
    fun `the Windows PATH entry of ShogunAi is replaced by the new folder with both commands`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"
        val transition = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\app\\resources\\shogun.cmd"
        files.texts[transition] = "@echo transition"
        val tool = windows(path = listOf("C:\\Windows", "C:\\Users\\dev\\.shogunai\\bin\\"), transition = transition)

        assertEquals("C:\\Users\\dev\\.shogunai\\bin", tool.legacyLauncher())
        tool.replaceLegacyLauncher().getOrThrow()

        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath.entries)
        assertEquals("@echo transition", files.texts["C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"])
        assertTrue(files.texts.getValue("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd").contains("dev.taxilane.MainKt"))
    }

    @Test
    fun `a ShogunAi shim moved with the user folder is legacy and removed without a transition command`() = runTest {
        val shim = "C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"
        files.texts[shim] = "@java -cp app app.luxion.shogunai.MainKt %*"

        assertEquals(shim, windows().legacyLauncher())
        windows().replaceLegacyLauncher().getOrThrow()

        assertNull(files.texts[shim])
        assertNull(windows().legacyLauncher())
    }

    @Test
    fun `replacing without an app to link fails and leaves Windows as it was`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"

        assertIs<CommandLineToolError.NotPackaged>(windows(launcher = null).replaceLegacyLauncher().exceptionOrNull())
        assertEquals(listOf("C:\\Users\\dev\\.shogunai\\bin"), userPath.entries)
    }

    @Test
    fun `replacing on a Windows machine without leftovers only installs taxilane`() = runTest {
        windows().replaceLegacyLauncher().getOrThrow()

        assertEquals(setOf("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"), files.texts.keys)
    }

    @Test
    fun `the transition shogun command already in place isn't legacy`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"] = "@echo transition"

        assertNull(windows().legacyLauncher())
    }
}
