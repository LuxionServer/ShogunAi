package app.luxion.shogunai.ui.multirepo

import app.luxion.shogunai.domain.model.AgentLaunchConfig
import app.luxion.shogunai.domain.model.DEFAULT_WORKSPACE_ALIAS
import app.luxion.shogunai.domain.model.Multirepo
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.SharedVariablesDeclaration
import app.luxion.shogunai.domain.model.WorkspaceSetting
import app.luxion.shogunai.domain.usecase.AddedRepository
import app.luxion.shogunai.ui.projectconfig.AgentDraft
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FailingMultirepoSetup(private val base: FakeMultirepoSetup, private val failure: Exception = IllegalStateException("broken")) : MultirepoSetup by base {
    override suspend fun addRepository(multirepo: Multirepo, alias: String, path: String, useProposedFolder: Boolean): Result<AddedRepository> =
        Result.failure(failure)

    override fun removeRepository(multirepo: Multirepo, alias: String): Result<Multirepo> = Result.failure(failure)

    override fun delete(multirepo: Multirepo): Result<Unit> = Result.failure(failure)
}

class MultirepoSettingsStateTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"
    private val api = "$product/product-api"
    private val docs = "$product/product-docs"

    private fun declared(
        declaration: MultirepoDeclaration = MultirepoDeclaration(mapOf("app" to app, "api" to api), "../product-worktrees", listOf("app")),
        folderIsRepository: Boolean = false,
    ) = FakeMultirepoSetup(repositories = setOfNotNull(app, api, docs, product.takeIf { folderIsRepository })).apply {
        declarations[product] = declaration
        approved += product
    }

    private fun TestScope.settings(setup: MultirepoSetup, changes: MutableList<Unit> = mutableListOf()) =
        MultirepoSettingsState(product, setup, this, onChanged = { changes += Unit })

    @Test
    fun `a folder without a declaration shows empty settings and changes nothing`() = runTest {
        val setup = FakeMultirepoSetup()
        val changes = mutableListOf<Unit>()
        val state = settings(setup, changes)

        assertNull(state.multirepo)
        assertEquals(emptyList(), state.aliases)
        assertEquals(emptySet(), state.defaults)
        assertFalse(state.workspaceDeclared)
        assertEquals(DEFAULT_WORKSPACE_ALIAS, state.workspaceAlias)
        assertFalse(state.workspaceOff)
        assertEquals("", state.name)
        assertEquals("", state.worktreesRoot)
        assertEquals(AgentDraft(), state.agent)
        assertEquals(emptyList(), state.sharedVariables)
        assertFalse(state.hasWorkspaceSection)
        assertFalse(state.workspaceDetected)
        assertFalse(state.needsReview)
        assertFalse(state.canReturnWorkspaceToDetection)
        assertNull(state.sharedVariablesProblem)
        assertFalse(state.hasChanges)

        state.addSharedVariable()
        state.newAlias = "docs"
        state.chooseNewPath(docs)
        assertTrue(state.canAddRepository)
        state.addRepository()
        state.save()
        state.confirmDelete { error("nothing to delete") }
        state.turnOffWorkspace()
        state.returnWorkspaceToDetection()
        state.removeRepository("app")
        state.renameRepository("app", "web")

        assertEquals(emptyList(), state.sharedVariables)
        assertFalse(state.isBusy)
        assertTrue(setup.declarations.isEmpty())
        assertEquals(4, changes.size)
    }

    @Test
    fun `choosing a path for a folder without a declaration proposes the repository's alias`() = runTest {
        val state = settings(FakeMultirepoSetup())

        state.chooseNewPath("/home/dev/projects/product-docs")

        assertEquals("product-docs", state.newAlias)
    }

    @Test
    fun `choosing a path keeps an alias already typed`() = runTest {
        val state = settings(declared())

        state.newAlias = "manual"
        state.chooseNewPath(docs)

        assertEquals("manual", state.newAlias)
        assertEquals(docs, state.newPath)
    }

    @Test
    fun `the folder's own declared repository is not offered as a workspace`() = runTest {
        val state = settings(declared(MultirepoDeclaration(mapOf("root" to product, "app" to app), "../product-worktrees"), folderIsRepository = true))

        assertFalse(state.hasWorkspaceSection)
        assertFalse(state.canReturnWorkspaceToDetection)
    }

    @Test
    fun `a declared workspace alias is read even while the workspace is off`() = runTest {
        val setup = declared(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", workspace = WorkspaceSetting(enabled = false, alias = "root")), folderIsRepository = true)
        val state = settings(setup)

        assertEquals("root", state.workspaceAlias)
        assertTrue(state.workspaceOff)
        assertFalse(state.workspaceDeclared)
        assertTrue(state.canReturnWorkspaceToDetection)
    }

    @Test
    fun `a declared workspace keeps its alias and is saved only when it changes`() = runTest {
        val setup = declared(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", listOf("app"), workspace = WorkspaceSetting(alias = "root", default = true)), folderIsRepository = true)
        val state = settings(setup)

        assertTrue(state.workspaceDeclared)
        assertEquals("root", state.workspaceAlias)
        assertEquals(setOf("app", "root"), state.defaults)
        assertFalse(state.hasChanges)

        state.workspaceAlias = "base"
        assertTrue(state.hasChanges)
        state.save()

        assertEquals(WorkspaceSetting(alias = "base", default = true), setup.declarations.getValue(product).workspace)
        assertEquals(setOf("app", "base"), state.defaults)
    }

    @Test
    fun `undeclaring a detected-looking workspace is a change that saves nothing about it`() = runTest {
        val setup = declared(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", workspace = WorkspaceSetting(alias = "root")), folderIsRepository = true)
        val state = settings(setup)

        state.workspaceDeclared = false

        assertTrue(state.hasChanges)
        assertTrue(state.canSave)
        state.save()
        assertEquals(WorkspaceSetting(alias = "root"), setup.declarations.getValue(product).workspace)
    }

    @Test
    fun `an invalid workspace alias keeps the settings from saving`() = runTest {
        val state = settings(declared(folderIsRepository = true))

        state.workspaceDeclared = true
        state.workspaceAlias = "Not Valid"

        assertTrue(state.hasChanges)
        assertFalse(state.canSave)
    }

    @Test
    fun `the worktrees folder is saved trimmed and can't be left blank`() = runTest {
        val setup = declared()
        val state = settings(setup)

        state.worktreesRoot = "   "
        assertTrue(state.hasChanges)
        assertFalse(state.canSave)

        state.worktreesRoot = " /home/dev/projects/elsewhere "
        state.save()

        assertEquals("/home/dev/projects/elsewhere", setup.declarations.getValue(product).worktreesRoot)
        assertFalse(state.hasChanges)
    }

    @Test
    fun `an agent without a command keeps the settings from saving`() = runTest {
        val setup = declared().apply { agents[product] = AgentLaunchConfig("Codex", "codex", true) }
        val state = settings(setup)

        assertEquals(AgentDraft("Codex", "codex", true), state.agent)
        state.agent = state.agent.copy(command = "")

        assertTrue(state.hasChanges)
        assertFalse(state.canSave)
    }

    @Test
    fun `nothing is saved or added while a repository is being added`() = runTest {
        val setup = declared()
        val state = settings(setup)

        state.toggleDefault("api")
        state.chooseNewPath(docs)
        state.addRepository()

        assertTrue(state.isBusy)
        assertFalse(state.canSave)
        assertFalse(state.canAddRepository)
        advanceUntilIdle()
        assertFalse(state.isBusy)
        assertEquals("", state.newAlias)
        assertEquals("", state.newPath)
    }

    @Test
    fun `a repository can't be added with a taken alias or without a path`() = runTest {
        val state = settings(declared())

        state.newAlias = "app"
        state.newPath = docs
        assertFalse(state.canAddRepository)
        state.addRepository()
        assertFalse(state.isBusy)

        state.newAlias = "docs"
        state.newPath = " "
        assertFalse(state.canAddRepository)
    }

    @Test
    fun `a failed addition is shown and can be dismissed`() = runTest {
        val failure = IllegalStateException("not a repository")
        val state = settings(FailingMultirepoSetup(declared(), failure))

        state.chooseNewPath(docs)
        state.addRepository()
        advanceUntilIdle()

        assertSame(failure, state.error)
        assertEquals("docs", state.newAlias)
        state.dismissError()
        assertNull(state.error)
    }

    @Test
    fun `a failed removal is shown and the settings are read again`() = runTest {
        val failure = IllegalStateException("referenced")
        val changes = mutableListOf<Unit>()
        val state = settings(FailingMultirepoSetup(declared(), failure), changes)

        state.removeRepository("api")

        assertSame(failure, state.error)
        assertEquals(listOf("app", "api"), state.aliases)
        assertEquals(1, changes.size)
    }

    @Test
    fun `a cancelled deletion deletes nothing and a failed one is shown`() = runTest {
        val failure = IllegalStateException("locked")
        val base = declared()
        val state = settings(FailingMultirepoSetup(base, failure))

        state.requestDelete()
        assertTrue(state.isConfirmingDelete)
        state.cancelDelete()
        assertFalse(state.isConfirmingDelete)

        state.requestDelete()
        state.confirmDelete { error("not deleted") }

        assertFalse(state.isConfirmingDelete)
        assertSame(failure, state.error)
        assertTrue(base.declarations.containsKey(product))
    }

    @Test
    fun `removing one shared variable keeps the others`() = runTest {
        val setup = declared(
            MultirepoDeclaration(
                mapOf("app" to app, "api" to api),
                "../product-worktrees",
                env = SharedVariablesDeclaration(mapOf("app" to mapOf("A" to "1", "B" to "2"))),
            ),
        )
        val state = settings(setup)

        state.removeSharedVariable(state.sharedVariables.first().id)
        state.save()

        assertEquals(mapOf("app" to mapOf("B" to "2")), setup.declarations.getValue(product).env?.byAlias)
    }

    @Test
    fun `a shared variable named like another repository's is not a duplicate`() = runTest {
        val state = settings(declared())

        state.addSharedVariable()
        state.updateSharedVariable(state.sharedVariables.single().copy(name = "PORT_URL", template = "a"))
        state.addSharedVariable()
        state.updateSharedVariable(state.sharedVariables.last().copy(alias = "api", name = "PORT_URL", template = "b"))
        state.addSharedVariable()
        state.updateSharedVariable(state.sharedVariables.last().copy(name = "OTHER", template = "c"))

        assertTrue(state.sharedVariables.all { state.sharedVariableIssue(it) == null })
        assertTrue(state.canSave)
    }

    @Test
    fun `shared variables without problems name none`() = runTest {
        val state = settings(declared(MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", env = SharedVariablesDeclaration(mapOf("app" to mapOf("A" to "1"))))))

        assertNull(state.sharedVariablesProblem)
    }
}
