package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.io.NotificationImages
import dev.taxilane.domain.io.NotificationPreferenceRepository
import dev.taxilane.domain.io.NotificationSetup
import dev.taxilane.domain.io.PendingNotificationStore
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotifier
import kotlinx.coroutines.delay
import java.io.File

class HostNotificationSetup(
    private val environment: HostEnvironment,
    private val files: TaxilaneFiles,
    private val executor: ShellCommandExecutor,
    private val javaHome: String = System.getProperty("java.home"),
    private val classPath: String = System.getProperty("java.class.path"),
    private val mainClass: String = TAXILANE_MAIN_CLASS,
) : NotificationSetup {
    private val ports by lazy {
        notificationPorts(environment, files, executor, resourcesDirectory = null, javaHome = javaHome, waitForClick = false, windows = { null })
    }
    private val settings by lazy { JsonSettingsFile(files.settings) }

    override val notifier: SystemNotifier get() = ports.notifier
    override val runners: RunnerNotificationSource get() = ports.runners
    override val images: NotificationImages get() = ports.images
    override val pending: PendingNotificationStore by lazy { JsonPendingNotificationStore(files.pendingNotifications) }
    override val preferences: NotificationPreferenceRepository by lazy { JsonNotificationPreferenceRepository(settings) }
    override val language: LanguagePreferenceRepository by lazy { JsonLanguagePreferenceRepository(settings) }

    override fun startInBackground(arguments: List<String>) {
        ProcessBuilder(command(arguments))
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
            .outputStream.close()
    }

    fun command(arguments: List<String>): List<String> {
        val java = File(File(javaHome, "bin"), if (environment.os.isWindows) "java.exe" else "java").path
        return listOf(java, "-cp", classPath, mainClass) + arguments
    }

    override suspend fun pause(millis: Long) = delay(millis)

    private companion object {
        const val TAXILANE_MAIN_CLASS = "dev.taxilane.cli.MainKt"
    }
}
