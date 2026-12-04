package app.luxion.shogunai

import app.luxion.shogunai.domain.model.ComposeAction
import app.luxion.shogunai.domain.model.DockerComposeProvider
import app.luxion.shogunai.domain.model.GradleProvider
import app.luxion.shogunai.domain.model.MavenDaemon
import app.luxion.shogunai.domain.model.MavenDaemonStopReport
import app.luxion.shogunai.domain.model.MavenProvider
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeComposeState
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.usecase.ListGradleDaemonsUseCase
import app.luxion.shogunai.domain.usecase.StopGradleDaemonsUseCase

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
