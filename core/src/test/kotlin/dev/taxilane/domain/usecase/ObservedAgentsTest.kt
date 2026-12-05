package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.ObservedAgent
import dev.taxilane.domain.model.RunningAgent
import kotlin.test.Test
import kotlin.test.assertEquals

class ObservedAgentsTest {
    private val login = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-1", "feature/login")
    private val search = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-2", "feature/search")

    @Test
    fun `each detected agent becomes an observation with its runner and focus`() {
        val detected = mapOf(
            login.worktreePath to listOf(
                RunningAgent("claude", AgentState.BLOCKED, herdrPaneId = "w1:p1", stateSource = AgentStateSource.HERDR, focusedInRunner = true),
                RunningAgent("codex", AgentState.WORKING, stateSource = AgentStateSource.ORCA),
            ),
            search.worktreePath to listOf(RunningAgent("gemini", AgentState.DONE, stateSource = AgentStateSource.CLAUDE_CODE)),
            "/home/dev/elsewhere" to listOf(RunningAgent("claude", AgentState.WORKING)),
        )

        assertEquals(
            listOf(
                ObservedAgent(login, "claude", "Claude", AgentState.BLOCKED, AgentRunner.HERDR, focused = true),
                ObservedAgent(login, "codex", "Codex", AgentState.WORKING, AgentRunner.ORCA),
                ObservedAgent(search, "gemini", "Gemini", AgentState.DONE, null),
            ),
            observedAgents(listOf(login, search), detected),
        )
    }

    @Test
    fun `a worktree without agents observes nothing`() {
        assertEquals(emptyList(), observedAgents(listOf(login), emptyMap()))
    }
}
