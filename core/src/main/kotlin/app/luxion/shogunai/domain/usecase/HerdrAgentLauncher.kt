package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.io.ClaudeSessionRegistry
import app.luxion.shogunai.domain.io.HerdrClient
import app.luxion.shogunai.domain.model.AGENT_START_SECONDS
import app.luxion.shogunai.domain.model.HerdrOpening
import app.luxion.shogunai.domain.model.FolderCommand
import app.luxion.shogunai.domain.model.HerdrPaneChoice
import app.luxion.shogunai.domain.model.HerdrShellDirectory
import app.luxion.shogunai.domain.model.HostOs
import app.luxion.shogunai.domain.model.HerdrOutcome
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.sameDirectory
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class HerdrAgentLauncher(
    private val herdr: HerdrClient,
    private val timeout: Duration = AGENT_START_SECONDS.seconds,
    private val pollInterval: Duration = 500.milliseconds,
    registry: ClaudeSessionRegistry? = null,
    isClaudeProcessAlive: (Long) -> Boolean = ::isLiveClaudeProcess,
    private val usesPowerShell: Boolean = HostOs.current().isWindows,
) {
    private val naming = ClaudeSessionNaming(registry, isClaudeProcessAlive, timeout, pollInterval)

    suspend fun focusLiveAgent(workspaceId: String, folder: String? = null, expectedName: String? = null): HerdrOpening? {
        val pane = herdr.listPanes(workspaceId).firstOrNull { it.hasLiveAgent } ?: return null
        herdr.focusAgent(pane.paneId)
        val sessionName = if (pane.agent == CLAUDE && folder != null) naming.focusedSessionName(folder, expectedName) else null
        return HerdrOpening(HerdrOutcome.FOCUSED, pane.paneId, pane.agent, sessionName)
    }

    suspend fun paneForAgent(workspaceId: String, folder: String): HerdrPaneChoice {
        val pane = herdr.listPanes(workspaceId).singleOrNull() ?: return HerdrPaneChoice.Split
        if (pane.hasLiveAgent || pane.directory?.let { sameDirectory(it, folder) } == false) return HerdrPaneChoice.Split
        val processes = herdr.paneProcesses(pane.paneId)?.takeIf { it.atPrompt } ?: return HerdrPaneChoice.Split
        return when (val shell = processes.shellDirectory) {
            HerdrShellDirectory.Unknown -> if (pane.directory == null) HerdrPaneChoice.Split else HerdrPaneChoice.Reuse(pane.paneId)
            HerdrShellDirectory.Lost -> HerdrPaneChoice.Replace(pane.paneId)
            is HerdrShellDirectory.At ->
                if (sameDirectory(shell.path, folder)) HerdrPaneChoice.Reuse(pane.paneId) else HerdrPaneChoice.Replace(pane.paneId)
        }
    }

    suspend fun launch(
        workspaceId: String,
        paneId: String,
        command: String,
        agent: String,
        outcome: HerdrOutcome,
        sessionName: String? = null,
        folder: String? = null,
    ): HerdrOpening {
        val name = naming.freeName(command, sessionName)
        val named = naming.named(command, name)
        herdr.runInPane(paneId, if (folder == null) named else inFolder(folder, named))
        withTimeoutOrNull(timeout) {
            while (!hasLiveAgent(workspaceId, paneId)) delay(pollInterval)
        } ?: throw WorktreeError.HerdrAgentNotStarted(paneId, named, folder?.takeIf { shellLostFolder(paneId) })
        val confirmed = if (name != null && folder != null) naming.awaitSession(name, folder) else null
        return HerdrOpening(outcome, paneId, agent, confirmed)
    }

    private fun inFolder(folder: String, command: String): String =
        if (usesPowerShell) FolderCommand.powershell(folder, command) else FolderCommand.posix(folder, command)

    private suspend fun shellLostFolder(paneId: String): Boolean =
        herdr.readPane(paneId)?.contains(LOST_FOLDER_OUTPUT, ignoreCase = true) == true

    private suspend fun hasLiveAgent(workspaceId: String, paneId: String): Boolean =
        herdr.listPanes(workspaceId).any { it.paneId == paneId && it.hasLiveAgent }

    private companion object {
        const val CLAUDE = "claude"
        const val LOST_FOLDER_OUTPUT = "current directory no longer exists"
    }
}
