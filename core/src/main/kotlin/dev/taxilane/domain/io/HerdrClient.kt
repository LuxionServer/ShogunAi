package dev.taxilane.domain.io

import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrPane
import dev.taxilane.domain.model.HerdrPaneProcesses
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.domain.model.HerdrWorkspace
import dev.taxilane.domain.model.HerdrWorktreeOpening

interface HerdrClient {

    fun isInstalled(): Boolean = true

    fun location(): String? = null

    suspend fun openWorktree(repository: String, path: String, label: String): HerdrWorktreeOpening

    suspend fun splitPane(paneId: String, cwd: String, environment: List<Pair<String, String>>): String

    suspend fun closePane(paneId: String)

    suspend fun runInPane(paneId: String, command: String)

    suspend fun openWorktreeWorkspaces(repository: String): Map<String, String>

    suspend fun closeWorkspace(workspaceId: String)

    suspend fun listAgents(): List<HerdrAgent>

    suspend fun focusAgent(paneId: String)

    suspend fun createWorkspace(cwd: String, label: String): HerdrWorktreeOpening

    suspend fun listWorkspaces(): List<HerdrWorkspace>

    suspend fun listPanes(workspaceId: String? = null): List<HerdrPane>

    suspend fun focusWorkspace(workspaceId: String)

    suspend fun paneProcesses(paneId: String): HerdrPaneProcesses?

    suspend fun readPane(paneId: String): String? = null

    suspend fun listPlugins(): List<HerdrPlugin>

    suspend fun changePlugins(step: HerdrPluginStep)
}
