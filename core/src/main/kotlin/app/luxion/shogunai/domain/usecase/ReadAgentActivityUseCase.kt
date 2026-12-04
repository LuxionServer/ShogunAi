package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.io.AgentSessionStore
import app.luxion.shogunai.domain.model.AgentSessionRecord
import app.luxion.shogunai.domain.model.AgentState
import app.luxion.shogunai.domain.model.withoutBackgroundMarker

class ReadAgentActivityUseCase(
    private val sessionStore: AgentSessionStore,
    private val isAlive: (Long) -> Boolean = { pid -> ProcessHandle.of(pid).isPresent },
    private val transcriptModifiedAt: (String) -> Long? = ::fileModifiedAt,
    private val now: () -> Long = System::currentTimeMillis,
) {
    operator fun invoke(worktreePath: String): AgentState? =
        sessionStore.list(worktreePath)
            .filter(::isLive)
            .map(::effectiveState)
            .minByOrNull { PRECEDENCE.indexOf(it) }

    fun stateOf(record: AgentSessionRecord): AgentState? = record.takeIf(::isLive)?.let(::effectiveState)

    private fun isLive(record: AgentSessionRecord): Boolean =
        record.pid?.let(isAlive) ?: (now() - record.updatedAt < UNKNOWN_PID_MAX_AGE_MILLIS)

    private fun effectiveState(record: AgentSessionRecord): AgentState {
        val state = record.state.withoutBackgroundMarker()
        val resumed = state in setOf(AgentState.BLOCKED, AgentState.DONE) &&
            record.transcriptPath?.let(transcriptModifiedAt)?.let { it > record.updatedAt + TRANSCRIPT_GRACE_MILLIS } == true
        return if (resumed) AgentState.WORKING else state
    }

    private companion object {
        const val TRANSCRIPT_GRACE_MILLIS = 1_000L
        const val UNKNOWN_PID_MAX_AGE_MILLIS = 12 * 60 * 60 * 1_000L
        private val PRECEDENCE = listOf(AgentState.WORKING, AgentState.BLOCKED, AgentState.DONE, AgentState.IDLE)
    }
}
