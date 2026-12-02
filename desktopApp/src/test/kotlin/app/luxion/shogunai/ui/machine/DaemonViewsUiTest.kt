package app.luxion.shogunai.ui.machine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.DaemonKind
import app.luxion.shogunai.domain.model.DaemonProcess
import app.luxion.shogunai.domain.model.DaemonState
import app.luxion.shogunai.domain.model.DaemonStopFailure
import app.luxion.shogunai.domain.model.DaemonStopReport
import app.luxion.shogunai.domain.model.GradleProvider
import app.luxion.shogunai.domain.model.MavenDaemonProcess
import app.luxion.shogunai.domain.model.MavenDaemonStopReport
import app.luxion.shogunai.domain.model.PoolUsage
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.ui.components.ErrorFixActions
import app.luxion.shogunai.ui.components.LocalErrorFixActions
import app.luxion.shogunai.ui.i18n.EnglishStrings
import kotlinx.coroutines.CompletableDeferred
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DaemonViewsUiTest {

    private fun gradleDaemon(pid: Long, state: DaemonState, kind: DaemonKind = DaemonKind.GRADLE) =
        DaemonProcess(pid, kind, "8.10", 0, null, state)

    private fun gradleProject(name: String, settings: GradleProvider?) = MachineProject(
        Project(name, name, ProjectConfig("/home/dev/projects/$name", "/home/dev/projects", emptyList())),
        emptyList(),
        setOf(MachineResource.GRADLE_DAEMONS),
        gradleSettings = settings,
    )

    @Test
    fun `gradle daemons that can't be inspected say so`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(listDaemons = { Result.failure(IllegalStateException()) }), MachineResource.GRADLE_DAEMONS) { machine, open ->
            GradleDaemonsView(machine, open)
        }

        onNodeWithText("Daemons can't be inspected on this system").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `gradle daemons being listed show nothing else`() = runComposeUiTest {
        val never = CompletableDeferred<Result<List<DaemonProcess>>>()
        val shown = showMachine(viewUseCases(listDaemons = { never.await() }), MachineResource.GRADLE_DAEMONS) { machine, open ->
            GradleDaemonsView(machine, open)
        }

        onNodeWithText("Gradle daemons").assertIsDisplayed()
        assertEquals(MachineLoad.Loading, shown.machine.gradleDaemons)
        assertTrue(onAllNodesWithText("No Gradle or Kotlin daemons running").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `a failed stop is shown with a retry, and a stop that works is reported until dismissed`() = runComposeUiTest {
        val stops = mutableListOf<List<Long>?>()
        var answer: Result<DaemonStopReport> = Result.failure(IllegalStateException("kill failed"))
        val shown = showMachine(
            viewUseCases(
                listDaemons = { Result.success(listOf(gradleDaemon(1, DaemonState.Idle(Instant.now())), gradleDaemon(2, DaemonState.Untracked, DaemonKind.KOTLIN))) },
                stopDaemons = { pids -> stops += pids; answer },
            ),
            MachineResource.GRADLE_DAEMONS,
        ) { machine, open -> GradleDaemonsView(machine, open) }

        onNodeWithText("Kotlin compiler · PID 2").assertIsDisplayed()
        onNodeWithText("Stop idle daemons").performClick()
        waitForIdle()
        answer = Result.success(DaemonStopReport(failures = listOf(DaemonStopFailure(1, "denied"))))
        onNodeWithText("Try again").performClick()
        waitForIdle()

        assertEquals(listOf<List<Long>?>(null, null), stops)
        onNodeWithText("0 daemons stopped, 1 couldn't be stopped").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("0 daemons stopped", substring = true).fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `projects with gradle settings list them and projects without don't`() = runComposeUiTest {
        val projects = listOf(gradleProject("api", GradleProvider(idleTimeoutMinutes = 30)), gradleProject("web", GradleProvider()), gradleProject("docs", null))
        val shown = showMachine(viewUseCases(), MachineResource.GRADLE_DAEMONS, projects) { machine, open -> GradleDaemonsView(machine, open) }

        onNodeWithText("api · Worktree builds", substring = true).assertIsDisplayed()
        assertTrue(onAllNodesWithText("web · ", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodesWithText("docs · ", substring = true).fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `the pool usage offers to change it in the preferences`() = runComposeUiTest {
        var preferencesOpened = 0
        val actions = ErrorFixActions(openProjectSettings = {}, openPreferences = { preferencesOpened++ })
        val shown = showMachine(
            viewUseCases(readPool = { kind, _, _, _ -> Result.success(PoolUsage(kind, 4, 4, emptyList())) }),
            MachineResource.GRADLE_DAEMONS,
        ) { machine, open ->
            CompositionLocalProvider(LocalErrorFixActions provides actions) { GradleDaemonsView(machine, open) }
        }

        onNodeWithText("0 of 4 in use").assertIsDisplayed()
        onNodeWithText("Change in Preferences").performClick()

        assertEquals(1, preferencesOpened)
        shown.job.cancel()
    }

    @Test
    fun `a maven daemon whose state is unknown or untracked reads as unknown`() {
        assertEquals("state unknown", mavenDaemonStateText(DaemonState.Unknown, EnglishStrings))
        assertEquals("state unknown", mavenDaemonStateText(DaemonState.Untracked, EnglishStrings))
    }

    @Test
    fun `maven daemons that can't be inspected say so`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(listMavenDaemons = { Result.failure(IllegalStateException()) }), MachineResource.MAVEN_DAEMONS) { machine, open ->
            MavenDaemonsView(machine, open)
        }

        onNodeWithText("Maven daemons can't be inspected on this system").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `maven daemons being listed show nothing else`() = runComposeUiTest {
        val never = CompletableDeferred<Result<List<MavenDaemonProcess>>>()
        val shown = showMachine(viewUseCases(listMavenDaemons = { never.await() }), MachineResource.MAVEN_DAEMONS) { machine, open ->
            MavenDaemonsView(machine, open)
        }

        onNodeWithText("Maven daemons").assertIsDisplayed()
        assertEquals(MachineLoad.Loading, shown.machine.mavenDaemons)
        assertTrue(onAllNodesWithText("No Maven daemons running").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `an idle maven daemon is stopped, a failure retried and the report dismissed`() = runComposeUiTest {
        val stops = mutableListOf<List<Long>?>()
        var answer: Result<MavenDaemonStopReport> = Result.failure(IllegalStateException("kill failed"))
        val idle = MavenDaemonProcess(7, 0, null, DaemonState.Idle(Instant.now()))
        val busy = MavenDaemonProcess(8, 0, null, DaemonState.Busy)
        val shown = showMachine(
            viewUseCases(listMavenDaemons = { Result.success(listOf(idle, busy)) }, stopMavenDaemons = { pids -> stops += pids; answer }),
            MachineResource.MAVEN_DAEMONS,
        ) { machine, open -> MavenDaemonsView(machine, open) }

        onNodeWithText("busy").assertIsDisplayed()
        onNodeWithText("idle · just now").assertIsDisplayed()
        onAllNodesWithText("Stop")[0].performClick()
        waitForIdle()
        answer = Result.success(MavenDaemonStopReport(stopped = listOf(idle)))
        onNodeWithText("Try again").performClick()
        waitForIdle()

        assertEquals(listOf<List<Long>?>(listOf(7L), listOf(7L)), stops)
        onNodeWithText("1 daemon stopped").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("1 daemon stopped").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }
}
