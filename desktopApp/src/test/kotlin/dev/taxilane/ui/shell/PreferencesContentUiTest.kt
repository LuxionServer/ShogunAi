package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.FakeClipboardWriter
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeNotificationPreferenceRepository
import dev.taxilane.domain.FakeRunnerNotificationSource
import dev.taxilane.domain.RecordingSystemNotifier
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.FakeToolDetector
import dev.taxilane.domain.FakeToolPreferenceRepository
import dev.taxilane.domain.FakeUpdatePreferenceRepository
import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.io.ThemePreferenceRepository
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.InstallationReport
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.ThemeMode
import dev.taxilane.domain.model.UpdateCheck
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.HerdrPluginHealth
import dev.taxilane.domain.usecase.ResolveResourceLimitsUseCase
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.tray.TrayPreferences
import dev.taxilane.ui.notifications.AgentNotificationWatch
import dev.taxilane.ui.notifications.NotificationsSection
import dev.taxilane.ui.notifications.NotifyBlockedTag
import dev.taxilane.ui.notifications.NotifyDoneTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import dev.taxilane.ui.worktree.InactivityPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalTestApi::class)
class PreferencesContentUiTest {

    private val shellPreferences = FakeShellPreferenceRepository()
    private val notificationPreferences = FakeNotificationPreferenceRepository()
    private val notifications = AgentNotificationWatch(
        notificationPreferences,
        FakeRunnerNotificationSource(),
        RecordingSystemNotifier(),
        { AppLanguage.ENGLISH },
        CoroutineScope(Dispatchers.Unconfined),
    )

    private val appearance = Appearance(
        object : ThemePreferenceRepository {
            override fun load() = ThemeMode.SYSTEM
            override fun save(mode: ThemeMode) = Unit
        },
        object : LanguagePreferenceRepository {
            override fun load() = AppLanguage.ENGLISH
            override fun save(language: AppLanguage) = Unit
        },
    )

    private fun hooks() = ClaudeHooksState(
        hooks = ClaudeCodeHooks(FakeFileManager()),
        settingsPath = { "/home/dev/.claude/settings.json" },
        tool = CommandLineTool(
            os = HostOs.MACOS,
            appLauncher = null,
            home = "/home/dev",
            pathFolders = { listOf("/usr/local/bin") },
            userBinFolders = listOf("/usr/local/bin"),
            findTaxilane = { "/usr/local/bin/taxilane" },
            files = FakeLauncherFiles(),
            userPath = object : UserPathEntries {
                override suspend fun contains(folder: String) = false
                override suspend fun add(folder: String) = Unit
                override suspend fun remove(folder: String) = Unit
            },
        ),
        noticeDismissedStore = { true },
        rememberNoticeDismissed = {},
    )

    @Test
    fun `opening the preferences reads the tools, the hooks and the Herdr plugin`() = runComposeUiTest {
        val tools = ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector(DetectedTools()))
        val resourceLimits = FakeResourceLimitsRepository()
        val claudeHooks = hooks()
        val herdrPlugin = HerdrPluginSettings(HerdrPluginHealth(FakeHerdrClient()))
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme {
                    PreferencesContent(
                        appearance = appearance,
                        tools = tools,
                        resources = ResourcePreferences(resourceLimits, ResolveResourceLimitsUseCase(resourceLimits, FakeMachineCapacity()), showsSimulators = true),
                        claudeHooks = claudeHooks,
                        herdrPlugin = herdrPlugin,
                        updates = UpdateState({ Result.success(UpdateCheck.UpToDate(AppVersion(1, 0, 0))) }, FakeUpdatePreferenceRepository(), FakeClipboardWriter(), {}),
                        tray = TrayPreferences(shellPreferences, isSupported = true),
                        inactivity = InactivityPreferences(shellPreferences),
                        notifications = notifications,
                    )
                }
            }
        }

        waitUntil { tools.detected != null && claudeHooks.toolStatus != null && herdrPlugin.status != null }

        onNodeWithText(EnglishStrings.appearanceLabel).assertIsDisplayed()
        onNodeWithText(EnglishStrings.notificationsLabel).assertExists()
        assertEquals(CommandLineToolState.AVAILABLE, claudeHooks.toolStatus?.state)
    }

    @Test
    fun `the notification switches start at blocked only and save each change`() = runComposeUiTest {
        setContent { MaterialTheme { Column { NotificationsSection(notifications) } } }

        onNodeWithTag(NotifyBlockedTag).assertIsOn()
        onNodeWithTag(NotifyDoneTag).assertIsOff()
        onNodeWithTag(NotifyDoneTag).performClick()
        onNodeWithTag(NotifyBlockedTag).performClick()

        assertEquals(NotificationPreferences(blocked = false, done = true), notificationPreferences.stored)
        onNodeWithText(EnglishStrings.notifyWhenDone).assertIsDisplayed()
    }

    @Test
    fun `each theme has its label`() {
        assertEquals(
            listOf(EnglishStrings.themeLight, EnglishStrings.themeDark, EnglishStrings.themeSystem),
            listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).map { it.label(EnglishStrings) },
        )
    }

    @Test
    fun `clearing the inactivity field keeps the saved days`() = runComposeUiTest {
        val inactivity = InactivityPreferences(shellPreferences)
        setContent { MaterialTheme { InactivitySection(inactivity) } }

        onNodeWithTag(InactivityFieldTag).performTextClearance()

        assertEquals(shellPreferences.loadInactiveAfterDays(), inactivity.days)
    }

    @Test
    fun `the installation panel runs the check on opening, again on request, and copies the report`() = runComposeUiTest {
        var runs = 0
        val report = InstallationReport(
            listOf(InstallationCheck(CheckState.NOT_FOUND, InstallationFinding.TaxilaneCommand(CommandLineToolState.MISSING, null, null, false))),
        )
        val state = InstallationCheckState {
            runs++
            report
        }
        val clipboard = RecordingClipboard()
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings, LocalClipboard provides clipboard) {
                MaterialTheme { InstallationCheckPanel(state) { "diagnostic report" } }
            }
        }

        waitUntil { runs == 1 }
        onNodeWithText(EnglishStrings.installationState(CheckState.NOT_FOUND)).assertIsDisplayed()
        onNodeWithText(EnglishStrings.installationCheckAgain).performClick()
        waitUntil { runs == 2 }
        onNodeWithText(EnglishStrings.menuCopyDiagnosticReport).performClick()
        waitUntil { clipboard.entries.isNotEmpty() }

        onNodeWithText(EnglishStrings.copied).assertIsDisplayed()
        assertNotNull(clipboard.entries.single())
    }
}
