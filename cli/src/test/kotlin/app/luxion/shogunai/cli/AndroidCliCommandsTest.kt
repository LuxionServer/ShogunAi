package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.FakeAndroidCli
import app.luxion.shogunai.domain.FakeAndroidCliPreferences
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AndroidCliCommandsTest {

    private val out = mutableListOf<String>()
    private val location = "/home/dev/tools/bin/android"

    private suspend fun run(
        command: AndroidCliCommand,
        androidCli: FakeAndroidCli = FakeAndroidCli(),
        preferences: FakeAndroidCliPreferences = FakeAndroidCliPreferences(),
        skills: List<String> = emptyList(),
    ): Int = AndroidCliCommands(androidCli, preferences, { skills }) { out += it }.run(command)

    @Test
    fun `an installed cli shows its version, metrics off and the agents with its skill`() = runTest {
        val exit = run(AndroidCliCommand(), FakeAndroidCli(location, "1.1.16919734"), skills = listOf("/home/dev/.claude/skills"))

        assertEquals(0, exit)
        assertEquals("Android CLI 1.1.16919734 at $location", out[0])
        assertTrue(out[1].startsWith("Metrics: off; ShogunAi passes --no-metrics"), out[1])
        assertEquals("android-cli skill: /home/dev/.claude/skills", out[2])
    }

    @Test
    fun `a cli whose version can't be read is still shown`() = runTest {
        run(AndroidCliCommand(), FakeAndroidCli(location, null))

        assertEquals("Android CLI at $location (couldn't read its version)", out[0])
    }

    @Test
    fun `a missing cli says so, still shows the setting and exits with 0`() = runTest {
        val androidCli = FakeAndroidCli()

        val exit = run(AndroidCliCommand(), androidCli, FakeAndroidCliPreferences(metricsAllowed = true))

        assertEquals(0, exit)
        assertEquals("Android CLI isn't installed (https://developer.android.com/tools/agents/android-cli)", out[0])
        assertTrue(out[1].startsWith("Metrics: on"), out[1])
        assertEquals("android-cli skill: not installed", out[2])
        assertEquals(emptyList(), androidCli.versionReads)
    }

    @Test
    fun `json gives every field in one object`() = runTest {
        run(AndroidCliCommand(json = true), FakeAndroidCli(location, "1.2.3"), skills = listOf("/home/dev/.agents/skills"))

        val json = Json.parseToJsonElement(out.single()).jsonObject
        assertEquals(true, json.getValue("installed").jsonPrimitive.boolean)
        assertEquals(location, json.getValue("path").jsonPrimitive.content)
        assertEquals("1.2.3", json.getValue("version").jsonPrimitive.content)
        assertEquals(false, json.getValue("metrics").jsonPrimitive.boolean)
        assertEquals(listOf("/home/dev/.agents/skills"), json.getValue("skillFolders").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `json of a missing cli has no path or version`() = runTest {
        run(AndroidCliCommand(json = true))

        val json = Json.parseToJsonElement(out.single()).jsonObject
        assertEquals(false, json.getValue("installed").jsonPrimitive.boolean)
        assertEquals(JsonNull, json.getValue("path"))
        assertEquals(JsonNull, json.getValue("version"))
        assertEquals(emptyList(), json.getValue("skillFolders").jsonArray.toList())
    }

    @Test
    fun `metrics are turned on and off`() = runTest {
        val preferences = FakeAndroidCliPreferences()

        run(AndroidCliCommand(metrics = true), preferences = preferences)
        assertTrue(preferences.metricsAllowed)
        assertTrue(out.single().startsWith("Metrics: on"), out.single())

        out.clear()
        run(AndroidCliCommand(metrics = false, json = true), preferences = preferences)
        assertEquals(false, preferences.metricsAllowed)
        assertEquals("""{"metrics":false}""", out.single())
    }

    @Test
    fun `the command and its options are parsed`() {
        assertEquals(ParsedArguments.Command(AndroidCliCommand()), parseArguments(listOf("android")))
        assertEquals(ParsedArguments.Command(AndroidCliCommand(json = true)), parseArguments(listOf("android", "--json")))
        assertEquals(ParsedArguments.Command(AndroidCliCommand(metrics = true)), parseArguments(listOf("android", "metrics", "on")))
        assertEquals(ParsedArguments.Command(AndroidCliCommand(metrics = false, json = true)), parseArguments(listOf("android", "metrics", "off", "--json")))
        assertEquals(ParsedArguments.Command(CliCommand.CommandHelp("android")), parseArguments(listOf("android", "--help")))
    }

    @Test
    fun `wrong arguments are usage errors`() {
        listOf(
            listOf("android", "init") to "unknown subcommand 'init' for 'android', expected metrics",
            listOf("android", "metrics") to "'android metrics' needs on or off",
            listOf("android", "metrics", "maybe") to "'android metrics' needs on or off, got 'maybe'",
            listOf("android", "metrics", "on", "now") to "'android metrics' takes on or off only, got 'now'",
        ).forEach { (arguments, message) ->
            val parsed = parseArguments(arguments)
            assertIs<ParsedArguments.UsageError>(parsed)
            assertEquals(message, parsed.message)
        }
    }
}
