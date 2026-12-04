package app.luxion.shogunai.ui.multirepo

import app.luxion.shogunai.domain.model.BranchType
import app.luxion.shogunai.domain.model.KnownMultirepos
import app.luxion.shogunai.domain.model.Multirepo
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.MultirepoUnavailability
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.RunnerId
import app.luxion.shogunai.domain.model.RunnerOutcome
import app.luxion.shogunai.domain.model.UnavailableMultirepo
import app.luxion.shogunai.domain.model.WorktreeGroup
import app.luxion.shogunai.domain.usecase.GroupRepositoryResult
import app.luxion.shogunai.ui.i18n.EnglishStrings
import kotlinx.coroutines.test.runTest
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MultirepoModelsTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"
    private val api = "$product/product-api"
    private val appProject = Project("app-id", "product-app", ProjectConfig(app, "/w/app", emptyList()))
    private val apiProject = Project("api-id", "product-api", ProjectConfig(api, "/w/api", emptyList()))
    private val otherProject = Project("other-id", "other", ProjectConfig("/home/dev/projects/other", "/w/other", emptyList()))

    private fun multirepo(folder: String = product, approved: Boolean = true, defaults: List<String> = emptyList()) =
        Multirepo(folder, MultirepoDeclaration(mapOf("app" to app, "api" to api), "../product-worktrees", defaults), approved = approved)

    @Test
    fun `the catalog sorts what it reads and keeps the lists when nothing changed`() {
        val beta = multirepo("/home/dev/projects/beta")
        val alpha = multirepo("/home/dev/projects/Alpha")
        val gone = UnavailableMultirepo("/home/dev/projects/gone", MultirepoUnavailability.FolderUnreachable)
        var known = KnownMultirepos(listOf(beta, alpha), listOf(gone))
        val catalog = MultirepoCatalog { known }

        catalog.refresh()
        val read = catalog.multirepos
        val unreachable = catalog.unavailable
        known = KnownMultirepos(listOf(alpha, beta), listOf(gone))
        catalog.refresh()

        assertEquals(listOf(alpha, beta), catalog.multirepos)
        assertSame(read, catalog.multirepos)
        assertSame(unreachable, catalog.unavailable)
        assertSame(beta, catalog.find(beta.folder))
        assertNull(catalog.find(gone.folder))
        assertSame(gone, catalog.findUnavailable(gone.folder))
        assertNull(catalog.findUnavailable(beta.folder))
    }

    @Test
    fun `a catalog that can't be read is empty`() {
        val catalog = MultirepoCatalog { error("unreadable") }

        catalog.refresh()

        assertEquals(emptyList(), catalog.multirepos)
        assertEquals(emptyList(), catalog.unavailable)
    }

    @Test
    fun `a membership maps the multirepo's projects to their aliases`() {
        val membership = multirepoMemberships(listOf(multirepo()), listOf(appProject, apiProject, otherProject)).single()

        assertEquals(product, membership.folder)
        assertEquals("product", membership.name)
        assertEquals(mapOf("app-id" to "app", "api-id" to "api"), membership.aliases)
        assertEquals("app", membership.aliasOf("app-id"))
        assertNull(membership.aliasOf("other-id"))
        assertEquals("api-id", membership.projectIdOf("api"))
        assertNull(membership.projectIdOf("docs"))
    }

    @Test
    fun `a multirepo not reviewed yet has no members`() {
        val membership = multirepoMemberships(listOf(multirepo(approved = false)), listOf(appProject)).single()

        assertEquals(emptyMap(), membership.aliases)
    }

    @Test
    fun `the actions without multirepo support fail`() = runTest {
        val actions = MultirepoActions.NONE
        val group = WorktreeGroup("feature/TASK-1", emptyList())

        assertTrue(actions.createGroup(emptyList(), "TASK-1", BranchType.FEATURE, false) {}.isFailure)
        assertTrue(actions.openAgent(RunnerId.HERDR, multirepo()).isFailure)
        assertTrue(actions.trust(multirepo()).isFailure)
        assertTrue(actions.openGroup(RunnerId.ORCA, group).isFailure)
        assertFalse(actions.orcaInstalled)
        assertTrue(MultirepoActions(actions.createGroup, installedRunners = setOf(RunnerId.ORCA)).orcaInstalled)
    }

    @Test
    fun `notices carry what they report`() {
        val failure = IllegalStateException("broken")

        assertEquals("app", MultirepoNotice.AddedToGroup("app", "TASK-1").alias)
        assertEquals(listOf("app"), MultirepoNotice.ChangeCreated("TASK-1", listOf("app")).aliases)
        assertEquals(RunnerId.HERDR, MultirepoNotice.AgentOpened(RunnerId.HERDR, RunnerOutcome.OPENED).runner)
        assertEquals("TASK-1", MultirepoNotice.GroupOpenedInOrca("TASK-1", emptyList()).title)
        assertSame(failure, MultirepoNotice.Failed(failure).error)
    }

    @Test
    fun `a branch's type and task are read from its prefix`() {
        assertEquals(BranchType.FEATURE to "TASK-1", branchTypeOf("feature/TASK-1"))
        assertEquals(BranchType.FIX to "TASK-2", branchTypeOf("fix/TASK-2"))
        assertNull(branchTypeOf("main"))
        assertNull(branchTypeOf("feature/"))
        assertNull(branchTypeOf("feature/a/b"))
    }

    @Test
    fun `a new change selects the defaults and offers the installed runners`() {
        val membership = multirepoMemberships(listOf(multirepo(defaults = listOf("api"))), listOf(appProject, apiProject)).single()
        val change = NewChange(membership, setOf(RunnerId.HERDR, RunnerId.ORCA), RunnerId.ORCA)

        assertEquals(listOf("api", "app"), change.aliases)
        assertEquals(setOf("api"), change.selected)
        assertEquals(listOf(null, RunnerId.HERDR, RunnerId.ORCA), change.runners)
        assertEquals(RunnerId.ORCA, change.runner)
    }

    @Test
    fun `a new change without runners or with one not installed picks none`() {
        val membership = multirepoMemberships(listOf(multirepo()), listOf(appProject, apiProject)).single()

        assertEquals(emptyList(), NewChange(membership).runners)
        assertNull(NewChange(membership).runner)
        assertNull(NewChange(membership, setOf(RunnerId.HERDR), RunnerId.ORCA).runner)
        assertEquals(setOf("api", "app"), NewChange(membership).selected)
    }

    @Test
    fun `a new change can be confirmed only with a valid task and a selection`() {
        val membership = multirepoMemberships(listOf(multirepo()), listOf(appProject, apiProject)).single()
        val change = NewChange(membership)

        assertFalse(change.canConfirm)
        change.updateTaskId(" TASK..1 ")
        assertFalse(change.isTaskIdValid)
        change.updateTaskId("  my task ")
        assertEquals("my-task", change.taskId)
        assertTrue(change.canConfirm)
        change.branchType = BranchType.FIX
        assertEquals("fix/my-task", change.branch)

        change.toggle("app")
        assertEquals(listOf("api"), change.orderedSelection)
        change.toggle("api")
        assertFalse(change.canConfirm)
        change.toggle("app")
        assertEquals(listOf("app"), change.orderedSelection)

        change.isCreating = true
        assertFalse(change.canConfirm)
        change.toggle("api")
        assertEquals(listOf("app"), change.orderedSelection)
        change.isCreating = false
        change.results = listOf<GroupRepositoryResult>()
        assertFalse(change.canConfirm)
        change.toggle("api")
        assertEquals(listOf("app"), change.orderedSelection)
    }

    @Test
    fun `the review marks the workspace repository`() {
        val workspace = Multirepo(product, MultirepoDeclaration(mapOf("app" to app), "../product-worktrees"), folderIsRepository = true)

        val labels = multirepoReviewLines(workspace, "workspace repository", "worktrees").map { it.label }

        assertEquals(listOf("app", "workspace (workspace repository)", "worktrees"), labels)
    }

    @Test
    fun `folders that don't exist are compared by their normalized path`() {
        assertTrue(sameFolder("/nonexistent/product/../product-app/", "/nonexistent/product-app"))
        assertFalse(sameFolder("/nonexistent/product-app", "/nonexistent/product-api"))
    }

    @Test
    fun `existing folders are compared by their real path`() {
        val folder = createTempDirectory("multirepo").toFile()
        try {
            assertTrue(sameFolder(folder.path, "${folder.path}/./"))
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun `an unavailable multirepo explains why`() {
        assertEquals(
            EnglishStrings.multirepoFolderUnreachable(product),
            EnglishStrings.unavailabilityOf(product, MultirepoUnavailability.FolderUnreachable),
        )
        assertEquals(
            EnglishStrings.multirepoDeclarationMissing(product),
            EnglishStrings.unavailabilityOf(product, MultirepoUnavailability.DeclarationMissing),
        )
        val invalid = EnglishStrings.unavailabilityOf(product, MultirepoUnavailability.InvalidDeclaration("bad json"))
        assertIs<String>(invalid)
        assertTrue("bad json" in invalid)
    }
}
