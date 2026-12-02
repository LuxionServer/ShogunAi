package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.FakeShellCommandExecutor
import app.luxion.shogunai.domain.FakeShellCommandExecutor.Companion.failure
import app.luxion.shogunai.domain.FakeShellCommandExecutor.Companion.success
import app.luxion.shogunai.domain.model.BackgroundShell
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaudeBackgroundShellsTest {

    private val snapshot = "/bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1700000000000-abc123.sh 2>/dev/null || true " +
        "&& \\builtin setopt NO_EXTENDED_GLOB 2>/dev/null || true"

    private fun shell(command: String) = "$snapshot && eval '$command' < /dev/null && pwd -P >| /tmp/claude-1a2b-cwd"

    private val psOutput = """
          500 ${shell("./gradlew test")}
          500 java -jar /home/dev/.maestro/lib/maestro.jar mcp
          500 caffeinate -i -t 300
          501 ${shell("npm run build")}
          502 ${shell("sleep 30")}
            1 /sbin/launchd
        garbage line
    """.trimIndent()

    @Test
    fun `only shell-snapshot children of the given claude processes are background shells`() {
        val shells = parseBackgroundShells(psOutput, setOf(500L, 501L))

        assertEquals(
            mapOf(500L to listOf(BackgroundShell("./gradlew test")), 501L to listOf(BackgroundShell("npm run build"))),
            shells,
        )
    }

    @Test
    fun `a claude process whose only children are servers and caffeinate has no background shell`() {
        val output = "500 java -jar maestro.jar mcp\n500 caffeinate -i\n500 /bin/zsh -c ./gradlew :desktopApp:hotMcpServer"

        assertTrue(parseBackgroundShells(output, setOf(500L)).isEmpty())
    }

    @Test
    fun `quotes escaped inside the command are restored`() {
        assertEquals("git commit -m 'fix it'", backgroundCommand(shell("git commit -m '\\''fix it'\\''")))
    }

    @Test
    fun `a command line without the usual redirection ends with its quoted argument`() {
        assertEquals("./gradlew build", backgroundCommand("$snapshot && eval './gradlew build'"))
    }

    @Test
    fun `an unquoted command is read as it is`() {
        val line = "$snapshot && eval /home/dev/scripts/merge-when-green.sh < /dev/null && pwd -P >| /tmp/claude-9d03-cwd"

        assertEquals("/home/dev/scripts/merge-when-green.sh", backgroundCommand(line))
        assertEquals("'", backgroundCommand("$snapshot && eval ' < /dev/null"))
        assertEquals("'unbalanced", backgroundCommand("$snapshot && eval 'unbalanced < /dev/null"))
    }

    @Test
    fun `a shell without eval or with an empty command has no command`() {
        assertNull(backgroundCommand(snapshot))
        assertNull(backgroundCommand(shell("  ")))
    }

    @Test
    fun `the listing runs ps once with the parent and command columns`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = psOutput) }

        val shells = ClaudeBackgroundShells(executor).of(setOf(502L))

        assertEquals(mapOf(502L to listOf(BackgroundShell("sleep 30"))), shells)
        assertEquals(listOf(listOf("ps", "-A", "-o", "ppid=,command=")), executor.executedCommands)
    }

    @Test
    fun `no claude process lists nothing`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = psOutput) }

        assertTrue(ClaudeBackgroundShells(executor).of(emptySet()).isEmpty())
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `a failing listing reports no background shell`() = runTest {
        val failing = ClaudeBackgroundShells(FakeShellCommandExecutor { failure(it) })
        val throwing = ClaudeBackgroundShells(FakeShellCommandExecutor { error("cannot start ps") })

        assertTrue(failing.of(setOf(500L)).isEmpty())
        assertTrue(throwing.of(setOf(500L)).isEmpty())
    }

    @Test
    fun `hasAny tells whether one claude process has background shells`() = runTest {
        val shells = ClaudeBackgroundShells(FakeShellCommandExecutor { success(it, stdout = psOutput) })

        assertTrue(shells.hasAny(500L))
        assertFalse(shells.hasAny(503L))
    }
}
