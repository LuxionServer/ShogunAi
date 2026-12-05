package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.NotificationServices
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.ui.notifications.AgentNotificationWatch
import dev.taxilane.ui.tray.trayIconImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

fun desktopNotificationServices(
    environment: HostEnvironment,
    files: TaxilaneFiles,
    executor: ShellCommandExecutor,
    settingsFile: JsonSettingsFile,
    property: (String) -> String? = System::getProperty,
): NotificationServices {
    val ports = notificationPorts(
        environment,
        files,
        executor,
        resourcesDirectory = property("compose.application.resources.dir"),
        javaHome = property("java.home").orEmpty(),
        waitForClick = true,
        windows = { TrayNotifier(AwtTrayBalloon { trayIconImage(darkMenuBar = false) }) },
    )
    return NotificationServices(JsonNotificationPreferenceRepository(settingsFile), ports.runners, ports.notifier, ports.images, FileAppRequestChannel(files.appRequests))
}

fun desktopAgentNotifications(
    environment: HostEnvironment,
    files: TaxilaneFiles,
    executor: ShellCommandExecutor,
    settingsFile: JsonSettingsFile,
    language: () -> AppLanguage,
): AgentNotificationWatch =
    AgentNotificationWatch(desktopNotificationServices(environment, files, executor, settingsFile), language, CoroutineScope(SupervisorJob() + Dispatchers.IO))
