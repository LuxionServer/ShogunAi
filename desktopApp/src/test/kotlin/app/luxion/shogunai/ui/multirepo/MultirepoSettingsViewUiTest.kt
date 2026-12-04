package app.luxion.shogunai.ui.multirepo

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.AgentLaunchConfig
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.SharedVariablesDeclaration
import app.luxion.shogunai.domain.model.WorkspaceSetting
import app.luxion.shogunai.ui.i18n.EnglishStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MultirepoSettingsViewUiTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"
    private val api = "$product/product-api"

    private fun setup(declaration: MultirepoDeclaration?, folderIsRepository: Boolean = false, approved: Boolean = true) =
        FakeMultirepoSetup(repositories = setOfNotNull(app, api, product.takeIf { folderIsRepository })).apply {
            declaration?.let { declarations[product] = it }
            if (approved) this.approved += product
        }

    private fun state(setup: FakeMultirepoSetup) = MultirepoSettingsState(product, setup, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `a multirepo that no longer exists says so`() = runComposeUiTest {
        setContent { MaterialTheme { MultirepoSettingsView(state(setup(null)), onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithText(EnglishStrings.multirepoNotFound).assertIsDisplayed()
        onNodeWithText(EnglishStrings.deleteMultirepo).assertDoesNotExist()
    }

    @Test
    fun `a multirepo without repositories under review shows no header and offers no variable`() = runComposeUiTest {
        val state = state(setup(MultirepoDeclaration(worktreesRoot = "../product-worktrees", agent = AgentLaunchConfig(agentCommand = "claude")), approved = false))
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithText(EnglishStrings.declaredAgentIgnored).performScrollTo().assertIsDisplayed()
        onNodeWithTag("add-shared-variable").performScrollTo().assertIsNotEnabled()
        onNodeWithText(EnglishStrings.useWorktreesFolder("/home/dev/projects/product-worktrees/…")).performScrollTo().assertIsDisplayed()
        assertEquals(1, onAllNodesWithText(EnglishStrings.multirepoAliasLabel).fetchSemanticsNodes().size)
        state.newAlias = "docs"
        onNodeWithText(EnglishStrings.useWorktreesFolder("/home/dev/projects/product-worktrees/docs")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a repository is renamed and removed from its row`() = runComposeUiTest {
        val setup = setup(MultirepoDeclaration(mapOf("app" to app, "api" to api), "../product-worktrees"))
        val state = state(setup)
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithTag("repository-alias-app").performScrollTo().performTextInput("web")
        onNodeWithText(EnglishStrings.rename).performClick()
        waitUntil { setup.declarations.getValue(product).repos.keys.any { "web" in it } }
        onAllNodes(hasContentDescription(EnglishStrings.remove))[0].performScrollTo().performClick()
        waitUntil { setup.declarations.getValue(product).repos.size == 1 }

        assertEquals(mapOf("api" to api), setup.declarations.getValue(product).repos)
    }

    @Test
    fun `a declared workspace's alias is edited and its checkbox can't be unchecked`() = runComposeUiTest {
        val state = state(setup(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", workspace = WorkspaceSetting(alias = "root")), folderIsRepository = true))
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithText(EnglishStrings.workspaceDetectedMark).assertDoesNotExist()
        onNodeWithText(EnglishStrings.workspaceTurnedOff).assertDoesNotExist()
        onAllNodes(isToggleable())[1].performScrollTo().assertIsNotEnabled()
        onNode(hasText("root") and hasSetTextAction()).performScrollTo().performTextInput("Base ")

        waitUntil { state.workspaceAlias != "root" }
        assertTrue("base" in state.workspaceAlias)
        assertEquals(state.workspaceAlias.trim().lowercase(), state.workspaceAlias)
    }

    @Test
    fun `a detected workspace is declared from its checkbox`() = runComposeUiTest {
        val state = state(setup(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees"), folderIsRepository = true))
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithText(EnglishStrings.workspaceDetectedMark).performScrollTo().assertIsDisplayed()
        val aliasFields = onAllNodesWithText(EnglishStrings.workspaceAliasLabel).fetchSemanticsNodes().size
        onNodeWithText(EnglishStrings.declareWorkspace).performScrollTo()
        onAllNodes(isToggleable())[1].performClick()

        waitUntil { state.workspaceDeclared }
        waitUntil { onAllNodesWithText(EnglishStrings.workspaceAliasLabel).fetchSemanticsNodes().size == aliasFields + 1 }
    }

    @Test
    fun `shared variables that can't be edited are named`() = runComposeUiTest {
        val state = state(setup(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", env = SharedVariablesDeclaration(problems = listOf("env must be an object")))))
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithTag("shared-variables-unrepresentable").performScrollTo().assertIsDisplayed()
        onNodeWithText(EnglishStrings.sharedVariablesUnrepresentable("env must be an object")).assertIsDisplayed()
        onNodeWithTag("add-shared-variable").assertDoesNotExist()
    }

    @Test
    fun `deleting asks first and can be cancelled`() = runComposeUiTest {
        val setup = setup(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees"))
        val state = state(setup)
        var deleted = 0
        setContent { MaterialTheme { MultirepoSettingsView(state, onClose = {}, onDeleted = { deleted++ }, pickFolder = { _, _ -> null }) } }

        state.requestDelete()
        onNodeWithText(EnglishStrings.deleteMultirepoMessage).assertIsDisplayed()
        onNodeWithText(EnglishStrings.cancel).performClick()
        waitUntil { !state.isConfirmingDelete }
        state.requestDelete()
        onNodeWithText(EnglishStrings.delete).performClick()

        waitUntil { deleted == 1 }
        assertNull(setup.declarations[product])
        assertFalse(state.isConfirmingDelete)
    }
}
