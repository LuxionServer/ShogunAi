package dev.taxilane.domain

import dev.taxilane.domain.io.NotificationPreferenceRepository
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.RunnerNotifications

class FakeNotificationPreferenceRepository(var stored: NotificationPreferences = NotificationPreferences()) : NotificationPreferenceRepository {
    override fun load(): NotificationPreferences = stored

    override fun save(preferences: NotificationPreferences) {
        stored = preferences
    }
}

class FakeRunnerNotificationSource(var runners: RunnerNotifications = RunnerNotifications()) : RunnerNotificationSource {
    var reads = 0

    override suspend fun read(): RunnerNotifications {
        reads++
        return runners
    }
}

class RecordingSystemNotifier : SystemNotifier {
    val shown = mutableListOf<SystemNotification>()
    private val clicks = mutableListOf<() -> Unit>()

    override suspend fun show(notification: SystemNotification, onClick: () -> Unit) {
        shown += notification
        clicks += onClick
    }

    fun click(index: Int = shown.lastIndex) = clicks[index]()
}
