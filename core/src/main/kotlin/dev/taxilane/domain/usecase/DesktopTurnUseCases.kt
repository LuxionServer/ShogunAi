package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DesktopTurnStore
import dev.taxilane.domain.io.DeviceWaitQueue
import dev.taxilane.domain.io.EnvironmentStateStore
import dev.taxilane.domain.io.ProcessLiveness
import dev.taxilane.domain.model.DesktopTurn
import dev.taxilane.domain.model.DesktopTurnAcquisition
import dev.taxilane.domain.model.DesktopTurnRelease
import dev.taxilane.domain.model.DesktopTurnState
import dev.taxilane.domain.model.DesktopWait
import dev.taxilane.domain.model.DesktopWaitProgress
import dev.taxilane.domain.model.WaitQueueName
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

class DesktopTurnLedger(
    private val store: DesktopTurnStore,
    private val stateStore: EnvironmentStateStore,
    private val waitQueue: DeviceWaitQueue,
    private val liveness: ProcessLiveness,
    private val adminDirectoryOf: suspend (worktreePath: String) -> String,
    private val clock: () -> Instant = Instant::now,
    private val sleep: suspend (Duration) -> Unit = { delay(it.toMillis()) },
) {
    internal val inLine = WaitInLine(stateStore, waitQueue, liveness, clock, sleep)

    internal fun now(): Instant = clock()

    internal suspend fun adminOf(worktreePath: String): String = normalizePath(adminDirectoryOf(worktreePath))

    internal fun currentTurn(now: Instant = clock()): DesktopTurn? = store.read()?.takeUnless { it.isExpiredAt(now) }

    internal fun write(turn: DesktopTurn?) = store.write(turn)

    internal suspend fun <T> locked(block: () -> T): T = withContext(Dispatchers.IO) { stateStore.withLock(block) }
}

class AcquireDesktopTurnUseCase(
    private val ledger: DesktopTurnLedger,
    private val duration: () -> Duration,
) {
    suspend operator fun invoke(worktreePath: String, wait: DesktopWait? = null): Result<DesktopTurnAcquisition> = runSuspendCatching {
        val admin = ledger.adminOf(worktreePath)
        val worktree = normalizePath(worktreePath)
        if (wait == null) return@runSuspendCatching attempt(admin, worktree, ticketId = null).getOrThrow()
        val waited = ledger.inLine.await(
            queue = WaitQueueName.DESKTOP,
            adminDirectory = admin,
            worktreePath = worktree,
            timeout = wait.timeout,
            attempt = { ticketId -> attempt(admin, worktree, ticketId) },
            blockedBy = { it as? WorktreeError.DesktopTurnTaken },
            onWaiting = { line ->
                val holder = line.blocked.holder
                wait.onProgress(DesktopWaitProgress(line.position, line.waiting, holder))
                holder?.let { Instant.ofEpochMilli(it.expiresAt) }
            },
            timedOut = { waitedFor, taken -> WorktreeError.DesktopTurnWaitTimedOut(waitedFor, taken.holder) },
        )
        waited.value.copy(waitedSeconds = waited.waitedSeconds)
    }

    private suspend fun attempt(admin: String, worktree: String, ticketId: String?): Result<DesktopTurnAcquisition> = runSuspendCatching {
        ledger.locked {
            val now = ledger.now()
            val current = ledger.currentTurn(now)
            val queue = ledger.inLine.liveQueue(WaitQueueName.DESKTOP)
            val expiresAt = (now + duration()).toEpochMilli()
            when {
                current != null && normalizePath(current.adminDirectory) == admin -> {
                    val renewed = current.copy(expiresAt = expiresAt)
                    ledger.write(renewed)
                    DesktopTurnAcquisition(renewed, renewed = true, waitedSeconds = null, waiting = queue.othersThan(admin))
                }
                current != null -> throw WorktreeError.DesktopTurnTaken(current, queue.othersThan(admin).size)
                queue.othersAheadOf(ticketId, admin) -> throw WorktreeError.DesktopTurnTaken(null, queue.othersThan(admin).size)
                else -> {
                    val turn = DesktopTurn(admin, worktree, now.toEpochMilli(), expiresAt)
                    ledger.write(turn)
                    DesktopTurnAcquisition(turn, renewed = false, waitedSeconds = null, waiting = queue.othersThan(admin))
                }
            }
        }
    }
}

class ReleaseDesktopTurnUseCase(private val ledger: DesktopTurnLedger) {

    suspend operator fun invoke(worktreePath: String): Result<DesktopTurnRelease> = runSuspendCatching {
        val admin = ledger.adminOf(worktreePath)
        ledger.locked {
            val current = ledger.currentTurn()
            when {
                current == null -> DesktopTurnRelease.NobodyHolds
                normalizePath(current.adminDirectory) != admin -> throw WorktreeError.DesktopTurnHeldByOther(current)
                else -> release(current)
            }
        }
    }

    suspend fun ifHeldBy(worktreePath: String): Result<DesktopTurnRelease> = runSuspendCatching {
        val admin = ledger.adminOf(worktreePath)
        ledger.locked { releaseIfHeldBy(admin) }
    }

    suspend fun force(): Result<DesktopTurnRelease> = runSuspendCatching {
        ledger.locked {
            val turn = ledger.currentTurn()
            if (turn != null) release(turn) else DesktopTurnRelease.NobodyHolds
        }
    }

    suspend fun onWorktreeRemoved(worktreePath: String) {
        val admin = runSuspendCatching { ledger.adminOf(worktreePath) }.getOrNull() ?: return
        runSuspendCatching {
            ledger.locked { releaseIfHeldBy(admin) }
            ledger.inLine.drop(WaitQueueName.DESKTOP, admin)
        }
    }

    private fun releaseIfHeldBy(admin: String): DesktopTurnRelease {
        val current = ledger.currentTurn()
        return if (current != null && normalizePath(current.adminDirectory) == admin) release(current) else DesktopTurnRelease.NobodyHolds
    }

    private fun release(turn: DesktopTurn): DesktopTurnRelease {
        ledger.write(null)
        return DesktopTurnRelease.Released(turn)
    }
}

class ReadDesktopTurnUseCase(private val ledger: DesktopTurnLedger) {

    suspend operator fun invoke(): Result<DesktopTurnState> = runSuspendCatching {
        ledger.locked { DesktopTurnState(ledger.currentTurn(), ledger.inLine.liveQueue(WaitQueueName.DESKTOP)) }
    }
}
