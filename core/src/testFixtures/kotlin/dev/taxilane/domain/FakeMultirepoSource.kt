package dev.taxilane.domain

import dev.taxilane.domain.io.MultirepoSource
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.MultirepoDeclaration

class FakeMultirepoSource(
    declarations: Map<String, MultirepoDeclaration> = emptyMap(),
    known: List<String> = declarations.keys.toList(),
    var approveAll: Boolean = true,
) : MultirepoSource {

    val declarations = declarations.toMutableMap()
    val known = known.toMutableList()
    val unreadable = mutableMapOf<String, Exception>()
    val approvals = mutableMapOf<String, String>()
    val agents = mutableMapOf<String, AgentLaunchConfig>()
    val legacyNamed = mutableSetOf<String>()

    override fun read(folder: String): MultirepoDeclaration? {
        unreadable[folder]?.let { throw it }
        return declarations[folder]
    }

    override fun write(folder: String, declaration: MultirepoDeclaration) {
        declarations[folder] = declaration
        legacyNamed.remove(folder)
    }

    override fun delete(folder: String) {
        declarations.remove(folder)
        legacyNamed.remove(folder)
    }

    override fun readsLegacyName(folder: String): Boolean = folder in legacyNamed

    override fun knownFolders(): List<String> = known.toList()

    override fun remember(folder: String) {
        if (folder !in known) known += folder
    }

    override fun forget(folder: String) {
        known.remove(folder)
        approvals.remove(folder)
        agents.remove(folder)
    }

    override fun isApproved(folder: String, subject: String): Boolean = approveAll || approvals[folder] == subject

    override fun approve(folder: String, subject: String) {
        approvals[folder] = subject
    }

    override fun agent(folder: String): AgentLaunchConfig? = agents[folder]

    override fun setAgent(folder: String, agent: AgentLaunchConfig) {
        agents[folder] = agent
    }
}
