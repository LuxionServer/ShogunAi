package dev.taxilane

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.type
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.LocalPathPicker
import dev.taxilane.ui.NativeFolderPicker
import dev.taxilane.ui.isMacOs
import androidx.compose.ui.platform.LocalClipboard
import dev.taxilane.diagnostics.SecondaryWindowErrorHandler
import dev.taxilane.diagnostics.UiFreezeWatchdog
import dev.taxilane.diagnostics.asWindowExceptionHandlerFactory
import dev.taxilane.diagnostics.copyDiagnosticReport
import dev.taxilane.ui.shell.InstallationCheckWindow
import dev.taxilane.diagnostics.diagnosticsExceptionHandler
import dev.taxilane.diagnostics.installUncaughtExceptionLogging
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.ui.components.LocalShownErrorLog
import dev.taxilane.ui.components.copyText
import dev.taxilane.ui.shell.rememberAppMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.input.key.key
import dev.taxilane.ui.components.rememberAppIconPainter
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.taxilane.cli.runTaxilane
import dev.taxilane.smoke.runSmokeTest
import dev.taxilane.smoke.smokeTestReportPath
import dev.taxilane.ui.components.OpenMenus
import dev.taxilane.ui.components.TextInputFocus
import dev.taxilane.infrastructure.FileAppInstanceLock
import dev.taxilane.infrastructure.JsonLanguagePreferenceRepository
import dev.taxilane.infrastructure.JsonSettingsFile
import dev.taxilane.infrastructure.NioUserFolderStore
import dev.taxilane.ui.shell.ShellViewModel
import dev.taxilane.infrastructure.SystemHostEnvironment
import dev.taxilane.infrastructure.FileAppRequestChannel
import dev.taxilane.ui.shell.AboutWindow
import dev.taxilane.ui.shell.AppRequestHandler
import dev.taxilane.ui.shell.AppMenuBar
import dev.taxilane.ui.shell.AppShell
import dev.taxilane.ui.shell.Appearance
import dev.taxilane.ui.shell.AppearanceScope
import dev.taxilane.ui.shell.PreferencesWindow
import dev.taxilane.ui.shell.installMacAppMenuHandlers
import dev.taxilane.ui.shell.ShellDestination
import dev.taxilane.ui.shell.rememberAppHidden
import dev.taxilane.ui.shell.rememberRestoredWindowState
import dev.taxilane.ui.shell.saveWindowBounds
import dev.taxilane.ui.tray.CloseAction
import dev.taxilane.ui.tray.TaxilaneTray
import dev.taxilane.ui.tray.TrayAction
import dev.taxilane.ui.tray.TrayLaunchWatch
import dev.taxilane.ui.tray.TrayPreferences
import dev.taxilane.ui.worktree.InactivityPreferences
import dev.taxilane.ui.tray.buildTrayMenu
import dev.taxilane.ui.tray.isTrayIconSupported
import dev.taxilane.ui.tray.rememberTrayIconPainter
import dev.taxilane.ui.tray.runsHeadless
import dev.taxilane.ui.worktree.WorktreeBoard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.awt.AWTEvent
import java.awt.Desktop
import java.awt.Dimension
import java.awt.SystemTray
import java.awt.Taskbar
import java.awt.Toolkit
import java.awt.Window as AwtWindow
import java.awt.event.AWTEventListener
import java.awt.event.WindowEvent
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.hours

private val MinimumWindowSize = Dimension(720, 480)
private val UpdateCheckInterval = 24.hours
private const val AppRequestPollInterval = 500L

fun main(args: Array<String>) {
    val cliArguments = args.filterNot { it.startsWith("-psn_") }
    if (cliArguments.isNotEmpty()) exitProcess(runTaxilane(cliArguments.toTypedArray()))
    val variable = SystemHostEnvironment.forCommandLine()::variable
    smokeTestReportPath(cliArguments, variable)?.let { exitProcess(runSmokeTest(it, variable)) }
    val home = SystemHostEnvironment.forCommandLine().home
    if (!userFolderReady(home, NioUserFolderStore(), { JsonLanguagePreferenceRepository(JsonSettingsFile(it)).load() })) exitProcess(1)
    configureMacApplication()
    openWindow()
}

