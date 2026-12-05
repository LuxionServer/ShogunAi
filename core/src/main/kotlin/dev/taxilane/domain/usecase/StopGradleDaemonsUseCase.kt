package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.GradleDaemonSource
import dev.taxilane.domain.model.DaemonKeptReason
import dev.taxilane.domain.model.DaemonKind
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.DaemonStopFailure
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.KeptDaemon
import dev.taxilane.domain.model.runSuspendCatching

class StopGradleDaemonsUseCase(
    private val source: GradleDaemonSource,
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(pids: List<Long>? = null): Result<DaemonStopReport> = runSuspendCatching {
        val current = source.list()
        val currentByPid = current.associateBy { it.pid }
        val targets = if (pids == null) current else pids.distinct().mapNotNull { currentByPid[it] }
        val notDaemons = pids.orEmpty().distinct().filter { it !in currentByPid }
        val buildRunning = current.any { it.kind == DaemonKind.GRADLE && it.state !is DaemonState.Idle }

        val stopped = mutableListOf<DaemonProcess>()
        val kept = mutableListOf<KeptDaemon>()
        val failures = mutableListOf<DaemonStopFailure>()

        targets.forEach { daemon ->
            val reason = keptReason(daemon, buildRunning)
            if (reason != null) {
                kept += KeptDaemon(daemon.pid, daemon.kind, reason)
                return@forEach
            }
            val result = executor.executeWithin(listOf("kill", daemon.pid.toString()), CommandTimeouts.LOCAL_TOOL)
            if (result.isSuccess) {
                stopped += daemon
            } else {
                failures += DaemonStopFailure(daemon.pid, result.stderr.trim().ifEmpty { "exit code ${result.exitCode}" })
            }
        }

        DaemonStopReport(stopped = stopped, kept = kept, notDaemons = notDaemons, failures = failures)
    }

    private fun keptReason(daemon: DaemonProcess, buildRunning: Boolean): DaemonKeptReason? = when (daemon.kind) {
        DaemonKind.GRADLE -> when (daemon.state) {
            is DaemonState.Idle -> null
            DaemonState.Busy -> DaemonKeptReason.BUSY
            DaemonState.Unknown, DaemonState.Untracked -> DaemonKeptReason.STATE_UNKNOWN
        }
        DaemonKind.KOTLIN -> if (buildRunning) DaemonKeptReason.BUILD_RUNNING else null
    }
}
