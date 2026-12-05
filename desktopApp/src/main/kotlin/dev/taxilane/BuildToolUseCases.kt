package dev.taxilane

import dev.taxilane.domain.model.ComposeAction
import dev.taxilane.domain.model.DockerComposeProvider
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.MavenDaemon
import dev.taxilane.domain.model.MavenDaemonStopReport
import dev.taxilane.domain.model.MavenProvider
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeState
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.ListGradleDaemonsUseCase
import dev.taxilane.domain.usecase.StopGradleDaemonsUseCase

data class GradleUseCases(
    val provider: suspend () -> GradleProvider?,
    val listDaemons: ListGradleDaemonsUseCase,
    val stopDaemons: StopGradleDaemonsUseCase,
    val isBuildCacheEnabled: suspend () -> Boolean,
)

data class MavenUseCases(
    val provider: suspend () -> MavenProvider?,
    val listDaemons: suspend (List<Worktree>) -> Result<List<MavenDaemon>> = { Result.success(emptyList()) },
    val stopDaemons: suspend (List<Long>) -> Result<MavenDaemonStopReport> = { Result.success(MavenDaemonStopReport()) },
) {
    companion object {
        val NONE = MavenUseCases(provider = { null })
    }
}

data class ComposeUseCases(
    val provider: suspend () -> DockerComposeProvider?,
    val readStates: suspend (List<Worktree>) -> Result<Map<String, WorktreeComposeState>> = { Result.success(emptyMap()) },
    val run: suspend (String, ComposeAction) -> Result<String> = { _, _ -> Result.failure(WorktreeError.DockerUnavailable(null)) },
    val down: suspend (String) -> Result<Unit> = { Result.success(Unit) },
) {
    companion object {
        val NONE = ComposeUseCases(provider = { null })
    }
}
