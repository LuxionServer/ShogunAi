package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.FakeAgentSessionStore
import app.luxion.shogunai.domain.model.AgentSessionRecord
import app.luxion.shogunai.domain.model.AgentState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadAgentActivityUseCaseTest {

    private val worktree = "/home/dev/projects/worktrees/TASK-1"
    private val now = 1_000_000_000L
    private val store = FakeAgentSessionStore()
    private var alive = setOf(10L, 11L)
    private var transcripts = mapOf<String, Long>()

    private fun activity() = ReadAgentActivityUseCase(store, { it in alive }, { transcripts[it] }, { now })

    private fun session(id: String, state: AgentState, pid: Long? = 10, updatedAt: Long = now - 60_000, transcript: String? = null) =
        store.write(worktree, AgentSessionRecord(id, "claude", state, updatedAt, transcript, pid))

    @Test
    fun `one session's state is its effective state while it lives`() {
        val live = AgentSessionRecord("a", "claude", AgentState.DONE, now - 60_000, "/t", pid = 10)
        transcripts = mapOf("/t" to now)

        assertEquals(AgentState.WORKING, activity().stateOf(live))
        assertEquals(AgentState.BLOCKED, activity().stateOf(live.copy(state = AgentState.BLOCKED, transcriptPath = null)))
        assertNull(activity().stateOf(live.copy(pid = 99)))
    }

    @Test
    fun `no sessions means no agent`() {
        assertNull(activity()(worktree))
    }

    @Test
    fun `a session whose process is gone is ignored`() {
        session("a", AgentState.WORKING, pid = 99)

        assertNull(activity()(worktree))
    }

    @Test
    fun `the most active live session decides`() {
        session("a", AgentState.DONE, pid = 10)
        session("b", AgentState.WORKING, pid = 11)

        assertEquals(AgentState.WORKING, activity()(worktree))
    }

    @Test
    fun `blocked outranks done`() {
        session("a", AgentState.DONE, pid = 10)
        session("b", AgentState.BLOCKED, pid = 11)

        assertEquals(AgentState.BLOCKED, activity()(worktree))
    }

    @Test
    fun `a transcript written after a done state means the agent resumed`() {
        session("a", AgentState.DONE, transcript = "/t.jsonl")
        transcripts = mapOf("/t.jsonl" to now)

        assertEquals(AgentState.WORKING, activity()(worktree))
    }

    @Test
    fun `a session without a pid counts while it is recent`() {
        session("a", AgentState.DONE, pid = null, updatedAt = now - 1_000)
        session("b", AgentState.WORKING, pid = null, updatedAt = now - 13 * 60 * 60 * 1_000)

        assertEquals(AgentState.DONE, activity()(worktree))
    }
    @Test
    fun `a done session without a transcript or with an unreadable one stays done`() {
        session("s1", AgentState.DONE)
        assertEquals(AgentState.DONE, activity()(worktree))

        store.write(worktree, AgentSessionRecord("s1", "claude", AgentState.DONE, now - 60_000, "/transcripts/missing.jsonl", 10))
        assertEquals(AgentState.DONE, activity()(worktree))
    }

    @Test
    fun `by default a live process and the transcript file on disk decide`() {
        store.write(worktree, AgentSessionRecord("s1", "claude", AgentState.DONE, now, "/transcripts/missing.jsonl", ProcessHandle.current().pid()))

        assertEquals(AgentState.DONE, ReadAgentActivityUseCase(store)(worktree))
    }

    @Test
    fun `a transcript written before the done state doesn't resume the agent`() {
        transcripts = mapOf("/transcripts/s1.jsonl" to now - 120_000)
        session("s1", AgentState.DONE, transcript = "/transcripts/s1.jsonl")

        assertEquals(AgentState.DONE, activity()(worktree))
    }

    @Test
    fun `a stored background marker reads as done, and as working once the transcript moves on`() {
        val marked = AgentSessionRecord("a", "claude", AgentState.BACKGROUND, now - 60_000, "/t", pid = 10)

        assertEquals(AgentState.DONE, activity().stateOf(marked))
        transcripts = mapOf("/t" to now)
        assertEquals(AgentState.WORKING, activity().stateOf(marked))
    }
}
