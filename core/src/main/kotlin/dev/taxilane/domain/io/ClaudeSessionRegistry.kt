package dev.taxilane.domain.io

import dev.taxilane.domain.model.ClaudeSession

interface ClaudeSessionRegistry {

    fun list(): List<ClaudeSession>
}
