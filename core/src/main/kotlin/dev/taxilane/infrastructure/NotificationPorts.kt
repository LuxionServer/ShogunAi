package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.NotificationImages
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.HostOs
import java.io.File

class NotificationPorts(val notifier: SystemNotifier, val runners: RunnerNotificationSource, val images: NotificationImages)

fun notificationPorts(
    environment: HostEnvironment,
    files: TaxilaneFiles,
    executor: ShellCommandExecutor,
    resourcesDirectory: String?,
    javaHome: String,
    waitForClick: Boolean,
    windows: () -> SystemNotifier?,
    isFile: (String) -> Boolean = { File(it).isFile },
): NotificationPorts {
    val notifier = chooseSystemNotifier(
        environment.os,
        mac = {
            NotificationHelperLocator.locate(resourcesDirectory, javaHome, environment.home, isFile)
                ?.let { MacHelperNotifier(executor, it, files.appRequests.toString()) }
        },
        linux = { ExecutableLocator(environment).find("notify-send")?.let { NotifySendNotifier(executor, it, waitForClick) } },
        windows = windows,
    )
    val herdr = HerdrConfigFile(environment::variable, environment.home, if (environment.os == HostOs.WINDOWS) "Windows" else "")
    val orca = OrcaNotificationSettings(executor, environment::variable, environment.home, environment.os)
    val images = RenderedNotificationImages(files.notificationImages)
    return NotificationPorts(notifier, CachedRunnerNotifications(herdr::notifiesOnDesktop, orca::notifiedStates), images)
}
