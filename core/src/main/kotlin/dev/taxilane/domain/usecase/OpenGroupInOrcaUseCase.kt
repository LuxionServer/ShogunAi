package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.AGENT_START_SECONDS
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.groupMemberSessionName
import dev.taxilane.domain.model.multirepoSessionName
import dev.taxilane.domain.model.sameDirectory
import dev.taxilane.domain.model.runSuspendCatching
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class GroupOrcaOpening(val alias: String, val path: String, val result: Result<OrcaOpening>)

class OpenGroupInOrcaUseCase(
    private val orca: OrcaClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val naming: ClaudeSessionNaming = ClaudeSessionNaming(),
    private val usesPowerShell: Boolean = HostOs.current().isWindows,
    private val samePath: (String, String) -> Boolean = ::sameDirectory,
    private val timeout: Duration = AGENT_START_SECONDS.seconds,
    private val pollInterval: Duration = 500.milliseconds,
    private val runningEmulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
    private val runningSimulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
) {
    suspend operator fun invoke(group: WorktreeGroup): Result<List<GroupOrcaOpening>> {
        if (!orca.isInstalled()) return Result.failure(WorktreeError.OrcaNotInstalled)
        return Result.success(
            group.worktrees.map { member ->
                val open = OpenWorktreeInOrcaUseCase(
                    member.config,
                    orca,
                    resolveEnvironment,
                    naming,
                    usesPowerShell,
                    samePath,
                    timeout,
                    pollInterval,
                    runningEmulator = { path -> runningEmulator(member.config, path) },
                    runningSimulator = { path -> runningSimulator(member.config, path) },
                )
                val opening = open(member.worktree, member.config.agentLaunchConfig, groupMemberSessionName(member.alias, group.title))
                GroupOrcaOpening(member.alias, member.worktree.path, opening)
            },
        )
    }
}

class OpenMultirepoAgentInOrcaUseCase(
    private val orca: OrcaClient,
    naming: ClaudeSessionNaming = ClaudeSessionNaming(),
    private val samePath: (String, String) -> Boolean = ::sameDirectory,
    timeout: Duration = AGENT_START_SECONDS.seconds,
    pollInterval: Duration = 500.milliseconds,
) {
    private val launcher = OrcaAgentLauncher(orca, naming, samePath, timeout, pollInterval)

    suspend operator fun invoke(multirepo: Multirepo): Result<OrcaOpening> = runSuspendCatching {
        launcher.ensureRunning()
        val folder = multirepo.folder
        val workspace = folderWorkspace(multirepo)
        val agent = multirepo.agent
        val sessionName = multirepoSessionName(multirepo)
        launcher.focusLiveAgent(workspace, folder, sessionName)
            ?: launcher.start(workspace, folder, agent.resolvedCommand(), agent.displayName, sessionName)
    }

    private suspend fun folderWorkspace(multirepo: Multirepo): OrcaWorkspace {
        val rows = orca.agentsByWorktree().filter { samePath(it.path, multirepo.folder) }
        val chosen = rows.firstOrNull { it.agents.isNotEmpty() } ?: rows.firstOrNull()
        if (chosen != null) return chosen.workspace
        if (!multirepo.folderIsRepository) throw WorktreeError.OrcaMultirepoFolderNotOpen(multirepo.folder)
        launcher.registeredRepo(multirepo.folder)
        return OrcaWorkspace.Worktree(multirepo.folder)
    }
}
