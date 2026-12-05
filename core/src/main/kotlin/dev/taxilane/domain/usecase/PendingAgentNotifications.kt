package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.io.NotificationImages
import dev.taxilane.domain.io.PendingNotificationStore
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.AgentKey
import dev.taxilane.domain.model.AgentNotification
import dev.taxilane.domain.model.AgentNotificationText
import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.NotificationPolicy
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.ObservedAgent
import dev.taxilane.domain.model.PendingSession
import dev.taxilane.domain.model.RunnerNotifications
import dev.taxilane.domain.model.TrackerState
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.runSuspendCatching

class PendingAgentNotifications(
    private val store: PendingNotificationStore,
    private val sessions: AgentSessionStore,
    private val sessionState: (AgentSessionRecord) -> AgentState?,
    private val herdrAgents: suspend () -> List<HerdrAgent>,
    private val runners: RunnerNotificationSource,
    private val notifier: SystemNotifier,
    private val images: NotificationImages,
    private val preferences: () -> NotificationPreferences,
    private val language: () -> AppLanguage,
    private val appRunning: () -> Boolean,
    private val now: () -> Long,
    private val hasBackgroundShells: suspend (claudePid: Long) -> Boolean = { false },
) {

    fun shouldSchedule(previous: AgentState?, next: AgentState?): Boolean =
        previous in setOf(AgentState.WORKING, AgentState.BACKGROUND) && next in RunnerNotifications.STOPPED_STATES && preferences().anyOn && !appRunning()

    fun schedule(sessionId: String, worktree: NotifiedWorktree) {
        store.update { pending -> (pending.filterNot { it.sessionId == sessionId } + PendingSession(sessionId, worktree, now())) to Unit }
    }

    suspend fun notifyDue(): Long? {
        if (appRunning()) return store.update { emptyList<PendingSession>() to null }
        val pending = store.update { it to it }
        val due = (pending.minOfOrNull { it.sinceMillis } ?: return null) + AgentNotificationTracker.GRACE_MILLIS
        if (now() < due) return due
        val herdr = runSuspendCatching { herdrAgents() }.getOrDefault(emptyList())
        val policy = NotificationPolicy(preferences(), runners.read())
        val observed = pending.mapNotNull { observe(it, herdr) }
        val (notification, next) = store.update { current ->
            val step = AgentNotificationTracker.advance(
                state = TrackerState(pendingSince = current.associate { it.key() to it.sinceMillis }),
                observed = observed.filter { agent -> current.any { it.key() == agent.key } },
                scope = current.map { it.worktree.worktreePath }.toSet(),
                nowMillis = now(),
                policy = policy,
            )
            current.filter { it.key() in step.state.pendingSince } to (step.notification to step.nextCheckAtMillis)
        }
        notification?.let { show(it) }
        return next
    }

    private suspend fun observe(session: PendingSession, herdr: List<HerdrAgent>): ObservedAgent? {
        val record = sessions.list(session.worktree.worktreePath).firstOrNull { it.sessionId == session.sessionId } ?: return null
        val state = inBackground(session, record, sessionState(record))
        val worktree = listOf(Worktree(path = session.worktree.worktreePath, branch = null))
        val inHerdr = herdr.filter { it.name == record.agent && owningWorktree(it.directory, worktree) != null }
        return ObservedAgent(
            worktree = session.worktree,
            agentId = session.sessionId,
            agentName = agentDisplayName(record.agent),
            state = state,
            runner = AgentRunner.HERDR.takeIf { inHerdr.isNotEmpty() },
            focused = inHerdr.any { it.focused },
        )
    }

    private suspend fun inBackground(session: PendingSession, record: AgentSessionRecord, reported: AgentState?): AgentState? {
        val pid = record.pid
        if (reported != AgentState.DONE || pid == null || !hasBackgroundShells(pid)) return reported
        val path = session.worktree.worktreePath
        if (sessions.list(path).firstOrNull { it.sessionId == record.sessionId } == record) {
            sessions.write(path, record.copy(state = AgentState.BACKGROUND))
        }
        return AgentState.BACKGROUND
    }

    private suspend fun show(notification: AgentNotification) {
        val text = AgentNotificationText.of(notification, language())
        val target = notification.target
        val click = AppRequest.openWorktree(createdAt = 0, projectId = target.projectId, worktreePath = target.worktreePath)
        notifier.show(SystemNotification(text.title, text.body, text.openLabel, click, images.imageFor(notification))) {}
    }

    private fun PendingSession.key(): AgentKey = AgentKey(worktree.worktreePath, sessionId)
}
