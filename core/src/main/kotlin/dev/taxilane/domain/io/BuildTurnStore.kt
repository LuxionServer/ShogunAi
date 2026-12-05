package dev.taxilane.domain.io

import dev.taxilane.domain.model.BuildSlot

interface BuildTurnStore {

    fun read(): List<BuildSlot>

    fun write(slots: List<BuildSlot>)
}

interface ForegroundCommandRunner {

    suspend fun run(command: List<String>, workingDirectory: String): Int?
}
