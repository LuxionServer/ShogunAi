package app.luxion.shogunai.domain.io

interface NotificationSetup : BackgroundCommandLauncher {
    val notifier: SystemNotifier
    val runners: RunnerNotificationSource
    val images: NotificationImages
    val pending: PendingNotificationStore
    val preferences: NotificationPreferenceRepository
    val language: LanguagePreferenceRepository
    suspend fun pause(millis: Long)
}
