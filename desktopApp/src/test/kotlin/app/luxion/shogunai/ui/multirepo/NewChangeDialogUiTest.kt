package app.luxion.shogunai.ui.multirepo

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.io.ApprovalDecision
import app.luxion.shogunai.domain.model.BranchType
import app.luxion.shogunai.domain.model.Multirepo
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.RepositoryApprovalSubject
import app.luxion.shogunai.domain.model.RunnerId
import app.luxion.shogunai.domain.model.RunnerOpening
import app.luxion.shogunai.domain.model.RunnerOutcome
import app.luxion.shogunai.domain.usecase.GroupRepositoryOutcome
import app.luxion.shogunai.domain.usecase.GroupRepositoryResult
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.i18n.describe
import app.luxion.shogunai.ui.worktree.DialogRepositoryApproval
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NewChangeDialogUiTest {

    private val membership = MultirepoMembership(
        Multirepo("/home/dev/projects/product", MultirepoDeclaration(mapOf("app" to "app", "api" to "api"), "../w", listOf("app", "api")), approved = true),
        mapOf("app-id" to "app", "api-id" to "api"),
    )

    @Test
    fun `the dialog edits the change before it is created`() = runComposeUiTest {
        val change = NewChange(membership, installedRunners = setOf(RunnerId.HERDR))
        var confirmed = 0
        var dismissed = 0
        setContent {
            MaterialTheme { NewChangeDialog(change, DialogRepositoryApproval(), onConfirm = { confirmed++ }, onDismiss = { dismissed++ }) }
        }

        onNodeWithText(EnglishStrings.createChange).assertIsNotEnabled()
        change.updateTaskId("TASK..1")
        onNodeWithText(EnglishStrings.invalidTaskId).assertIsDisplayed()
        change.updateTaskId("TASK-1")
        onNodeWithText("fix").performClick()
        onNodeWithText(EnglishStrings.fetchFirstLabel).assertIsDisplayed()
        onNodeWithText("Herdr").performClick()
        onNodeWithText(EnglishStrings.createChange).performClick()
        onNodeWithText(EnglishStrings.cancel).performClick()

        assertEquals(BranchType.FIX, change.branchType)
        assertEquals(RunnerId.HERDR, change.runner)
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun `the dialog's checkboxes change the selection and the fetch`() = runComposeUiTest {
        val change = NewChange(membership)
        setContent {
            MaterialTheme { NewChangeDialog(change, DialogRepositoryApproval(), onConfirm = {}, onDismiss = {}) }
        }

        onAllNodes(isToggleable()).let { boxes ->
            boxes[0].performClick()
            boxes[2].performClick()
        }

        waitForIdle()
        assertEquals(setOf("app"), change.selected)
        assertTrue(change.fetchFirst)
    }

    @Test
    fun `the dialog shows its progress and can't be cancelled while creating`() = runComposeUiTest {
        val change = NewChange(membership, installedRunners = setOf(RunnerId.HERDR)).apply {
            updateTaskId("TASK-1")
            isCreating = true
            error = IllegalStateException("network down")
        }
        val shown = EnglishStrings.describe(IllegalStateException("network down")).summary
        setContent {
            MaterialTheme { NewChangeDialog(change, DialogRepositoryApproval(), onConfirm = {}, onDismiss = {}) }
        }

        onNodeWithText(EnglishStrings.cancel).assertIsNotEnabled()
        onNodeWithText("Herdr").performClick()
        assertNull(change.runner)
        onNodeWithText(shown).assertIsDisplayed()
    }

    @Test
    fun `the dialog asks to approve a repository's commands and resolves the decision`() = runComposeUiTest {
        val change = NewChange(membership).apply { updateTaskId("TASK-1") }
        val approval = DialogRepositoryApproval()
        val decisions = mutableListOf<ApprovalDecision>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { decisions += approval.decide("/home/dev/projects/product/app", RepositoryApprovalSubject(listOf(listOf("npm", "install")))) }
        setContent {
            MaterialTheme { NewChangeDialog(change, approval, onConfirm = {}, onDismiss = {}) }
        }

        onNodeWithText(EnglishStrings.runAndRemember).performClick()
        waitUntil { decisions.isNotEmpty() }
        scope.launch { decisions += approval.decide("/home/dev/projects/product/api", RepositoryApprovalSubject(listOf(listOf("make")))) }
        onNodeWithText(EnglishStrings.skipCommands).performClick()
        waitUntil { decisions.size == 2 }

        assertEquals(listOf(ApprovalDecision.APPROVE, ApprovalDecision.SKIP), decisions)
        assertNull(approval.pending)
    }

    @Test
    fun `the dialog labels every result and opening of a created change`() = runComposeUiTest {
        val change = NewChange(
            MultirepoMembership(membership.multirepo, mapOf("a" to "app", "b" to "api", "c" to "docs", "d" to "web")),
            installedRunners = setOf(RunnerId.HERDR),
        ).apply {
            updateTaskId("TASK-1")
            results = listOf(
                GroupRepositoryResult("app", GroupRepositoryOutcome.EXISTING),
                GroupRepositoryResult("api", GroupRepositoryOutcome.SKIPPED, blockedBy = listOf("api")),
                GroupRepositoryResult("docs", GroupRepositoryOutcome.FAILED),
                GroupRepositoryResult("web", GroupRepositoryOutcome.CREATED),
            )
            openings = mapOf(
                "app" to Result.success(RunnerOpening(RunnerId.HERDR, RunnerOutcome.OPENED, "pane", null)),
                "web" to Result.success(RunnerOpening(RunnerId.HERDR, RunnerOutcome.FOCUSED, "pane", "Claude")),
            )
        }
        setContent {
            MaterialTheme { NewChangeDialog(change, DialogRepositoryApproval(), onConfirm = {}, onDismiss = {}) }
        }

        onNodeWithText(EnglishStrings.groupRepositoryExisting).assertIsDisplayed()
        onNodeWithText(EnglishStrings.groupRepositorySkipped(listOf("api"))).assertIsDisplayed()
        onNodeWithText(EnglishStrings.groupRepositoryFailed("")).assertIsDisplayed()
        onNodeWithText(EnglishStrings.runnerOpened).assertIsDisplayed()
        onNodeWithText(EnglishStrings.runnerAgentFocused).assertIsDisplayed()
        onNodeWithText(EnglishStrings.close).assertIsDisplayed()
        onNodeWithText(EnglishStrings.createChange).assertDoesNotExist()
    }

    @Test
    fun `every notice has its message`() {
        val strings = EnglishStrings

        assertEquals(strings.repositoryAddedToGroup("app", "TASK-1"), strings.multirepoNoticeMessage(MultirepoNotice.AddedToGroup("app", "TASK-1")))
        assertEquals(strings.changeCreated("TASK-1", listOf("app")), strings.multirepoNoticeMessage(MultirepoNotice.ChangeCreated("TASK-1", listOf("app"))))
        assertEquals(strings.multirepoAgentOpened, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.HERDR, RunnerOutcome.OPENED)))
        assertEquals(strings.multirepoAgentStarted, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.HERDR, RunnerOutcome.STARTED_AGENT)))
        assertEquals(strings.multirepoAgentFocused, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.HERDR, RunnerOutcome.FOCUSED)))
        assertEquals(strings.multirepoAgentStartedInOrca, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.ORCA, RunnerOutcome.OPENED)))
        assertEquals(strings.multirepoAgentStartedInOrca, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.ORCA, RunnerOutcome.STARTED_AGENT)))
        assertEquals(strings.multirepoAgentFocusedInOrca, strings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.ORCA, RunnerOutcome.FOCUSED)))
        assertEquals(
            strings.groupOpenedInOrca("TASK-1", listOf("app"), listOf("api")),
            strings.multirepoNoticeMessage(MultirepoNotice.GroupOpenedInOrca("TASK-1", listOf("app" to RunnerOutcome.STARTED_AGENT, "api" to RunnerOutcome.FOCUSED))),
        )
        assertFalse(strings.multirepoNoticeMessage(MultirepoNotice.Failed(IllegalStateException("boom"))).isEmpty())
    }
}
