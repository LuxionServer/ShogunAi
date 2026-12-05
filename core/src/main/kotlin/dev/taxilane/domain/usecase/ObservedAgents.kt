package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.ObservedAgent
import dev.taxilane.domain.model.RunningAgent

fun observedAgents(worktrees: List<NotifiedWorktree>, detected: Map<String, List<RunningAgent>>): List<ObservedAgent> =
    worktrees.flatMap { worktree ->
        detected[worktree.worktreePath].orEmpty().map { agent ->
            ObservedAgent(worktree, agent.name, agentDisplayName(agent.name), agent.state, runnerOf(agent), agent.focusedInRunner)
        }
    }

fun agentDisplayName(name: String): String = name.take(1).uppercase() + name.drop(1)

private fun runnerOf(agent: RunningAgent): AgentRunner? = when {
    agent.herdrPaneId != null -> AgentRunner.HERDR
    agent.stateSource == AgentStateSource.ORCA -> AgentRunner.ORCA
    else -> null
}
