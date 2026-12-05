package dev.taxilane.domain.io

import dev.taxilane.domain.model.AppWindow
import dev.taxilane.domain.model.HeadlessLaunch
import dev.taxilane.domain.model.HeadlessLaunchResult
import dev.taxilane.domain.model.HideOutcome
import dev.taxilane.domain.model.MacPermission

interface HeadlessAppLauncher {

    suspend fun launch(launch: HeadlessLaunch): HeadlessLaunchResult

    fun isAlive(pid: Long): Boolean

    suspend fun stop(pid: Long)
}

interface AppWindowService {

    val isSupported: Boolean

    suspend fun mainWindow(pid: Long): AppWindow?

    suspend fun hide(pid: Long): HideOutcome

    suspend fun capture(window: AppWindow, outputPath: String)

    suspend fun isGranted(permission: MacPermission): Boolean
}