@OptIn(ExperimentalComposeUiApi::class)
private fun openWindow() = application {
    val appContainer = remember { AppContainer() }
    remember(appContainer) { installDiagnostics(appContainer.diagnosticsLog) }
    val diagnosticsHandler = remember(appContainer) { diagnosticsExceptionHandler(appContainer.diagnosticsLog) }
    val appearance = remember {
        Appearance(appContainer.themePreferenceRepository, appContainer.languagePreferenceRepository)
    }
    val messages = rememberAppMessages()
    var preferencesOpen by remember { mutableStateOf(false) }
    var preferencesFrontRequests by remember { mutableIntStateOf(0) }
    var aboutOpen by remember { mutableStateOf(false) }
    var installationCheckOpen by remember { mutableStateOf(false) }
    val openPreferences: () -> Unit = {
        if (preferencesOpen) preferencesFrontRequests++ else preferencesOpen = true
    }
    val reportSecondaryWindowError = { messages.show(appearance.strings.secondaryWindowError) }
    val preferencesErrorHandlers = SecondaryWindowErrorHandler(
        appContainer.diagnosticsLog,
        onClosed = { preferencesOpen = false },
        onReport = reportSecondaryWindowError,
    ).asWindowExceptionHandlerFactory()
    val aboutErrorHandlers = SecondaryWindowErrorHandler(
        appContainer.diagnosticsLog,
        onClosed = { aboutOpen = false },
        onReport = reportSecondaryWindowError,
    ).asWindowExceptionHandlerFactory()
    val installationCheckErrorHandlers = SecondaryWindowErrorHandler(
        appContainer.diagnosticsLog,
        onClosed = { installationCheckOpen = false },
        onReport = reportSecondaryWindowError,
    ).asWindowExceptionHandlerFactory()
    val updateScope = rememberCoroutineScope { diagnosticsHandler }
    val checkForUpdates: () -> Unit = { updateScope.launch { appContainer.updates.checkNow() } }
    val windowState = rememberRestoredWindowState(appContainer.shellPreferenceRepository)
    val quit = {
        saveWindowBounds(windowState, appContainer.shellPreferenceRepository)
        exitApplication()
    }
    val shellViewModelHolder = remember { mutableStateOf<ShellViewModel?>(null) }
    val boardHolder = remember { mutableStateOf<WorktreeBoard?>(null) }
    val trayPreferences = remember {
        TrayPreferences(
            appContainer.shellPreferenceRepository,
            isSupported = isTrayIconSupported(SystemTray.isSupported(), runsHeadless()),
        )
    }
    val inactivityPreferences = remember { InactivityPreferences(appContainer.shellPreferenceRepository) }
    var windowVisible by remember { mutableStateOf(true) }
    val appHidden by rememberAppHidden()
    var showWindowRequests by remember { mutableIntStateOf(0) }
    val showMainWindow: () -> Unit = {
        windowVisible = true
        showWindowRequests++
    }
    val requestQuit = {
        shellViewModelHolder.value?.let { shellViewModel ->
            shellViewModel.requestLeave(quit)
            if (shellViewModel.isLeaveConfirmationPending) showMainWindow()
        } ?: quit()
    }
    val closeMainWindow = {
        when (trayPreferences.closeAction) {
            CloseAction.QUIT -> requestQuit()
            CloseAction.HIDE -> shellViewModelHolder.value?.requestLeave { windowVisible = false } ?: run { windowVisible = false }
        }
    }
    val mainWindowHolder = remember { mutableStateOf<AwtWindow?>(null) }
    val focusMainWindow: () -> Unit = {
        mainWindowHolder.value?.takeIf { it.isShowing }?.let { window ->
            window.toFront()
            window.requestFocus()
            (window as? JFrame)?.let { frame ->
                val menuBar = frame.jMenuBar
                frame.jMenuBar = null
                frame.jMenuBar = menuBar
            }
        }
    }
    LaunchedEffect(showWindowRequests) {
        if (showWindowRequests == 0) return@LaunchedEffect
        windowState.isMinimized = false
        withFrameNanos { }
        focusMainWindow()
        requestAppForeground()
    }
    LaunchedEffect(trayPreferences.isIconShown) {
        if (!trayPreferences.isIconShown) windowVisible = true
    }
    val appInstanceLock = remember { FileAppInstanceLock(appContainer.files.appLock) }
    val servesAppRequests = remember { appInstanceLock.acquire() }
    DisposableEffect(Unit) { onDispose { appInstanceLock.release() } }
    val shellViewModelForRequests = shellViewModelHolder.value
    LaunchedEffect(shellViewModelForRequests, servesAppRequests) {
        if (!servesAppRequests || shellViewModelForRequests == null) return@LaunchedEffect
        val requests = FileAppRequestChannel(appContainer.files.appRequests)
        val handler = AppRequestHandler(shellViewModelForRequests, { boardHolder.value }, showMainWindow)
        while (true) {
            val pending = withContext(Dispatchers.IO) { requests.receive(System.currentTimeMillis()) }
            pending.forEach { request -> runCatching { handler.handle(request) } }
            delay(AppRequestPollInterval)
        }
    }
    DisposableEffect(Unit) {
        val closedWindowListener = AWTEventListener { event ->
            val closed = event as? WindowEvent ?: return@AWTEventListener
            if (closed.id == WindowEvent.WINDOW_CLOSED && closed.window !== mainWindowHolder.value) {
                SwingUtilities.invokeLater { focusMainWindow() }
            }
        }
        Toolkit.getDefaultToolkit().addAWTEventListener(closedWindowListener, AWTEvent.WINDOW_EVENT_MASK)
        onDispose { Toolkit.getDefaultToolkit().removeAWTEventListener(closedWindowListener) }
    }
    DisposableEffect(Unit) {
        setDockIcon()
        installMacAppMenuHandlers(
            onAbout = { aboutOpen = true },
            onPreferences = openPreferences,
            onQuit = requestQuit,
            onReopen = showMainWindow,
        )
        onDispose { }
    }

    val escapeWorktreeView = remember { mutableStateOf<(() -> Unit)?>(null) }
    val openSelectedWorktree = remember { mutableStateOf<(() -> Unit)?>(null) }
    val trayLaunches = remember { TrayLaunchWatch() }
    val shellViewModelForTray = shellViewModelHolder.value
    val boardForTray = boardHolder.value
    if (trayPreferences.isIconShown && shellViewModelForTray != null && boardForTray != null) {
        val strings = appearance.strings
        val entries = buildTrayMenu(
            strings = strings,
            recentProjects = shellViewModelForTray.recentProjects.mapNotNull { id ->
                shellViewModelForTray.projects.firstOrNull { it.id == id }
            },
            recentWorktrees = boardForTray.trayWorktrees(shellViewModelForTray.recentWorktrees, strings),
        )
        TaxilaneTray(
            entries = entries,
            icon = rememberTrayIconPainter(),
            onAction = { action ->
                runTrayAction(
                    action = action,
                    viewModel = shellViewModelForTray,
                    board = boardForTray,
                    launches = trayLaunches,
                    showMainWindow = showMainWindow,
                    openPreferences = openPreferences,
                    quit = requestQuit,
                )
            },
        )
        val launchErrors = boardForTray.actionErrors
        LaunchedEffect(launchErrors) {
            val failed = trayLaunches.failures(launchErrors)
            if (failed.isEmpty()) return@LaunchedEffect
            showMainWindow()
            shellViewModelForTray.navigate(ShellDestination.All()) { boardForTray.revealInAllWorktrees(failed.last()) }
        }
        LaunchedEffect(boardForTray.terminalChoice) {
            if (boardForTray.terminalChoice != null) showMainWindow()
        }
    }
    Window(
        visible = windowVisible,
        onCloseRequest = closeMainWindow,
        state = windowState,
        title = "Taxilane",
        icon = rememberAppIconPainter(),
        onPreviewKeyEvent = { event ->
            if (event.key == Key.Escape && event.type == KeyEventType.KeyUp && !OpenMenus.handleEscape()) escapeWorktreeView.value?.invoke()
            val openSelected = openSelectedWorktree.value
            if (openSelected != null && !TextInputFocus.isActive && isFormerOpenShortcut(event)) {
                openSelected()
                true
            } else {
                false
            }
        },
    ) {
        LaunchedEffect(Unit) { window.minimumSize = MinimumWindowSize }
        LaunchedEffect(Unit) { appContainer.tools.refresh() }
        LaunchedEffect(Unit) {
            while (true) {
                appContainer.updates.checkInBackground()
                delay(UpdateCheckInterval)
            }
        }
        SideEffect { mainWindowHolder.value = window }
        val shellViewModel = viewModel { shellViewModelOf(appContainer) }
        SideEffect { shellViewModelHolder.value = shellViewModel }
        val clipboard = LocalClipboard.current
        val reportScope = rememberCoroutineScope { diagnosticsHandler }
        val copiedLabel = appearance.strings.copied
        val copyDiagnosticReport: () -> Unit = {
            reportScope.launch {
                copyDiagnosticReport(
                    build = { withContext(Dispatchers.IO) { appContainer.diagnosticReport.build() } },
                    copy = { clipboard.copyText(it) },
                    confirm = { messages.show(copiedLabel) },
                )
            }
        }
        val worktreeActions = shellViewModel.worktreeActions
        SideEffect {
            escapeWorktreeView.value = worktreeActions?.onEscape
            openSelectedWorktree.value = worktreeActions?.let { actions ->
                {
                    actions.menuBar(appearance.strings).firstOrNull { it.id is ActionId.Open }?.let { actions.onRun(it.id) }
                }
            }
        }
        AppMenuBar(
            strings = appearance.strings,
            onSave = shellViewModel::requestSaveSettings.takeIf { shellViewModel.canSaveSettings },
            onAddProject = shellViewModel::addProject,
            onNewWorktree = shellViewModel::requestNewWorktree.takeIf { shellViewModel.canCreateWorktree },
            onFind = worktreeActions?.onFind,
            worktreeMenu = worktreeActions?.menuBar?.invoke(appearance.strings),
            onWorktreeAction = { id -> worktreeActions?.onRun?.invoke(id) },
            onClearSelection = worktreeActions?.onClearSelection,
            hasWorktreeSelection = worktreeActions?.hasSelection?.invoke() == true,
            isEditingText = TextInputFocus.isActive,
            onShowActive = shellViewModel::selectActive.takeIf { shellViewModel.projects.isNotEmpty() },
            onShowAll = shellViewModel::selectAll.takeIf { shellViewModel.projects.isNotEmpty() },
            onReload = shellViewModel::reload,
            onCommandPalette = shellViewModel::openPalette,
            onToggleSidebar = shellViewModel::toggleSidebar,
            onPreferences = openPreferences,
            onCheckForUpdates = checkForUpdates,
            onTour = appContainer.tour::start,
            onCheckInstallation = { installationCheckOpen = true },
            onCopyDiagnosticReport = copyDiagnosticReport,
            onAbout = { aboutOpen = true },
            onQuit = requestQuit,
        )
        val pathPicker = remember(window) { NativeFolderPicker(owner = { window }) }
        CompositionLocalProvider(LocalShownErrorLog provides appContainer.shownErrorLog, LocalPathPicker provides pathPicker) {
            AppearanceScope(appearance) {
                AppShell(
                    appContainer,
                    shellViewModel,
                    openPreferences,
                    inactivityPreferences,
                    onBoardReady = { boardHolder.value = it },
                    messages = messages,
                    windowShown = windowVisible && !windowState.isMinimized && !appHidden,
                )
            }
        }
    }

    if (preferencesOpen) {
        CompositionLocalProvider(
            LocalShownErrorLog provides appContainer.shownErrorLog,
            LocalWindowExceptionHandlerFactory provides preferencesErrorHandlers,
        ) {
            PreferencesWindow(appearance, appContainer.tools, appContainer.resources, appContainer.claudeHooks, appContainer.herdrPlugin, appContainer.updates, trayPreferences, inactivityPreferences, appContainer.agentNotifications, preferencesFrontRequests, onClose = { preferencesOpen = false })
        }
    }
    if (installationCheckOpen) {
        CompositionLocalProvider(
            LocalShownErrorLog provides appContainer.shownErrorLog,
            LocalWindowExceptionHandlerFactory provides installationCheckErrorHandlers,
        ) {
            InstallationCheckWindow(appearance, appContainer.installationCheck, appContainer.diagnosticReport::build, onClose = { installationCheckOpen = false })
        }
    }
    if (aboutOpen) {
        CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides aboutErrorHandlers) {
            AboutWindow(appearance, onClose = { aboutOpen = false })
        }
    }
}

