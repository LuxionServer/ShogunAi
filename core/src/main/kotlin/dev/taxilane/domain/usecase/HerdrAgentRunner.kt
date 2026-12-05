package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.HerdrOpening
import dev.taxilane.domain.model.HerdrOutcome
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup

class HerdrAgentRunner(
    private val herdr: HerdrClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAgentLauncher = HerdrAgentLauncher(herdr),
) : AgentRunner {

    override val id: RunnerId = RunnerId.HERDR

    override fun isInstalled(): Boolean = herdr.isInstalled()

    override suspend fun openWorktree(config: ProjectConfig, worktree: Worktree, agent: AgentLaunchConfig): Result<RunnerOpening> =
        OpenWorktreeInHerdrUseCase(config, herdr, resolveEnvironment, launcher)(worktree, agent).map { it.toRunnerOpening() }

    override suspend fun openGroup(group: WorktreeGroup): Result<List<GroupRunnerOpening>> =
        Result.success(
            OpenGroupInHerdrUseCase(herdr, resolveEnvironment, launcher)(group).map { opening ->
                GroupRunnerOpening(opening.alias, opening.path, opening.result.map { it.toRunnerOpening() })
            },
        )

    override suspend fun openMultirepoAgent(multirepo: Multirepo): Result<RunnerOpening> =
        OpenMultirepoAgentInHerdrUseCase(herdr, launcher)(multirepo).map { it.toRunnerOpening() }
}

fun HerdrOpening.toRunnerOpening(): RunnerOpening =
    RunnerOpening(RunnerId.HERDR, outcome.toRunnerOutcome(), paneId, agent, sessionName)

fun HerdrOutcome.toRunnerOutcome(): RunnerOutcome = when (this) {
    HerdrOutcome.OPENED -> RunnerOutcome.OPENED
    HerdrOutcome.STARTED_AGENT -> RunnerOutcome.STARTED_AGENT
    HerdrOutcome.FOCUSED -> RunnerOutcome.FOCUSED
}
