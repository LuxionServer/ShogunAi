package app.luxion.shogunai.domain.model

enum class WorktreeOrigin { SHOGUNAI, CLAUDE_CODE, HERDR, ORCA, OTHER }

enum class AgentState { WORKING, BLOCKED, DONE, IDLE, BACKGROUND }

enum class AgentStateSource { HERDR, ORCA, CLAUDE_CODE }

data class RunningAgent(
    val name: String,
    val state: AgentState? = null,
    val herdrPaneId: String? = null,
    val stateSource: AgentStateSource? = null,
    val sessions: List<ClaudeSessionRef> = emptyList(),
    val activity: AgentActivity? = null,
    val focusedInRunner: Boolean = false,
    val backgroundShells: List<BackgroundShell> = emptyList(),
)

data class BackgroundShell(val command: String?)

data class AgentTool(val name: String, val input: String? = null)

data class AgentActivity(val waitingOn: AgentTool? = null, val prompt: String? = null, val lastMessage: String? = null)

data class ObservedPort(val port: Int, val process: String? = null, val url: String? = null)