private fun installDiagnostics(log: DiagnosticsLog) {
    installUncaughtExceptionLogging(log)
    var eventThread: Thread? = null
    SwingUtilities.invokeLater { eventThread = Thread.currentThread() }
    UiFreezeWatchdog(log, post = SwingUtilities::invokeLater, uiThread = { eventThread }).start()
}

private fun runTrayAction(
    action: TrayAction,
    viewModel: ShellViewModel,
    board: WorktreeBoard,
    launches: TrayLaunchWatch,
    showMainWindow: () -> Unit,
    openPreferences: () -> Unit,
    quit: () -> Unit,
) {
    when (action) {
        TrayAction.ShowWindow -> showMainWindow()
        TrayAction.NewWorktree -> {
            showMainWindow()
            if (viewModel.canCreateWorktree) board.openCreateDialog() else viewModel.navigate(ShellDestination.All()) { board.openCreateDialog() }
        }
        is TrayAction.OpenProject -> {
            showMainWindow()
            viewModel.projects.firstOrNull { it.id == action.projectId }?.let(viewModel::selectProject)
        }
        is TrayAction.ShowWorktree -> {
            showMainWindow()
            viewModel.navigate(ShellDestination.All()) { board.revealInAllWorktrees(action.ref) }
        }
        is TrayAction.Run -> {
            launches.started(action.ref, board.actionErrors[action.ref])
            board.perform(action.ref, action.id)
        }
        TrayAction.Preferences -> openPreferences()
        TrayAction.Quit -> quit()
    }
}

private fun isFormerOpenShortcut(event: KeyEvent): Boolean {
    val modifierPressed = if (isMacOs) event.isMetaPressed else event.isCtrlPressed
    return event.type == KeyEventType.KeyDown && event.key == Key.E && modifierPressed && !event.isShiftPressed && !event.isAltPressed
}

private fun requestAppForeground() {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (desktop.isSupported(Desktop.Action.APP_REQUEST_FOREGROUND)) desktop.requestForeground(true)
}

private fun setDockIcon() {
    if (!Taskbar.isTaskbarSupported()) return
    val taskbar = Taskbar.getTaskbar()
    if (!taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) return
    val iconUrl = Thread.currentThread().contextClassLoader.getResource("icons/icon.png") ?: return
    taskbar.iconImage = Toolkit.getDefaultToolkit().createImage(iconUrl)
}
