package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.FakeShellCommandExecutor
import app.luxion.shogunai.domain.HangingShellCommandExecutor
import app.luxion.shogunai.domain.executor.CommandTimeouts
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CliAndroidCliTest {

    private val location = "/home/dev/tools/bin/android"

    @Test
    fun `the cli is located on the path by its name`() {
        val cli = CliAndroidCli(FakeShellCommandExecutor(), findExecutable = { if (it == "android") location else null })

        assertEquals(location, cli.location())
    }

    @Test
    fun `the cli is missing when it is not on the path`() {
        assertNull(CliAndroidCli(FakeShellCommandExecutor(), findExecutable = { null }).location())
    }

    @Test
    fun `the version is read without metrics within the listing limit`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "1.1.16919734\n") }

        val version = CliAndroidCli(executor, findExecutable = { null }).version(location)

        assertEquals("1.1.16919734", version)
        assertEquals(listOf(listOf(location, "--no-metrics", "--version")), executor.executedCommands)
        assertEquals(CommandTimeouts.LISTING, executor.timeouts.getValue(listOf(location, "--no-metrics", "--version")))
    }

    @Test
    fun `lines before the version are skipped`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "Unpacking Android CLI...\n1.2.3\n") }

        assertEquals("1.2.3", CliAndroidCli(executor, findExecutable = { null }).version(location))
    }

    @Test
    fun `output without a version gives no version`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "unknown\n") }

        assertNull(CliAndroidCli(executor, findExecutable = { null }).version(location))
    }

    @Test
    fun `a failed run gives no version`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it) }

        assertNull(CliAndroidCli(executor, findExecutable = { null }).version(location))
    }

    @Test
    fun `a run that times out gives no version`() = runTest {
        val executor = HangingShellCommandExecutor(hangs = { true })

        assertNull(CliAndroidCli(executor, findExecutable = { null }).version(location))
    }
}
