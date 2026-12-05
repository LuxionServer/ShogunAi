package dev.taxilane.infrastructure

import java.io.IOException
import java.nio.file.Files
import org.junit.Assume.assumeFalse
import kotlin.test.assertFailsWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopAppLauncherTest {

    @Test
    fun `opens the macOS bundle through open`() {
        assertEquals(
            listOf("open", "/Applications/Taxilane.app"),
            appLaunchCommand("/Applications/Taxilane.app/Contents/MacOS/Taxilane", "Mac OS X"),
        )
    }

    @Test
    fun `runs the Windows launcher`() {
        assertEquals(
            listOf("C:\\Program Files\\Taxilane\\Taxilane.exe"),
            appLaunchCommand("C:\\Program Files\\Taxilane\\Taxilane.exe", "Windows 11"),
        )
    }

    @Test
    fun `runs the Linux launcher`() {
        assertEquals(listOf("/opt/taxilane/bin/Taxilane"), appLaunchCommand("/opt/taxilane/bin/Taxilane", "Linux"))
    }

    @Test
    fun `is not available from a Java run`() {
        assertNull(appLaunchCommand("/usr/lib/jvm/java-21/bin/java", "Linux"))
        assertNull(appLaunchCommand("/usr/lib/jvm/java-21/bin/java", "Mac OS X"))
        assertNull(appLaunchCommand("C:\\Java\\bin\\java.exe", "Windows 11"))
        assertNull(appLaunchCommand(null, "Linux"))
    }

    @Test
    fun `reports availability from the running executable`() {
        assertTrue(DesktopAppLauncher({ "/opt/taxilane/bin/Taxilane" }, "Linux").isAvailable())
        assertFalse(DesktopAppLauncher({ "/usr/bin/java" }, "Linux").isAvailable())
    }

    @Test
    fun `launching without a located app fails`() {
        assertFailsWith<IOException> { DesktopAppLauncher(executable = { null }, osName = "Linux").launch() }
    }

    @Test
    fun `launching starts the located app`() {
        assumeFalse(isWindowsHost)
        val folder = Files.createTempDirectory("desktop-app")
        val app = folder.resolve("Taxilane")
        try {
            Files.writeString(app, "#!/bin/sh\nexit 0\n")
            app.toFile().setExecutable(true)

            DesktopAppLauncher(executable = { app.toString() }, osName = "Linux").launch()
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
