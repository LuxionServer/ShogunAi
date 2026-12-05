package dev.taxilane.domain.io

import dev.taxilane.domain.model.RunnerNotifications

interface RunnerNotificationSource {
    suspend fun read(): RunnerNotifications
}
