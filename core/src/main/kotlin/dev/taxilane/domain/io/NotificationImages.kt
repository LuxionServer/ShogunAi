package dev.taxilane.domain.io

import dev.taxilane.domain.model.AgentNotification

interface NotificationImages {
    fun imageFor(notification: AgentNotification): String?
}

object NoNotificationImages : NotificationImages {
    override fun imageFor(notification: AgentNotification): String? = null
}
