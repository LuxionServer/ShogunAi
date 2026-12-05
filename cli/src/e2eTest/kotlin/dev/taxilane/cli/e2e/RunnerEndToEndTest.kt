package dev.taxilane.cli.e2e

import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RunnerEndToEndTest {

    private val sandbox = Sandbox()
    private val repository = sandbox.repository("main-repo")
    private val worktree = sandbox.root.resolve("main-repo-worktrees/TASK-1")

    init {
        FakeRunners.install(sandbox)
        sandbox.taxilaneSucceeds(repository, "project", "add")
        sandbox.taxilaneSucceeds(repository, "new", "TASK-1")
    }

    @AfterTest
    fun cleanUp() = sandbox.close()

    @Test
    fun `open in Herdr opens the worktree and runs the project's agent in it`() {
        sandbox.taxilaneSucceeds(repository, "open", "TASK-1", "--herdr")

        val calls = FakeRunners.calls(sandbox, "herdr")
        val open = calls.single { it.take(2) == listOf("worktree", "open") }
        assertEquals(repository, open.pathAfter("--cwd"))
        assertEquals(worktree, open.pathAfter("--path"))
        val run = calls.single { it.take(2) == listOf("pane", "run") }
        val changesIntoWorktree = run[3].startsWith("cd -- '") || run[3].startsWith("Set-Location -LiteralPath '")
        assertTrue(changesIntoWorktree && run[3].contains("TASK-1") && run[3].contains(" claude"), run.toString())
    }

    @Test
    fun `open in Herdr twice focuses the agent already running`() {
        sandbox.taxilaneSucceeds(repository, "open", "TASK-1", "--herdr")

        sandbox.taxilaneSucceeds(repository, "open", "TASK-1", "--herdr")

        val calls = FakeRunners.calls(sandbox, "herdr")
        assertEquals(1, calls.count { it.take(2) == listOf("pane", "run") }, calls.toString())
        assertEquals(1, calls.count { it.take(2) == listOf("agent", "focus") }, calls.toString())
    }

    @Test
    fun `open in Orca adds the repository and creates the agent's terminal in the worktree`() {
        sandbox.taxilaneSucceeds(repository, "open", "TASK-1", "--orca")

        val calls = FakeRunners.calls(sandbox, "orca")
        assertEquals(repository, calls.single { it.take(2) == listOf("repo", "add") }.pathAfter("--path"))
        val terminal = calls.single { it.take(2) == listOf("terminal", "create") }
        assertEquals(worktree, Path.of(terminal.after("--worktree").removePrefix("path:")).toRealPath())
        assertTrue(terminal.after("--command").contains("claude"), terminal.toString())
    }

    @Test
    fun `hooks status notices a broken Herdr plugin and install --herdr reinstalls it`() {
        val before = sandbox.taxilaneSucceeds(repository, "hooks", "status").output

        sandbox.taxilaneSucceeds(repository, "hooks", "install", "--herdr", "--yes")

        val after = sandbox.taxilaneSucceeds(repository, "hooks", "status").output
        assertTrue(before.lines().any { it.startsWith("herdr plugin: broken  local:") }, before)
        assertTrue(before.contains("warning: manifest unavailable"), before)
        val changes = FakeRunners.calls(sandbox, "herdr").filter { it.firstOrNull() == "plugin" && it.getOrNull(1) != "list" }
        assertEquals(
            listOf(
                listOf("plugin", "unlink", "taxilane.worktrees"),
                listOf("plugin", "install", "CiroFeliu/Taxilane/integrations/herdr", "--yes"),
            ),
            changes,
        )
        assertTrue(after.lines().any { it.startsWith("herdr plugin: installed  github:") }, after)
    }

    private fun List<String>.after(option: String): String = this[indexOf(option) + 1]

    private fun List<String>.pathAfter(option: String): Path = Path.of(after(option)).toRealPath()
}
