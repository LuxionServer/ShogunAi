package app.luxion.shogunai.cli.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidCliEndToEndTest {

    private val sandbox = Sandbox()
    private val arguments = sandbox.root.resolve("android-arguments.txt")

    init {
        if (Sandbox.isWindows) {
            sandbox.write(sandbox.pathFolder, "android.cmd", "@echo off\r\necho %* > \"$arguments\"\r\necho 9.9.9\r\n")
        } else {
            sandbox.write(sandbox.pathFolder, "android", "#!/bin/sh\necho \"$@\" > '$arguments'\necho 9.9.9\n").toFile().setExecutable(true)
        }
    }

    @AfterTest
    fun cleanUp() = sandbox.close()

    private fun state(): Map<String, JsonElement> =
        Json.parseToJsonElement(sandbox.shogunSucceeds(sandbox.home, "android", "--json").output).jsonObject

    @Test
    fun `shows the android cli found on the path, read without metrics, and keeps metrics off until turned on`() {
        val shown = state()

        assertEquals(true, shown.getValue("installed").jsonPrimitive.boolean)
        assertEquals("9.9.9", shown.getValue("version").jsonPrimitive.content)
        assertEquals(false, shown.getValue("metrics").jsonPrimitive.boolean)
        assertEquals("--no-metrics --version", Files.readString(arguments).trim())

        sandbox.shogunSucceeds(sandbox.home, "android", "metrics", "on")
        assertEquals(true, state().getValue("metrics").jsonPrimitive.boolean)

        sandbox.shogunSucceeds(sandbox.home, "android", "metrics", "off")
        assertEquals(false, state().getValue("metrics").jsonPrimitive.boolean)
    }
}
