package dev.taxilane.domain.io

import dev.taxilane.domain.executor.OutputLine
import dev.taxilane.domain.model.ComposeAction
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.ComposeResource

interface ComposeProjectSource {

    suspend fun list(): List<ComposeProject>

    suspend fun down(name: String, removeVolumes: Boolean): Result<Unit>

    suspend fun run(
        project: String,
        action: ComposeAction,
        workingDirectory: String,
        environment: Map<String, String>,
        onOutput: (OutputLine) -> Unit = {},
    ): Result<Unit>

    suspend fun listResources(): List<ComposeResource>

    suspend fun remove(resource: ComposeResource): Result<Unit>
}
