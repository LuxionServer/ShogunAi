package dev.taxilane.domain.io

import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup

interface AgentRunner {

    val id: RunnerId

    fun isInstalled(): Boolean

    suspend fun openWorktree(config: ProjectConfig, worktree: Worktree, agent: AgentLaunchConfig = config.agentLaunchConfig): Result<RunnerOpening>

    suspend fun openGroup(group: WorktreeGroup): Result<List<GroupRunnerOpening>>

    suspend fun openMultirepoAgent(multirepo: Multirepo): Result<RunnerOpening>
}
