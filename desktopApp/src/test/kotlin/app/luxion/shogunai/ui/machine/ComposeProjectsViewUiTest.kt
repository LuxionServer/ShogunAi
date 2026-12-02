package app.luxion.shogunai.ui.machine

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.ComposeDownFailure
import app.luxion.shogunai.domain.model.ComposeDownReport
import app.luxion.shogunai.domain.model.ComposeLeftoversReport
import app.luxion.shogunai.domain.model.ComposeOwner
import app.luxion.shogunai.domain.model.ComposeProject
import app.luxion.shogunai.domain.model.ComposeResource
import app.luxion.shogunai.domain.model.ComposeResourceFailure
import app.luxion.shogunai.domain.model.ComposeResourceKind
import app.luxion.shogunai.domain.model.WorktreeComposeProject
import app.luxion.shogunai.domain.model.WorktreeError
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ComposeProjectsViewUiTest {

    private val network = ComposeResource(ComposeResourceKind.NETWORK, "n1", "main-repo-task-9_default", "main-repo-task-9")
    private val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "main-repo-task-9_db", "main-repo-task-9")

    private fun composeProject(name: String, owner: ComposeOwner) =
        WorktreeComposeProject(ComposeProject(name, "running(1)", emptyList()), owner)

    private val listed = listOf(
        composeProject("main-repo-task-1", ComposeOwner.Worktree(viewTaskWorktree.path)),
        composeProject("main-repo-task-9", ComposeOwner.RemovedWorktree),
    )

    @Test
    fun `docker unavailable shows why and trying again lists the projects`() = runComposeUiTest {
        var docker: Result<List<WorktreeComposeProject>> = Result.failure(WorktreeError.DockerUnavailable("daemon not running"))
        val shown = showMachine(viewUseCases(listComposeProjects = { _, _, _ -> docker }), MachineResource.COMPOSE_PROJECTS) { machine, open ->
            ComposeProjectsView(machine, open)
        }

        onNodeWithText("Docker isn't available. Start Docker Desktop or the Docker daemon, then try again.").assertIsDisplayed()
        docker = Result.success(emptyList())
        onNodeWithText("Try again").performClick()
        waitForIdle()

        onNodeWithText("No Compose projects for the worktrees").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `while the projects load nothing else is shown`() = runComposeUiTest {
        val never = CompletableDeferred<Result<List<WorktreeComposeProject>>>()
        val shown = showMachine(viewUseCases(listComposeProjects = { _, _, _ -> never.await() }), MachineResource.COMPOSE_PROJECTS) { machine, open ->
            ComposeProjectsView(machine, open)
        }

        onNodeWithText("Compose projects").assertIsDisplayed()
        assertTrue(onAllNodesWithText("No Compose projects for the worktrees").fetchSemanticsNodes().isEmpty())
        assertEquals(MachineLoad.Loading, shown.machine.composeProjectList)
        shown.job.cancel()
    }

    @Test
    fun `projects show their worktree, which opens, or that it was removed`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(listComposeProjects = { _, _, _ -> Result.success(listed) }), MachineResource.COMPOSE_PROJECTS) { machine, open ->
            ComposeProjectsView(machine, open)
        }

        onNodeWithText("2 projects").assertIsDisplayed()
        onNodeWithText("removed worktree").assertIsDisplayed()
        onNodeWithText("Containers and networks are removed; volumes are kept.").assertIsDisplayed()
        onNodeWithText("main-repo · TASK-1").performClick()

        assertEquals(listOf("main-repo" to viewTaskWorktree.path), shown.opened)
        shown.job.cancel()
    }

    @Test
    fun `taking down shows its progress and then its report, which can be dismissed`() = runComposeUiTest {
        val down = CompletableDeferred<ComposeDownReport>()
        val shown = showMachine(
            viewUseCases(listComposeProjects = { _, _, _ -> Result.success(listed) }, takeDownComposeProjects = { down.await() }),
            MachineResource.COMPOSE_PROJECTS,
        ) { machine, open -> ComposeProjectsView(machine, open) }

        onNodeWithText("Take down the projects of removed worktrees").performClick()
        waitForIdle()
        onNodeWithText("Take down the projects of removed worktrees").assertIsNotEnabled()
        assertTrue(shown.machine.isTakingDownCompose)

        down.complete(ComposeDownReport(takenDown = listOf("main-repo-task-9")))
        waitForIdle()
        onNodeWithText("1 project taken down").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()

        assertTrue(onAllNodesWithText("1 project taken down").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `a project that couldn't be taken down is reported`() = runComposeUiTest {
        val shown = showMachine(
            viewUseCases(
                listComposeProjects = { _, _, _ -> Result.success(listed) },
                takeDownComposeProjects = { ComposeDownReport(failures = listOf(ComposeDownFailure("main-repo-task-9", "in use"))) },
            ),
            MachineResource.COMPOSE_PROJECTS,
        ) { machine, open -> ComposeProjectsView(machine, open) }

        onNodeWithText("Take down the projects of removed worktrees").performClick()
        waitForIdle()

        onNodeWithText("0 projects taken down\nCouldn't take down main-repo-task-9: in use").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `leftovers are removed keeping their volumes, with progress and a report`() = runComposeUiTest {
        val removal = CompletableDeferred<ComposeLeftoversReport>()
        val removals = mutableListOf<Boolean>()
        val shown = showMachine(
            viewUseCases(
                listComposeLeftovers = { _, _ -> Result.success(listOf(network, volume)) },
                removeComposeLeftovers = { _, _, removeVolumes -> removals += removeVolumes; removal.await() },
            ),
            MachineResource.COMPOSE_PROJECTS,
        ) { machine, open -> ComposeProjectsView(machine, open) }

        onNodeWithText("Left by removed worktrees").assertIsDisplayed()
        onNodeWithText("Network").assertIsDisplayed()
        onNodeWithText("Volume").assertIsDisplayed()
        onNodeWithText("Remove networks and images").performClick()
        waitForIdle()
        onNodeWithText("Remove networks and images").assertIsNotEnabled()
        onNodeWithText("Remove volumes too").assertIsNotEnabled()

        removal.complete(ComposeLeftoversReport(removed = listOf(network), failures = listOf(ComposeResourceFailure(volume, "in use"))))
        waitForIdle()

        assertEquals(listOf(false), removals)
        onNodeWithText("1 Docker resource removed\nCouldn't remove main-repo-task-9_db: in use").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("1 Docker resource removed", substring = true).fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `removing the volumes too asks first and can be cancelled`() = runComposeUiTest {
        val removals = mutableListOf<Boolean>()
        val shown = showMachine(
            viewUseCases(
                listComposeLeftovers = { _, _ -> Result.success(listOf(network, volume)) },
                removeComposeLeftovers = { _, resources, removeVolumes -> removals += removeVolumes; ComposeLeftoversReport(removed = resources) },
            ),
            MachineResource.COMPOSE_PROJECTS,
        ) { machine, open -> ComposeProjectsView(machine, open) }

        onNodeWithText("Remove volumes too").performClick()
        waitForIdle()
        onNodeWithText("Remove the volumes?").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Remove the volumes?").fetchSemanticsNodes().isEmpty())
        assertTrue(removals.isEmpty())

        onNodeWithText("Remove volumes too").performClick()
        waitForIdle()
        onNodeWithText("Remove volumes").performClick()
        waitForIdle()

        assertEquals(listOf(true), removals)
        onNodeWithText("2 Docker resources removed").assertIsDisplayed()
        shown.job.cancel()
    }
}
