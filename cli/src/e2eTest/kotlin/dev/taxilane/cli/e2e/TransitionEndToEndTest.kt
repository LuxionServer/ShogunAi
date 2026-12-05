package dev.taxilane.cli.e2e

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransitionEndToEndTest {

    private val sandbox = Sandbox()

    @AfterTest
    fun cleanUp() = sandbox.close()

    private val notice = "shogun is now taxilane and stops working after January 10, 2027. Run taxilane migrate."

    @Test
    fun `the shogun command warns on standard error and runs taxilane with the same output and exit code`() {
        val repository = sandbox.repository("main-repo")

        val typed = sandbox.shogun(repository, "status", "--json")
        val direct = sandbox.taxilane(repository, "status", "--json")

        assertEquals(direct.stdout, typed.stdout)
        assertEquals(direct.exitCode, typed.exitCode)
        assertTrue(typed.stderr.startsWith("$notice\n") || typed.stderr.startsWith("$notice\r\n"), typed.describe())

        val usage = sandbox.shogun(repository, "migrate", "--force")
        assertEquals(2, usage.exitCode, usage.describe())
        assertTrue(notice in usage.stderr, usage.describe())
    }

    @Test
    fun `a hook run through shogun keeps its input and asks the agent to have it migrated`() {
        val repository = sandbox.repository("main-repo")

        val input = buildJsonObject {
            put("session_id", "abc123")
            put("cwd", repository.toString())
        }

        val result = sandbox.shogun(repository, "hook", "session-start", input = input.toString())

        assertEquals(0, result.exitCode, result.describe())
        assertTrue(notice in result.stderr, result.describe())
        assertTrue("still calls 'shogun'" in result.stdout, result.describe())
    }

    @Test
    fun `a repository with the old file gets the leftovers notice on every command, in JSON mode too`() {
        val repository = sandbox.repository("main-repo")
        sandbox.write(repository, ".shogunai.json", "{}\n")

        val plain = sandbox.taxilane(repository, "status")
        val json = sandbox.taxilane(repository, "status", "--json")

        assertTrue(".shogunai.json" in plain.stderr && "taxilane migrate" in plain.stderr, plain.describe())
        assertTrue(json.stdout.trim().startsWith("{"), json.describe())
        assertTrue(".shogunai.json" in json.stderr, json.describe())

        val check = sandbox.taxilane(repository, "migrate", "--check")
        assertEquals(1, check.exitCode, check.describe())
        val oldFile = "$repository/.shogunai.json".replace('\\', '/')
        assertTrue("$oldFile: renamed to .taxilane.json" in check.stdout.replace('\\', '/'), check.describe())
    }
}
