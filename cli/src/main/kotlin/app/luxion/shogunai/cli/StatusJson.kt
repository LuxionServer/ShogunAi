package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.CustomPoolState
import app.luxion.shogunai.domain.model.BuildTurnState
import app.luxion.shogunai.domain.model.DesktopTurnState
import app.luxion.shogunai.domain.model.AgentState
import app.luxion.shogunai.domain.model.AgentStateSource
import app.luxion.shogunai.domain.model.AgentActivity
import app.luxion.shogunai.domain.model.Divergence
import app.luxion.shogunai.domain.model.ObservedPort
import app.luxion.shogunai.domain.model.PhysicalDevicesState
import app.luxion.shogunai.domain.model.RunningAgent
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeOrigin
import app.luxion.shogunai.domain.model.WorktreeStatus
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class WorktreeEntry(
    val worktree: Worktree,
    val status: WorktreeStatus?,
    val origin: WorktreeOrigin?,
    val statusProblem: String? = null,
    val agents: List<RunningAgent> = emptyList(),
    val desktop: DesktopTurnState = DesktopTurnState(holder = null, waiting = emptyList()),
    val base: String? = null,
    val listeningPorts: List<ObservedPort>? = null,
    val devices: PhysicalDevicesState? = null,
    val pools: List<CustomPoolState> = emptyList(),
    val builds: BuildTurnState = BuildTurnState.EMPTY,
)

val WorktreeOrigin.label: String
    get() = when (this) {
        WorktreeOrigin.SHOGUNAI -> "shogunai"
        WorktreeOrigin.CLAUDE_CODE -> "claude-code"
        WorktreeOrigin.HERDR -> "herdr"
        WorktreeOrigin.ORCA -> "orca"
        WorktreeOrigin.OTHER -> "other"
    }

fun statusJson(repository: String, mainBranch: String?, entries: List<WorktreeEntry>): JsonObject = buildJsonObject {
    put("repository", repository)
    put("mainBranch", mainBranch)
    put("worktrees", buildJsonArray { entries.forEach { add(worktreeJson(it)) } })
}

private fun worktreeJson(entry: WorktreeEntry): JsonObject = buildJsonObject {
    val worktree = entry.worktree
    put("path", worktree.path)
    put("branch", worktree.branch)
    put("head", worktree.head)
    put("main", worktree.isMain)
    put("locked", worktree.isLocked)
    put("folderMissing", worktree.isPrunable)
    put("origin", entry.origin?.label)
    put("base", entry.base)
    put("agents", buildJsonArray { entry.agents.forEach { add(agentJson(it)) } })
    put("status", entry.status?.let(::statusObject).orJsonNull())
    entry.statusProblem?.let { put("statusProblem", it) }
    put("desktop", worktreeDesktopJson(entry.desktop, worktree.path).orJsonNull())
    put("build", worktreeBuildJson(entry.builds, worktree.path).orJsonNull())
    put("devices", worktreeDevicesJson(entry.devices, worktree.path))
    put("pools", worktreePoolsJson(entry.pools, worktree.path))
    put("listeningPorts", entry.listeningPorts?.let { ports -> buildJsonArray { ports.forEach { add(portJson(it)) } } }.orJsonNull())
}

private fun portJson(port: ObservedPort): JsonObject = buildJsonObject {
    put("port", port.port)
    put("process", port.process)
    put("url", port.url)
}

internal fun agentJson(agent: RunningAgent): JsonObject = buildJsonObject {
    put("name", agent.name)
    put("state", agent.state?.let { it.name.lowercase() })
    put("stateSource", agent.stateSource?.let(::sourceLabel))
    put("herdrState", agent.state?.takeIf { agent.stateSource == AgentStateSource.HERDR && it != AgentState.BACKGROUND }?.let { it.name.lowercase() })
    put("background", buildJsonArray { agent.backgroundShells.forEach { add(JsonPrimitive(it.command)) } })
    put("sessions", buildJsonArray {
        agent.sessions.forEach { session ->
            add(buildJsonObject {
                put("name", session.name)
                put("pid", session.pid)
            })
        }
    })
    put("activity", agent.activity?.let(::activityJson).orJsonNull())
}

private fun activityJson(activity: AgentActivity): JsonObject = buildJsonObject {
    put("waitingOn", activity.waitingOn?.let { tool ->
        buildJsonObject {
            put("tool", tool.name)
            put("input", tool.input)
        }
    }.orJsonNull())
    put("prompt", activity.prompt)
    put("lastMessage", activity.lastMessage)
}

private fun sourceLabel(source: AgentStateSource): String = when (source) {
    AgentStateSource.HERDR -> "herdr"
    AgentStateSource.ORCA -> "orca"
    AgentStateSource.CLAUDE_CODE -> "claude-code"
}

private fun statusObject(status: WorktreeStatus): JsonObject = buildJsonObject {
    put("uncommittedChanges", status.uncommittedChanges)
    put("upstream", status.upstream?.let(::divergenceObject).orJsonNull())
    put("mainBranch", status.mainBranch?.let(::divergenceObject).orJsonNull())
    put("base", status.base?.let { divergence ->
        buildJsonObject {
            put("branch", status.baseName)
            put("ahead", divergence.ahead)
            put("behind", divergence.behind)
        }
    }.orJsonNull())
    put("merged", status.isMerged)
    put("lastCommitAt", status.lastCommitAt?.toString())
    put("createdAt", status.createdAt?.toString())
}

internal fun JsonElement?.orJsonNull(): JsonElement = this ?: JsonNull

private fun divergenceObject(divergence: Divergence): JsonObject = buildJsonObject {
    put("ahead", divergence.ahead)
    put("behind", divergence.behind)
}
