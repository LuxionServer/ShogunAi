package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.MavenDaemonSource
import dev.taxilane.domain.model.DaemonKeptReason
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.DaemonStopFailure
import dev.taxilane.domain.model.KeptMavenDaemon
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.MavenDaemonStopReport
import dev.taxilane.domain.model.runSuspendCatching

class StopMavenDaemonsUseCase(
    private val source: MavenDaemonSource,
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(pids: List<Long>? = null): Result<MavenDaemonStopReport> = runSuspendCatching {
        val current = source.list()
        val currentByPid = current.associateBy { it.pid }
        val targets = if (pids == null) current else pids.distinct().mapNotNull { currentByPid[it] }
        val notDaemons = pids.orEmpty().distinct().filter { it !in currentByPid }

        val stopped = mutableListOf<MavenDaemonProcess>()
        val kept = mutableListOf<KeptMavenDaemon>()
        val failures = mutableListOf<DaemonStopFailure>()

        targets.forEach { daemon ->
            val reason = keptReason(daemon.state)
            if (reason != null) {
                kept += KeptMavenDaemon(daemon.pid, reason)
                return@forEach
            }
            val result = executor.executeWithin(listOf("kill", daemon.pid.toString()), CommandTimeouts.LOCAL_TOOL)
            if (result.isSuccess) {
                stopped += daemon
            } else {
                failures += DaemonStopFailure(daemon.pid, result.stderr.trim().ifEmpty { "exit code ${result.exitCode}" })
            }
        }

        MavenDaemonStopReport(stopped = stopped, kept = kept, notDaemons = notDaemons, failures = failures)
    }

    private fun keptReason(state: DaemonState): DaemonKeptReason? = when (state) {
        is DaemonState.Idle -> null
        DaemonState.Busy -> DaemonKeptReason.BUSY
        DaemonState.Unknown, DaemonState.Untracked -> DaemonKeptReason.STATE_UNKNOWN
    }
}
