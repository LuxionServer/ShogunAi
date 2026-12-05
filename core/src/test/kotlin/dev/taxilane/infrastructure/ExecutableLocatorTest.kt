package dev.taxilane.infrastructure

import dev.taxilane.domain.model.HostOs
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.createFile
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExecutableLocatorTest {

    private fun windows(vararg files: String, extensions: List<String> = listOf(".COM", ".EXE", ".BAT", ".CMD")) = ExecutableLocator(
        HostOs.WINDOWS, "C:\\Users\\dev", { listOf("C:\\Tools") }, null, emptyList(), extensions,
    ) { it in files }

    @Test
    fun `finds a Windows command script by its extension`() {
        assertEquals("C:\\Tools\\taxilane.CMD", windows("C:\\Tools\\taxilane.CMD").find("taxilane"))
    }

    @Test
    fun `finds a Windows executable and honors the extension order`() {
        assertEquals("C:\\Tools\\taxilane.EXE", windows("C:\\Tools\\taxilane.CMD", "C:\\Tools\\taxilane.EXE").find("taxilane"))
    }

    @Test
    fun `uses PATHEXT when the system defines it`() {
        val extensions = listOf(".COM", ".EXE", ".PS1")

        assertEquals("C:\\Tools\\taxilane.PS1", windows("C:\\Tools\\taxilane.PS1", extensions = extensions).find("taxilane"))
        assertNull(windows("C:\\Tools\\taxilane.CMD", extensions = extensions).find("taxilane"))
    }

    @Test
    fun `still finds a name that already has an extension`() {
        assertEquals("C:\\Tools\\code.cmd", windows("C:\\Tools\\code.cmd").find("code.cmd"))
    }

    @Test
    fun `does not try extensions outside Windows`() {
        val locator = ExecutableLocator(HostOs.MACOS, "/home/dev", { listOf("/usr/bin") }, null) { it == "/usr/bin/taxilane.CMD" }

        assertNull(locator.find("taxilane"))
    }

    @Test
    fun `searches only the PATH and the install folders it is given`() {
        val existing = setOf("/opt/homebrew/bin/taxilane", "/home/dev/tools/herdr")
        val locator = ExecutableLocator(HostOs.MACOS, "/home/dev", { listOf("/home/dev/bin") }, userBinFolders = listOf("/home/dev/tools"), isFile = { it in existing })

        assertNull(locator.find("taxilane"))
        assertEquals("/home/dev/tools/herdr", locator.find("herdr"))
        assertEquals(listOf("/home/dev/tools"), locator.userBinFolders())
    }

    @Test
    fun `user bin folders are the usual ones outside Windows and none on Windows`() {
        assertEquals(listOf("/opt/homebrew/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin"), ExecutableLocator(HostOs.MACOS, "/home/dev", { emptyList() }).userBinFolders())
        assertEquals(emptyList(), ExecutableLocator(HostOs.WINDOWS, "C:\\Users\\dev", { emptyList() }).userBinFolders())
    }

    @Test
    fun `built from the host environment, looks in its PATH before the usual install folders`() {
        if (HostOs.current() == HostOs.WINDOWS) return
        val root = createTempDirectory("executable-locator").toRealPath()
        val home = root.resolve("home")
        val tools = root.resolve("tools/bin").createDirectories()
        tools.resolve("example-tool").createFile()
        home.resolve(".local/bin").createDirectories().resolve("example-tool").createFile()
        val environment = SystemHostEnvironment(HostOs.current(), mapOf("PATH" to tools.toString()), home.toString(), loginShell = null)

        assertEquals(tools.resolve("example-tool").toString(), ExecutableLocator(environment).find("example-tool"))
        Files.delete(tools.resolve("example-tool"))
        assertEquals(home.resolve(".local/bin/example-tool").toString(), ExecutableLocator(environment).find("example-tool"))
    }

    @Test
    fun `built from the host environment, takes the Windows folders and extensions from its variables`() {
        val environment = SystemHostEnvironment(
            HostOs.WINDOWS,
            mapOf(
                "LOCALAPPDATA" to "C:\\Users\\dev\\AppData\\Local",
                "ProgramFiles" to "C:\\Program Files",
                "PATHEXT" to ".EXE;.CMD",
            ),
            "C:\\Users\\dev",
            loginShell = null,
        )

        val locator = ExecutableLocator(environment)

        assertEquals("C:\\Users\\dev\\AppData\\Local", locator.localAppData)
        assertEquals(listOf("C:\\Program Files"), locator.programFolders)
        assertEquals(listOf(".EXE", ".CMD"), locator.pathExtensions)
    }
}
