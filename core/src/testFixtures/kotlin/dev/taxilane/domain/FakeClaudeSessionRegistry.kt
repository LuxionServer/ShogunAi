package dev.taxilane.domain

import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.model.ClaudeSession

class FakeClaudeSessionRegistry(
    var sessions: List<ClaudeSession> = emptyList(),
    private val failure: Throwable? = null,
    private val started: () -> List<ClaudeSession> = { emptyList() },
) : ClaudeSessionRegistry {

    var listings = 0
        private set

    override fun list(): List<ClaudeSession> {
        listings++
        failure?.let { throw it }
        return sessions + started()
    }
}
