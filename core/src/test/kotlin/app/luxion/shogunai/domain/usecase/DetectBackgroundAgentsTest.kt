package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.FakeAgentSessionStore
import app.luxion.shogunai.domain.FakeClaudeSessionRegistry
import app.luxion.shogunai.domain.FakeHerdrClient
import app.luxion.shogunai.domain.FakeOrcaClient
import app.luxion.shogunai.domain.FakeShellCommandExecutor
import app.luxion.shogunai.domain.FakeShellCommandExecutor.Companion.failure
import app.luxion.shogunai.domain.FakeShellCommandExecutor.Companion.success
import app.luxion.shogunai.domain.model.AgentSessionRecord
import app.luxion.shogunai.domain.model.AgentState
import app.luxion.shogunai.domain.model.AgentStateSource
import app.luxion.shogunai.domain.model.BackgroundShell
import app.luxion.shogunai.domain.model.ClaudeSession
import app.luxion.shogunai.domain.model.ClaudeSessionStatus
import app.luxion.shogunai.domain.model.HerdrAgent
import app.luxion.shogunai.domain.model.OrcaAgent
import app.luxion.shogunai.domain.model.OrcaWorktree
import app.luxion.shogunai.domain.model.RunningAgent
import app.luxion.shogunai.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DetectBackgroundAgentsTest {

    private val task = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1")
    private val other = Worktree(path = "/home/dev/projects/TASK-2", branch = "feature/TASK-2")
    private val worktrees = listOf(task, other)

    private val lsof = "p500\ncclaude\nfcwd\nn${task.path}\np600\ncclaude\nfcwd\nn${other.path}\np700\nccodex\nfcwd\nn${task.path}"
    private val agents = "500 claude\n600 claude\n700 codex"
    private val gradleShell = "500 /bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1-a.sh && eval './gradlew test' < /dev/null"
    private val gradle = BackgroundShell("./gradlew test")

    private fun executor(children: String = gradleShell, failChildren: Boolean = false) = FakeShellCommandExecutor { command ->
        when {
            command.first() == "lsof" -> success(command, stdout = lsof)
            command.last() == "pid=,comm=" -> success(command, stdout = agents)
            command.last() == "ppid=,command=" -> if (failChildren) failure(command) else success(command, stdout = children)
            else -> success(command)
        }
    }

    private fun record(state: AgentState, pid: Long = 500L) =
        AgentSessionRecord("s1", "claude", state, updatedAt = 10_000L, pid = pid)

    private fun store(vararg records: Pair<String, AgentSessionRecord>) =
        FakeAgentSessionStore(records.groupBy({ it.first }, { it.second }))

    private suspend fun detect(
        executor: FakeShellCommandExecutor = executor(),
        sessionStore: FakeAgentSessionStore? = null,
        herdr: FakeHerdrClient? = null,
        orca: FakeOrcaClient? = null,
        registry: FakeClaudeSessionRegistry? = null,
    ): Map<String, List<RunningAgent>> = DetectRunningAgentsUseCase(
        executor,
        herdr = herdr,
        sessionStore = sessionStore,
        now = { 20_000L },
        hasGitEntry = { false },
        claudeSessions = registry,
        orca = orca?.let { OrcaWorktreeReader(it, userHome = "/home/dev", now = { 1_000L }, canonical = { path -> path }) },
        canonical = { it },
    )(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow()

    private fun claude(agents: Map<String, List<RunningAgent>>, path: String = task.path) = agents.getValue(path).single { it.name == "claude" }

    @Test
    fun `a claude agent the hooks report done with a background shell runs in background`() = runTest {
        val agents = detect(sessionStore = store(task.path to record(AgentState.DONE)))

        assertEquals(
            RunningAgent("claude", AgentState.BACKGROUND, stateSource = AgentStateSource.CLAUDE_CODE, backgroundShells = listOf(gradle)),
            claude(agents),
        )
        assertEquals(RunningAgent("codex"), agents.getValue(task.path).single { it.name == "codex" })
        assertEquals(RunningAgent("claude"), claude(agents, other.path))
    }

    @Test
    fun `an idle claude session in the registry with a background shell runs in background`() = runTest {
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(500, task.path, "task", status = ClaudeSessionStatus.IDLE)))

        val agent = claude(detect(registry = registry))

        assertEquals(AgentState.BACKGROUND, agent.state)
        assertEquals(listOf(gradle), agent.backgroundShells)
    }

    @Test
    fun `Herdr's done is overridden and the pane is kept`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(HerdrAgent("claude", AgentState.DONE, task.path, "w1:p1", focused = true)))

        val agent = claude(detect(herdr = herdr))

        assertEquals(
            RunningAgent("claude", AgentState.BACKGROUND, "w1:p1", AgentStateSource.HERDR, focusedInRunner = true, backgroundShells = listOf(gradle)),
            agent,
        )
    }

    @Test
    fun `Orca's done is overridden and Orca stays the source`() = runTest {
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(task.path, false, listOf(OrcaAgent("claude", AgentState.DONE)))))

        val agent = claude(detect(orca = orca))

        assertEquals(AgentState.BACKGROUND, agent.state)
        assertEquals(AgentStateSource.ORCA, agent.stateSource)
    }

    @Test
    fun `working and blocked agents keep their state and are not listed for background shells`() = runTest {
        listOf(AgentState.WORKING, AgentState.BLOCKED).forEach { state ->
            val executor = executor()

            val agent = claude(detect(executor, sessionStore = store(task.path to record(state))))

            assertEquals(state, agent.state)
            assertTrue(executor.executedCommands.none { it.last() == "ppid=,command=" })
        }
    }

    @Test
    fun `a done agent whose background shell belongs to another claude stays done`() = runTest {
        val agents = detect(sessionStore = store(other.path to record(AgentState.DONE, pid = 600)))

        assertEquals(AgentState.DONE, claude(agents, other.path).state)
    }

    @Test
    fun `a stored background marker without a live shell reads as done`() = runTest {
        val agent = claude(detect(executor(children = ""), sessionStore = store(task.path to record(AgentState.BACKGROUND))))

        assertEquals(AgentState.DONE, agent.state)
    }

    @Test
    fun `a stored background marker with a live shell is in background again`() = runTest {
        val agent = claude(detect(sessionStore = store(task.path to record(AgentState.BACKGROUND))))

        assertEquals(AgentState.BACKGROUND, agent.state)
    }

    @Test
    fun `a failing listing leaves the done state`() = runTest {
        val agent = claude(detect(executor(failChildren = true), sessionStore = store(task.path to record(AgentState.DONE))))

        assertEquals(AgentState.DONE, agent.state)
    }

    @Test
    fun `Herdr's working wins over a done session of the same agent`() = runTest {
        val herdr = FakeHerdrClient(
            agents = listOf(
                HerdrAgent("claude", AgentState.IDLE, task.path, "w1:p1"),
                HerdrAgent("claude", AgentState.WORKING, task.path, "w1:p2"),
            ),
        )

        val agent = claude(detect(herdr = herdr))

        assertEquals(AgentState.WORKING, agent.state)
    }

    @Test
    fun `only the done worktree whose claude has a background shell runs in background`() = runTest {
        val sessions = store(task.path to record(AgentState.DONE), other.path to record(AgentState.DONE, pid = 600))

        val agents = detect(sessionStore = sessions)

        assertEquals(AgentState.BACKGROUND, claude(agents).state)
        assertEquals(AgentState.DONE, claude(agents, other.path).state)
    }
}
