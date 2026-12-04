package app.luxion.shogunai.domain.io

import app.luxion.shogunai.domain.model.OrcaBoardMemory

interface OrcaWorkspaceStore {

    fun workspacesRoot(): String?

    fun remember(workspacesRoot: String)

    fun boardMemory(): OrcaBoardMemory = OrcaBoardMemory()

    fun rememberBoard(changes: OrcaBoardMemory, keepOnly: Set<String>? = null) = Unit

    companion object {
        val NONE = object : OrcaWorkspaceStore {
            override fun workspacesRoot(): String? = null

            override fun remember(workspacesRoot: String) = Unit
        }
    }
}
