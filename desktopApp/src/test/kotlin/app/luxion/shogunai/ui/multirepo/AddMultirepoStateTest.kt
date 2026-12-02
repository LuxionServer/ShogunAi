package app.luxion.shogunai.ui.multirepo

import app.luxion.shogunai.domain.model.Multirepo
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.WorktreeGroup
import app.luxion.shogunai.domain.usecase.MultirepoMember
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class BrokenInspectionSetup(base: FakeMultirepoSetup, private val failure: Exception) : MultirepoSetup by base {
    override suspend fun inspect(folder: String): FolderInspection = throw failure
    override suspend fun detectGroups(members: List<MultirepoMember>): List<WorktreeGroup> = throw failure
}

private class UnreadableSetup(private val base: FakeMultirepoSetup) : MultirepoSetup by base {
    override fun read(folder: String): Multirepo? = null
}

private class FailingInitSetup(base: FakeMultirepoSetup, private val failure: Exception) : MultirepoSetup by base {
    override suspend fun init(folder: String): Result<Multirepo> = Result.failure(failure)
}

class AddMultirepoStateTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"
    private val api = "$product/product-api"
    private val appProject = Project("app-id", "product-app", ProjectConfig(app, "/home/dev/projects/product-app-worktrees", emptyList()))

    private fun productSetup() = FakeMultirepoSetup(
        repositories = setOf(app, api),
        folders = mapOf(product to listOf(app, api)),
        worktrees = mapOf(app to listOf("feature/TASK-7"), api to listOf("feature/TASK-7")),
        projects = listOf(appProject),
    )

    private fun TestScope.chosen(setup: MultirepoSetup, folder: String = product) =
        AddMultirepoState(setup, this).also {
            it.choose(folder)
            advanceUntilIdle()
        }

    @Test
    fun `nothing is named or confirmed before a folder is chosen`() = runTest {
        val setup = productSetup()
        val state = AddMultirepoState(setup, this)

        assertEquals("", state.name)
        assertEquals("", state.worktreesRoot)
        state.confirm { error("nothing chosen") }
        advanceUntilIdle()

        assertFalse(state.isSaving)
        assertTrue(setup.declarations.isEmpty())
    }

    @Test
    fun `the worktrees of a multirepo at the root go next to it`() = runTest {
        val state = chosen(productSetup(), "/")

        assertEquals("/-worktrees", state.worktreesRoot)
    }

    @Test
    fun `nothing can be confirmed while the folder is inspected`() = runTest {
        val state = AddMultirepoState(productSetup(), this)

        state.choose(product)

        assertTrue(state.isInspecting)
        assertFalse(state.canConfirm)
        advanceUntilIdle()
        assertTrue(state.canConfirm)
    }

    @Test
    fun `a folder without repositories or declaration can't be confirmed`() = runTest {
        val setup = FakeMultirepoSetup()
        val state = chosen(setup)

        assertFalse(state.canConfirm)
        state.confirm { error("not confirmable") }
        advanceUntilIdle()
        assertTrue(setup.declarations.isEmpty())
    }

    @Test
    fun `a failed inspection is shown and detects no groups`() = runTest {
        val failure = IllegalStateException("unreadable")
        val state = chosen(BrokenInspectionSetup(productSetup(), failure))

        assertSame(failure, state.error)
        assertFalse(state.isInspecting)
        assertEquals(emptyList(), state.candidates)

        state.addFromElsewhere(app)
        state.addFromElsewhere(api)
        advanceUntilIdle()
        assertEquals(listOf("app", "api"), state.candidates.map { it.alias })
        assertEquals(emptyList(), state.groups)
    }

    @Test
    fun `a repository already listed is not added again`() = runTest {
        val state = chosen(productSetup())

        state.addFromElsewhere(app)
        advanceUntilIdle()

        assertEquals(listOf("app", "api"), state.candidates.map { it.alias })
    }

    @Test
    fun `repositories with the same name get numbered aliases`() = runTest {
        val first = "/home/dev/one/tools"
        val second = "/home/dev/two/tools"
        val third = "/home/dev/three/tools"
        val state = chosen(FakeMultirepoSetup(repositories = setOf(first, second, third)))

        state.addFromElsewhere(first)
        state.addFromElsewhere(second)
        state.addFromElsewhere(third)
        advanceUntilIdle()

        assertEquals(listOf("tools", "tools-2", "tools-3"), state.candidates.map { it.alias })
    }

    @Test
    fun `a candidate can decline the proposed worktrees folder`() = runTest {
        val setup = productSetup()
        val state = chosen(setup)

        state.setUseProposedFolder(api, false)
        state.confirm {}
        advanceUntilIdle()

        assertEquals("$api-worktrees", setup.savedProjects.single { it.config.baseRepositoryPath == api }.config.worktreesRoot)
    }

    @Test
    fun `candidates can't be changed while the multirepo is saved`() = runTest {
        val state = chosen(productSetup())

        state.confirm {}
        assertTrue(state.isSaving)
        assertFalse(state.canConfirm)
        state.setIncluded(api, false)
        state.confirm { error("saved twice") }

        assertTrue(state.candidates.all { it.included })
        advanceUntilIdle()
        assertFalse(state.isSaving)
    }

    @Test
    fun `an approved declaration in the folder is kept as it is`() = runTest {
        val setup = productSetup().apply {
            declarations[product] = MultirepoDeclaration(mapOf("app" to app), "../product-worktrees", listOf("app"))
            approved += product
        }
        val state = chosen(setup)
        var added: String? = null

        state.confirm { added = it }
        advanceUntilIdle()

        assertEquals(product, added)
        assertEquals(emptyList(), setup.registered)
        assertEquals(mapOf("app" to app, "api" to api), setup.declarations.getValue(product).repos)
    }

    @Test
    fun `the created multirepo is kept when it can't be read back`() = runTest {
        val base = productSetup()
        val state = chosen(UnreadableSetup(base))
        var added: String? = null

        state.confirm { added = it }
        advanceUntilIdle()

        assertEquals(product, added)
        assertEquals(mapOf("app" to app, "api" to api), base.declarations.getValue(product).repos)
        assertEquals(listOf("app", "api"), base.declarations.getValue(product).defaultRepos)
    }

    @Test
    fun `a failed creation is shown`() = runTest {
        val failure = IllegalStateException("read-only")
        val state = chosen(FailingInitSetup(productSetup(), failure))
        var added = false

        state.confirm { added = true }
        advanceUntilIdle()

        assertSame(failure, state.error)
        assertFalse(added)
        assertFalse(state.isSaving)
    }

    @Test
    fun `groups are detected over the candidates with and without a project`() = runTest {
        val state = chosen(productSetup())

        assertEquals(listOf(DetectedGroup("feature/TASK-7", listOf("app", "api"))), state.groups)
        state.setIncluded(api, false)
        assertEquals(emptyList(), state.groups)
    }

    @Test
    fun `aliases are proposed from the repository's name`() {
        assertEquals("app", proposedAlias("Product-App", "product"))
        assertEquals("product", proposedAlias("product-", "product"))
        assertEquals("repo", proposedAlias("---", "product"))
        assertEquals("my-tools", proposedAlias("My Tools", "product"))
    }

    @Test
    fun `no alias problem is reported for valid and unique aliases`() = runTest {
        val state = chosen(productSetup())

        assertEquals(emptyMap(), state.aliasProblems)
        assertNull(state.notRepository)
    }
}
