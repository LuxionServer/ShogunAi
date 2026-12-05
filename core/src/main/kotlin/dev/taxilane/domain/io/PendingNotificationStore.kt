package dev.taxilane.domain.io

import dev.taxilane.domain.model.PendingSession

interface PendingNotificationStore {
    fun <T> update(block: (List<PendingSession>) -> Pair<List<PendingSession>, T>): T
}
