package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.HerdrOpening
import dev.taxilane.domain.model.HerdrOutcome
import dev.taxilane.domain.model.HerdrPaneChoice
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.projectDefaultsFor
import dev.taxilane.domain.model.worktreeSessionName
import dev.taxilane.domain.model.runSuspendCatching

class OpenWorktreeInHerdrUseCase(
    private val config: ProjectConfig,
    private val herdr: HerdrClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAgentLauncher = HerdrAgentLauncher(herdr),
) {
    suspend operator fun invoke(
        worktree: Worktree,
        agent: AgentLaunchConfig = config.agentLaunchConfig,
        sessionName: String = worktreeSessionName(projectDefaultsFor(config.baseRepositoryPath).name, worktree),
    ): Result<HerdrOpening> = runSuspendCatching {
        val label = normalizePath(worktree.path).substringAfterLast('/')
        val opening = herdr.openWorktree(config.baseRepositoryPath, worktree.path, label)
        val choice = if (opening.alreadyOpen) {
            launcher.focusLiveAgent(opening.workspaceId, worktree.path, sessionName)?.let { return@runSuspendCatching it }
            launcher.paneForAgent(opening.workspaceId, worktree.path)
        } else {
            HerdrPaneChoice.Split
        }
        if (choice is HerdrPaneChoice.Reuse) {
            return@runSuspendCatching launcher.launch(
                opening.workspaceId, choice.paneId, agent.resolvedCommand(), agent.displayName, HerdrOutcome.STARTED_AGENT, sessionName, worktree.path,
            )
        }
        val environment = resolveEnvironment(config.baseRepositoryPath, worktree.path).getOrThrow()
        val pane = when {
            opening.alreadyOpen -> herdr.splitPane(opening.rootPaneId, worktree.path, environment.variables)
            environment.variables.isEmpty() -> opening.rootPaneId
            else -> herdr.splitPane(opening.rootPaneId, worktree.path, environment.variables)
                .also { herdr.closePane(opening.rootPaneId) }
        }
        if (choice is HerdrPaneChoice.Replace) herdr.closePane(choice.paneId)
        val outcome = if (opening.alreadyOpen) HerdrOutcome.STARTED_AGENT else HerdrOutcome.OPENED
        launcher.launch(opening.workspaceId, pane, agent.resolvedCommand(), agent.displayName, outcome, sessionName, worktree.path)
    }
}
