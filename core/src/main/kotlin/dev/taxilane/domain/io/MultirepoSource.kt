package dev.taxilane.domain.io

import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.MultirepoDeclaration

interface MultirepoSource {
    fun read(folder: String): MultirepoDeclaration?
    fun write(folder: String, declaration: MultirepoDeclaration)
    fun delete(folder: String)
    fun readsLegacyName(folder: String): Boolean
    fun knownFolders(): List<String>
    fun remember(folder: String)
    fun forget(folder: String)
    fun isApproved(folder: String, subject: String): Boolean
    fun approve(folder: String, subject: String)
    fun agent(folder: String): AgentLaunchConfig?
    fun setAgent(folder: String, agent: AgentLaunchConfig)
}
