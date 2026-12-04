package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.AgentState
import app.luxion.shogunai.domain.model.AgentStateSource
import app.luxion.shogunai.domain.model.RunnerId
import app.luxion.shogunai.domain.model.RunningAgent
import app.luxion.shogunai.ui.components.AgentIndicatorModel
import app.luxion.shogunai.ui.components.AgentPhase
import app.luxion.shogunai.ui.i18n.Strings
import java.time.Instant

data class AgentFocusTarget(val agent: String, val runner: RunnerId, val herdrPaneId: String? = null)

fun AgentState?.phase(): AgentPhase = if (this == null) AgentPhase.RUNNING else knownPhase(this)

private fun knownPhase(state: AgentState): AgentPhase = when (state) {
    AgentState.BLOCKED -> AgentPhase.NEEDS_YOU
    AgentState.DONE -> AgentPhase.DONE
    AgentState.WORKING -> AgentPhase.WORKING
    AgentState.BACKGROUND -> AgentPhase.BACKGROUND
    AgentState.IDLE -> AgentPhase.IDLE
}

fun RunningAgent.runner(): RunnerId? = when {
    herdrPaneId != null -> RunnerId.HERDR
    stateSource == AgentStateSource.ORCA -> RunnerId.ORCA
    else -> null
}

fun agentFocusTarget(agents: List<RunningAgent>): AgentFocusTarget? =
    byUrgency(agents).firstNotNullOfOrNull { agent ->
        agent.runner()?.let { AgentFocusTarget(agent.name, it, agent.herdrPaneId) }
    }

fun agentIndicator(
    agents: List<RunningAgent>,
    readAt: Instant?,
    now: Instant,
    strings: Strings,
    clickToFocus: Boolean = false,
): AgentIndicatorModel? {
    val sorted = byUrgency(agents)
    val urgent = sorted.firstOrNull() ?: return null
    val target = sorted.firstOrNull { it.runner() != null }?.takeIf { clickToFocus }
    val lines = sorted.flatMap { listOf(agentLine(it, it === target, strings)) + backgroundCommands(it) } +
        stateSource(urgent, strings) +
        listOfNotNull(readAt?.let { strings.agentsUpdated(relativeTime(it, now, strings)) })
    return AgentIndicatorModel(
        phase = urgent.state.phase(),
        label = strings.agentLabel(displayName(urgent.name), urgent.state.phase()),
        moreCount = agents.size - 1,
        tooltip = lines.joinToString("\n"),
        focusable = target != null,
    )
}

private fun byUrgency(agents: List<RunningAgent>): List<RunningAgent> = agents.sortedBy { it.state.phase().ordinal }

private fun agentLine(agent: RunningAgent, focusTarget: Boolean, strings: Strings): String {
    val label = strings.agentLabel(displayName(agent.name), agent.state.phase())
    val runner = agent.runner()
    val located = if (runner == null) label else "$label · ${strings.agentInRunner(runner)}"
    return if (focusTarget) "$located — ${strings.clickToFocus}" else located
}

private fun stateSource(agent: RunningAgent, strings: Strings): String =
    if (agent.state == AgentState.BACKGROUND) strings.backgroundStateSource else strings.agentStateSource(agent.stateSource)

private fun backgroundCommands(agent: RunningAgent): List<String> =
    agent.backgroundShells.mapNotNull { it.command?.let(::shortCommand) }

private fun shortCommand(command: String): String =
    if (command.length <= MAX_COMMAND_LENGTH) command else command.take(MAX_COMMAND_LENGTH - 1) + "…"

private const val MAX_COMMAND_LENGTH = 80

private fun displayName(name: String): String = name.take(1).uppercase() + name.drop(1)
