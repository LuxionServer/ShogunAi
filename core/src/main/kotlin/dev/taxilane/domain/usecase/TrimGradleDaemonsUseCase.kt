package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.DaemonKind
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.KeptDaemon
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.runSuspendCatching

data class GradleTrim(
    val limit: Int?,
    val stopped: List<DaemonProcess> = emptyList(),
    val kept: List<KeptDaemon> = emptyList(),
    val remaining: Int = 0,
)

class TrimGradleDaemonsUseCase(
    private val listDaemons: ListGradleDaemonsUseCase,
    private val stopDaemons: StopGradleDaemonsUseCase,
    private val limits: ResolveResourceLimitsUseCase,
) {
    suspend operator fun invoke(worktrees: List<Worktree>? = null): Result<GradleTrim> = runSuspendCatching {
        val limit = limits().gradleDaemons
        val daemons = listDaemons(worktrees).getOrThrow().filter { it.process.kind == DaemonKind.GRADLE }
        if (limit == null || daemons.size <= limit) return@runSuspendCatching GradleTrim(limit, remaining = daemons.size)
        val candidates = daemons.map { it.process }
            .filter { it.state is DaemonState.Idle }
            .sortedBy { (it.state as DaemonState.Idle).since }
            .take(daemons.size - limit)
        if (candidates.isEmpty()) return@runSuspendCatching GradleTrim(limit, remaining = daemons.size)
        val report = stopDaemons(candidates.map { it.pid }).getOrThrow()
        GradleTrim(limit, report.stopped, report.kept, daemons.size - report.stopped.size)
    }
}
