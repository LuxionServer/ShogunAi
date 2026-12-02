package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.io.HerdrClient
import app.luxion.shogunai.domain.model.HerdrOpening
import app.luxion.shogunai.domain.model.HerdrOutcome
import app.luxion.shogunai.domain.model.HerdrPaneChoice
import app.luxion.shogunai.domain.model.Multirepo
import app.luxion.shogunai.domain.model.WorktreeGroup
import app.luxion.shogunai.domain.model.groupMemberSessionName
import app.luxion.shogunai.domain.model.multirepoSessionName
import app.luxion.shogunai.domain.model.sameDirectory
import app.luxion.shogunai.domain.model.runSuspendCatching

sealed interface GroupTarget {
    data class Found(val group: WorktreeGroup) : GroupTarget
    data class Ambiguous(val branches: List<String>) : GroupTarget
    data object Missing : GroupTarget
}

fun findGroup(worktrees: MultirepoWorktrees, target: String): GroupTarget {
    worktrees.group(target)?.let { return GroupTarget.Found(it) }
    val matches = listOf("feature/$target", "fix/$target").mapNotNull(worktrees::group)
    return when (matches.size) {
        0 -> GroupTarget.Missing
        1 -> GroupTarget.Found(matches.single())
        else -> GroupTarget.Ambiguous(matches.map { it.branch })
    }
}

data class GroupOpening(val alias: String, val path: String, val result: Result<HerdrOpening>)

class OpenGroupInHerdrUseCase(
    private val herdr: HerdrClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAgentLauncher = HerdrAgentLauncher(herdr),
) {
    suspend operator fun invoke(group: WorktreeGroup): List<GroupOpening> =
        group.worktrees.map { member ->
            val opening = OpenWorktreeInHerdrUseCase(member.config, herdr, resolveEnvironment, launcher)(
                member.worktree,
                member.config.agentLaunchConfig,
                groupMemberSessionName(member.alias, group.title),
            )
            GroupOpening(member.alias, member.worktree.path, opening)
        }
}

class OpenMultirepoAgentInHerdrUseCase(
    private val herdr: HerdrClient,
    private val launcher: HerdrAgentLauncher = HerdrAgentLauncher(herdr),
) {
    suspend operator fun invoke(multirepo: Multirepo): Result<HerdrOpening> = runSuspendCatching {
        val plain = herdr.listWorkspaces().filter { it.worktreePath == null }.map { it.workspaceId }.toSet()
        val open = herdr.listPanes().firstOrNull { pane ->
            pane.workspaceId in plain && pane.directory != null && sameDirectory(pane.directory, multirepo.folder)
        }
        val agent = multirepo.agent
        val sessionName = multirepoSessionName(multirepo)
        if (open != null) {
            launcher.focusLiveAgent(open.workspaceId, multirepo.folder, sessionName)?.let { return@runSuspendCatching it }
            val pane = when (val choice = launcher.paneForAgent(open.workspaceId, multirepo.folder)) {
                is HerdrPaneChoice.Reuse -> choice.paneId
                is HerdrPaneChoice.Replace -> herdr.splitPane(open.paneId, multirepo.folder, emptyList()).also { herdr.closePane(choice.paneId) }
                HerdrPaneChoice.Split -> herdr.splitPane(open.paneId, multirepo.folder, emptyList())
            }
            return@runSuspendCatching launcher.launch(
                open.workspaceId, pane, agent.resolvedCommand(), agent.displayName, HerdrOutcome.STARTED_AGENT, sessionName, multirepo.folder,
            )
        }
        val opening = herdr.createWorkspace(multirepo.folder, multirepo.name)
        launcher.launch(opening.workspaceId, opening.rootPaneId, agent.resolvedCommand(), agent.displayName, HerdrOutcome.OPENED, sessionName, multirepo.folder)
    }
}
