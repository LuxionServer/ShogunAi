package app.luxion.shogunai.ui.machine

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.AttributedDerivedData
import app.luxion.shogunai.domain.model.DerivedDataDeletion
import app.luxion.shogunai.domain.model.DerivedDataFolder
import app.luxion.shogunai.domain.model.DerivedDataKind
import app.luxion.shogunai.domain.model.DerivedDataListing
import app.luxion.shogunai.domain.model.DerivedDataOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class XcodeDerivedDataStatesUiTest {

    private val gigabyte = 1_073_741_824L

    private val owned = AttributedDerivedData(
        DerivedDataFolder("/dd/Owned", "${viewTaskWorktree.path}/App.xcodeproj", gigabyte, Instant.now()),
        DerivedDataOwner.Worktree(viewTaskWorktree.path),
    )
    private val onUnavailableVolume = AttributedDerivedData(
        DerivedDataFolder("/dd/Kept", "/Volumes/External/Kept.xcodeproj", gigabyte, null),
        DerivedDataOwner.UnavailableVolume,
    )
    private val orphan = AttributedDerivedData(
        DerivedDataFolder("/dd/Gone", "/home/dev/projects/gone/Gone.xcodeproj", gigabyte, null),
        DerivedDataOwner.Orphaned,
    )

    @Test
    fun `derived data that can't be inspected says so`() = runComposeUiTest {
        val shown = showMachine(viewUseCases(listDerivedData = { Result.failure(IllegalStateException()) }), MachineResource.XCODE_DERIVED_DATA) { machine, open ->
            XcodeDerivedDataView(machine, open)
        }

        onNodeWithText("DerivedData can't be inspected on this system").assertIsDisplayed()
        shown.job.cancel()
    }

    @Test
    fun `derived data being listed shows nothing else`() = runComposeUiTest {
        val never = CompletableDeferred<Result<DerivedDataListing>>()
        val shown = showMachine(viewUseCases(listDerivedData = { never.await() }), MachineResource.XCODE_DERIVED_DATA) { machine, open ->
            XcodeDerivedDataView(machine, open)
        }

        onNodeWithText("Xcode DerivedData").assertIsDisplayed()
        assertEquals(MachineLoad.Loading, shown.machine.derivedData)
        assertTrue(onAllNodesWithText("No DerivedData folders on this machine").fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `owned folders open their worktree and folders on unavailable volumes are kept`() = runComposeUiTest {
        val listing = DerivedDataListing(listOf(owned, onUnavailableVolume, orphan), null)
        val shown = showMachine(viewUseCases(listDerivedData = { Result.success(listing) }), MachineResource.XCODE_DERIVED_DATA) { machine, open ->
            XcodeDerivedDataView(machine, open)
        }

        onNodeWithText("just now").assertIsDisplayed()
        onNodeWithText("kept: unavailable volume").assertIsDisplayed()
        onNodeWithText("1 folder is on an unavailable volume and is kept").assertIsDisplayed()
        onNodeWithText("main-repo · TASK-1").performClick()

        assertEquals(listOf("main-repo" to viewTaskWorktree.path), shown.opened)
        shown.job.cancel()
    }

    @Test
    fun `deleting orphans asks first, retries a failure and reports what was freed`() = runComposeUiTest {
        var deletions = 0
        val listing = DerivedDataListing(listOf(owned, orphan), null)
        val shown = showMachine(
            viewUseCases(
                listDerivedData = { Result.success(listing) },
                deleteOrphanedDerivedData = {
                    deletions++
                    if (deletions == 1) Result.failure(IllegalStateException("disk busy")) else Result.success(DerivedDataDeletion(deleted = listOf(orphan.folder)))
                },
            ),
            MachineResource.XCODE_DERIVED_DATA,
        ) { machine, open -> XcodeDerivedDataView(machine, open) }

        onNodeWithText("Delete orphans").performClick()
        waitForIdle()
        onNodeWithText("Delete orphans?").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Delete orphans?").fetchSemanticsNodes().isEmpty())
        assertEquals(0, deletions)

        onNodeWithText("Delete orphans").performClick()
        waitForIdle()
        onNodeWithText("1 DerivedData folder whose project no longer exists will be deleted", substring = true).assertIsDisplayed()
        onAllNodesWithText("Delete orphans").onLast().performClick()
        waitForIdle()
        onNodeWithText("Try again").performClick()
        waitForIdle()

        assertEquals(2, deletions)
        onNodeWithText("1 DerivedData folder deleted · 1.0 GB freed").assertIsDisplayed()
        onNodeWithContentDescription("Close message").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("1 DerivedData folder deleted", substring = true).fetchSemanticsNodes().isEmpty())
        shown.job.cancel()
    }

    @Test
    fun `deleting build folders whose size is still unknown asks without a total`() = runComposeUiTest {
        val build = AttributedDerivedData(
            DerivedDataFolder("${viewTaskWorktree.path}/.build", viewTaskWorktree.path, null, null, kind = DerivedDataKind.SWIFT_BUILD),
            DerivedDataOwner.Worktree(viewTaskWorktree.path),
        )
        val never = CompletableDeferred<Unit>()
        val shown = showMachine(
            viewUseCases(
                listDerivedData = { Result.success(DerivedDataListing(listOf(build), null)) },
                measureDerivedData = { _, _ -> flow { never.await() } },
            ),
            MachineResource.XCODE_DERIVED_DATA,
        ) { machine, open -> XcodeDerivedDataView(machine, open) }

        onNodeWithText("1 .build folder · Calculating…").assertIsDisplayed()
        onNodeWithText("Delete unused .build").performClick()
        waitForIdle()
        onNodeWithText("The .build folders of worktrees not in use will be deleted, out of 1. ", substring = true).assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()

        assertTrue(onAllNodesWithText("Delete unused .build folders?").fetchSemanticsNodes().isEmpty())
        assertTrue(shown.machine.swiftBuilds.report == null)
        shown.job.cancel()
    }
}
