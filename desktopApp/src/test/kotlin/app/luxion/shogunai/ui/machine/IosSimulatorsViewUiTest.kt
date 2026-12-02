package app.luxion.shogunai.ui.machine

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.SimulatorDevice
import app.luxion.shogunai.domain.model.SimulatorState
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.DeviceStart
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class IosSimulatorsViewUiTest {

    private val orphan = SimulatorDevice("UDID-ORPHAN", "ShogunAi · gone", SimulatorState.SHUTDOWN)
    private val withoutWorktrees = MachineProject(viewProject, emptyList(), setOf(MachineResource.IOS_SIMULATORS))

    @Test
    fun `without a project declaring simulators the view lists nothing`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(), MachineResource.IOS_SIMULATORS, listOf(viewMachineProject())) { machine, open ->
            IosSimulatorsView(machine, open)
        }

        onNodeWithText("iOS simulators").assertIsDisplayed()
        assertTrue(onAllNodesWithText("No ShogunAi simulators yet").fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodesWithText("Daemons can't be inspected on this system").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `simulators that can't be read say so`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(readSimulatorStates = { _, _ -> Result.failure(IllegalStateException()) }), MachineResource.IOS_SIMULATORS) { machine, open ->
            IosSimulatorsView(machine, open)
        }

        onNodeWithText("Daemons can't be inspected on this system").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `simulators being read show nothing else`() = runComposeUiTest {
        val never = CompletableDeferred<Result<Map<String, WorktreeSimulator>>>()
        val shown = showMachine(viewUseCases(readSimulatorStates = { _, _ -> never.await() }), MachineResource.IOS_SIMULATORS) { machine, open ->
            IosSimulatorsView(machine, open)
        }

        assertEquals(MachineLoad.Loading, shown.machine.worktreeSimulators)
        assertTrue(onAllNodesWithText("No ShogunAi simulators yet").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `a simulator starting shows it booting`() = runComposeUiTest {
        val start = CompletableDeferred<Result<DeviceStart<WorktreeSimulator>>>()
        val shown = showMachine(viewUseCases(startSimulator = { _, _ -> start.await() }), MachineResource.IOS_SIMULATORS) { machine, open ->
            IosSimulatorsView(machine, open)
        }

        onAllNodesWithText("Start")[0].performClick()
        waitForIdle()

        onNodeWithText("Booting").assertIsDisplayed()
        assertEquals(1, onAllNodesWithText("Start").fetchSemanticsNodes().size)
        assertTrue(shown.machine.isBusy(viewProject.id, viewMainWorktree.path))
        shown.job.cancel()
    }

    @Test
    fun `only orphans left list them without saying there are no simulators`() = runComposeUiTest {
        val shown = showMachine(
            viewUseCases(readSimulatorOrphans = { Result.success(listOf(orphan)) }),
            MachineResource.IOS_SIMULATORS,
            listOf(withoutWorktrees),
        ) { machine, open -> IosSimulatorsView(machine, open) }

        onNodeWithText("1 orphaned simulator").assertIsDisplayed()
        onNodeWithText("ShogunAi · gone").assertIsDisplayed()
        assertTrue(onAllNodesWithText("No ShogunAi simulators yet").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `deleting orphans asks first, shows its progress, retries a failure and reports`() = runComposeUiTest {
        val deletions = mutableListOf<CompletableDeferred<Result<List<String>>>>()
        var orphans = listOf(orphan)
        val shown = showMachine(
            viewUseCases(
                readSimulatorOrphans = { Result.success(orphans) },
                deleteSimulators = { CompletableDeferred<Result<List<String>>>().also { deletions += it }.await() },
            ),
            MachineResource.IOS_SIMULATORS,
            listOf(withoutWorktrees),
        ) { machine, open -> IosSimulatorsView(machine, open) }

        onNodeWithText("Delete orphans").performClick()
        waitForIdle()
        onNodeWithText("1 simulator whose worktree no longer exists will be deleted.").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertTrue(deletions.isEmpty())

        onNodeWithText("Delete orphans").performClick()
        waitForIdle()
        onAllNodesWithText("Delete orphans").onLast().performClick()
        waitForIdle()
        onNodeWithText("Delete orphans").assertIsNotEnabled()
        deletions.single().complete(Result.failure(IllegalStateException("simctl failed")))
        waitForIdle()
        onNodeWithText("Try again").performClick()
        waitForIdle()
        orphans = emptyList()
        deletions.last().complete(Result.success(listOf(orphan.udid)))
        waitForIdle()

        assertEquals(2, deletions.size)
        onNodeWithText("1 simulator deleted").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("1 simulator deleted").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }
}
