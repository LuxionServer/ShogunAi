package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.io.OrcaWorkspaceStore
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.OrcaBoardMemory
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.OrcaWorktreeUpdate
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OrcaWorktreeSyncTest {

    private val path = "/projects/main-repo-worktrees/TASK-1"
    private val worktree = Worktree(path, "feature/TASK-1")

    private class MemoryStore(statuses: Map<String, String> = emptyMap()) : OrcaWorkspaceStore {
        var memory = OrcaBoardMemory(statuses)
        var writes = 0
        val statuses: Map<String, String> get() = memory.statuses
        override fun workspacesRoot(): String? = null
        override fun remember(workspacesRoot: String) = Unit
        override fun boardMemory(): OrcaBoardMemory = memory
        override fun rememberBoard(changes: OrcaBoardMemory, keepOnly: Set<String>?) {
            writes++
            memory = memory.merged(changes, keepOnly)
        }
    }

    private fun status(
        uncommitted: Int = 0,
        upstream: Divergence? = Divergence(0, 0),
        base: Divergence? = Divergence(2, 0),
    ) = WorktreeStatus(uncommitted, upstream, mainBranch = base, lastCommitAt = null, base = base, baseName = "develop")

    private fun row(
        comment: String? = "",
        workspaceStatus: String? = "in-progress",
        pullRequest: Int? = null,
        issue: Int? = null,
        rowPath: String = path,
    ) = OrcaWorktree(rowPath, createdByOrca = false, comment = comment, workspaceStatus = workspaceStatus, linkedPullRequest = pullRequest, linkedIssue = issue)

    private fun item(activity: Activity, status: WorktreeStatus? = status(), agents: List<RunningAgent> = emptyList(), target: Worktree = worktree) =
        OrcaSyncItem(target, status, agents, activity)

    private fun sync(
        orca: FakeOrcaClient = FakeOrcaClient(),
        store: MemoryStore = MemoryStore(),
        github: FakeGitHubClient = FakeGitHubClient(),
        clock: () -> Long = { 0L },
    ) = OrcaWorktreeSync(orca, store, github, clock, canonical = { it })

    @Test
    fun `every state maps to its board column`() {
        assertEquals("todo", orcaBoardStatus(Activity.New))
        assertEquals("in-progress", orcaBoardStatus(Activity.AgentWorking))
        assertEquals("in-progress", orcaBoardStatus(Activity.WaitingForYou))
        assertEquals("in-progress", orcaBoardStatus(Activity.Unfinished))
        assertEquals("in-review", orcaBoardStatus(Activity.Stopped))
        assertEquals("in-review", orcaBoardStatus(Activity.Inactive))
        assertEquals("completed", orcaBoardStatus(Activity.Merged))
        assertNull(orcaBoardStatus(Activity.Missing))
        assertNull(orcaBoardStatus(Activity.Idle))
        assertNull(orcaBoardStatus(Activity.Unknown))
    }

    @Test
    fun `the comment summarises what needs attention`() {
        val comment = orcaComment(Activity.Unfinished, status(uncommitted = 3, upstream = Divergence(2, 0)), emptyList())

        assertEquals("Taxilane: unfinished · 3 uncommitted changes · 2 commits not pushed · 2 ahead of develop", comment)
    }

    @Test
    fun `the comment uses the singular and names a waiting agent and an unpushed branch`() {
        val blocked = RunningAgent("claude", AgentState.BLOCKED)
        val comment = orcaComment(Activity.WaitingForYou, status(uncommitted = 1, upstream = null, base = Divergence(1, 1)), listOf(blocked))

        assertEquals("Taxilane: waiting for you · agent waiting · 1 uncommitted change · branch not pushed · 1 ahead of develop · 1 behind develop", comment)
    }

    @Test
    fun `a merged worktree names its base and nothing else`() {
        assertEquals("Taxilane: merged into develop", orcaComment(Activity.Merged, status(base = Divergence(0, 4)), emptyList()))
    }

    @Test
    fun `the other states have their own wording`() {
        assertEquals("Taxilane: new, no commits yet", orcaComment(Activity.New, status(base = Divergence(0, 0)), emptyList()))
        assertEquals("Taxilane: pushed, waiting · 2 ahead of develop", orcaComment(Activity.Stopped, status(), emptyList()))
        assertEquals("Taxilane: inactive · 2 ahead of develop", orcaComment(Activity.Inactive, status(), emptyList()))
        assertEquals("Taxilane: agent working · 2 ahead of develop", orcaComment(Activity.AgentWorking, status(), listOf(RunningAgent("claude", AgentState.WORKING))))
        assertNull(orcaComment(Activity.Missing, null, emptyList()))
    }

    @Test
    fun `issue numbers come from the branch's last segment`() {
        assertEquals(123, issueNumberOf("feature/123-login"))
        assertEquals(123, issueNumberOf("fix/123"))
        assertEquals(123, issueNumberOf("feature/issue-123"))
        assertEquals(123, issueNumberOf("feature/GH-123_login"))
        assertNull(issueNumberOf("feature/TASK-123"))
        assertNull(issueNumberOf("feature/login-123"))
        assertNull(issueNumberOf(null))
    }

    @Test
    fun `a new worktree goes to todo with its summary`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.New, status(base = Divergence(0, 0)))), listOf(row()))

        assertEquals(listOf(path to OrcaWorktreeUpdate(comment = "Taxilane: new, no commits yet", workspaceStatus = "todo")), orca.updates)
    }

    @Test
    fun `a merged worktree goes to completed`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Merged, status(base = Divergence(0, 3)))), listOf(row(comment = "Taxilane: pushed, waiting")))

        assertEquals(OrcaWorktreeUpdate(comment = "Taxilane: merged into develop", workspaceStatus = "completed"), orca.updates.single().second)
    }

    @Test
    fun `a pushed worktree goes to in-review`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row()))

        assertEquals("in-review", orca.updates.single().second.workspaceStatus)
    }

    @Test
    fun `the main worktree, a missing folder and an unread state are left alone`() = runTest {
        val orca = FakeOrcaClient()
        val main = Worktree("/projects/main-repo", "develop", isMain = true)

        sync(orca).sync(
            listOf(item(Activity.Idle, target = main), item(Activity.Missing), item(Activity.Unknown, status = null)),
            listOf(row(rowPath = main.path), row()),
        )

        assertTrue(orca.updates.isEmpty())
    }

    @Test
    fun `a worktree Orca doesn't list is skipped`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.New)), listOf(row(rowPath = "/projects/other")))

        assertTrue(orca.updates.isEmpty())
    }

    @Test
    fun `a card moved by hand stays until the state changes`() = runTest {
        val orca = FakeOrcaClient()
        val store = MemoryStore(mapOf(path to "in-review"))
        val stopped = item(Activity.Stopped)

        sync(orca, store).sync(listOf(stopped), listOf(row(comment = orcaComment(Activity.Stopped, stopped.status, emptyList()), workspaceStatus = "todo")))
        assertTrue(orca.updates.isEmpty())

        sync(orca, store).sync(listOf(item(Activity.Merged)), listOf(row(comment = "Taxilane: pushed, waiting", workspaceStatus = "todo")))
        assertEquals("completed", orca.updates.single().second.workspaceStatus)
        assertEquals(mapOf(path to "completed"), store.statuses)
    }

    @Test
    fun `the first time, a status Orca already shows isn't rewritten but is remembered`() = runTest {
        val orca = FakeOrcaClient()
        val store = MemoryStore()

        sync(orca, store).sync(listOf(item(Activity.Stopped)), listOf(row(comment = "Taxilane: pushed, waiting · 2 ahead of develop", workspaceStatus = "in-review")))

        assertTrue(orca.updates.isEmpty())
        assertEquals(mapOf(path to "in-review"), store.statuses)
    }

    @Test
    fun `a comment ShogunAi wrote is replaced by Taxilane's`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Merged, status(base = Divergence(0, 3)))), listOf(row(comment = "ShogunAi: pushed, waiting")))

        assertEquals("Taxilane: merged into develop", orca.updates.single().second.comment)
    }

    @Test
    fun `a comment written in Orca is kept`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row(comment = "waiting for design review")))

        assertNull(orca.updates.single().second.comment)
    }

    @Test
    fun `an unchanged summary isn't sent again`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca, MemoryStore(mapOf(path to "in-review"))).sync(
            listOf(item(Activity.Stopped)),
            listOf(row(comment = "Taxilane: pushed, waiting · 2 ahead of develop", workspaceStatus = "in-review")),
        )

        assertTrue(orca.updates.isEmpty())
    }

    @Test
    fun `a pushed branch's pull request is linked`() = runTest {
        val orca = FakeOrcaClient()
        val github = FakeGitHubClient(pullRequests = mapOf("feature/TASK-1" to 42))

        sync(orca, github = github).sync(listOf(item(Activity.Stopped)), listOf(row()))

        assertEquals(42, orca.updates.single().second.pullRequest)
        assertEquals(listOf(path to "feature/TASK-1"), github.pullRequestLookups)
    }

    @Test
    fun `an existing pull request link is kept without asking GitHub`() = runTest {
        val orca = FakeOrcaClient()
        val github = FakeGitHubClient(pullRequests = mapOf("feature/TASK-1" to 42))

        sync(orca, github = github).sync(listOf(item(Activity.Stopped)), listOf(row(pullRequest = 7)))

        assertNull(orca.updates.single().second.pullRequest)
        assertTrue(github.pullRequestLookups.isEmpty())
    }

    @Test
    fun `an unpushed branch isn't looked up`() = runTest {
        val github = FakeGitHubClient(pullRequests = mapOf("feature/TASK-1" to 42))

        sync(github = github).sync(listOf(item(Activity.Unfinished, status(upstream = null))), listOf(row()))

        assertTrue(github.pullRequestLookups.isEmpty())
    }

    @Test
    fun `without GitHub the status and comment are still synced`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row()))

        val update = orca.updates.single().second
        assertNull(update.pullRequest)
        assertEquals("in-review", update.workspaceStatus)
        assertEquals("Taxilane: pushed, waiting · 2 ahead of develop", update.comment)
    }

    @Test
    fun `a branch named after an existing issue links it`() = runTest {
        val orca = FakeOrcaClient()
        val github = FakeGitHubClient(issues = setOf(123))
        val issueWorktree = Worktree(path, "feature/123-login")

        sync(orca, github = github).sync(listOf(item(Activity.Unfinished, status(upstream = null), target = issueWorktree)), listOf(row()))

        assertEquals(123, orca.updates.single().second.issue)
    }

    @Test
    fun `an issue that doesn't exist, a linked issue or a task id link nothing`() = runTest {
        val orca = FakeOrcaClient()
        val github = FakeGitHubClient(issues = setOf(7))

        sync(orca, github = github).sync(listOf(item(Activity.Unfinished, status(upstream = null), target = Worktree(path, "feature/123-login"))), listOf(row()))
        sync(orca, github = github).sync(listOf(item(Activity.Unfinished, status(upstream = null), target = Worktree(path, "feature/7-login"))), listOf(row(issue = 3)))
        sync(orca, github = github).sync(listOf(item(Activity.Unfinished, status(upstream = null), target = Worktree(path, "feature/TASK-123"))), listOf(row()))

        assertTrue(orca.updates.all { it.second.issue == null })
        assertEquals(listOf(path to 123), github.issueLookups)
    }

    @Test
    fun `GitHub is asked at most once every ten minutes per worktree`() = runTest {
        var now = 0L
        val github = FakeGitHubClient()
        val sync = sync(github = github, clock = { now })

        repeat(3) { sync.sync(listOf(item(Activity.Stopped)), listOf(row())) }
        now = 9 * 60 * 1000L
        sync.sync(listOf(item(Activity.Stopped)), listOf(row()))
        now = 10 * 60 * 1000L
        sync.sync(listOf(item(Activity.Stopped)), listOf(row()))

        assertEquals(2, github.pullRequestLookups.size)
    }

    @Test
    fun `the lookup limit holds across syncs that share the store`() = runTest {
        var now = 0L
        val github = FakeGitHubClient()
        val store = MemoryStore()

        sync(store = store, github = github, clock = { now }).sync(listOf(item(Activity.Stopped)), listOf(row()))
        now = 5 * 60 * 1000L
        sync(store = store, github = github, clock = { now }).sync(listOf(item(Activity.Stopped)), listOf(row()))

        assertEquals(1, github.pullRequestLookups.size)
        assertEquals(mapOf(path to 0L), store.memory.lookups)
    }

    @Test
    fun `the result names the worktrees whose card changed`() = runTest {
        val other = "/projects/main-repo-worktrees/TASK-2"
        val orca = FakeOrcaClient()
        val inStep = row(rowPath = other, comment = orcaComment(Activity.Stopped, status(), emptyList()), workspaceStatus = "in-review")

        val result = sync(orca).sync(
            listOf(item(Activity.New), item(Activity.Stopped, target = Worktree(other, null))),
            listOf(row(), inStep),
        )

        assertEquals(listOf(path), result.updated)
        assertTrue(result.failures.isEmpty())
    }

    @Test
    fun `a sync that changes nothing doesn't write the store`() = runTest {
        val store = MemoryStore(mapOf(path to "in-review"))
        val inStep = row(comment = orcaComment(Activity.Stopped, status(), emptyList()), workspaceStatus = "in-review", pullRequest = 7)

        sync(store = store).sync(listOf(item(Activity.Stopped, target = Worktree(path, null))), listOf(inStep))

        assertEquals(0, store.writes)
    }

    @Test
    fun `a failed update is reported and doesn't stop the others`() = runTest {
        val other = "/projects/main-repo-worktrees/TASK-2"
        val orca = FakeOrcaClient(updateFailures = mapOf(path to WorktreeError.OrcaCommandFailed(listOf("orca"), "selector_not_found")))
        val store = MemoryStore()

        val failures = sync(orca, store).sync(
            listOf(item(Activity.New), item(Activity.New, target = Worktree(other, "feature/TASK-2"))),
            listOf(row(), row(rowPath = other)),
        ).failures

        assertEquals(listOf(path), failures.map { it.path })
        assertEquals(listOf(other), orca.updates.map { it.first })
        assertEquals(mapOf(other to "todo"), store.statuses)
    }

    @Test
    fun `a full sync forgets worktrees Orca no longer lists`() = runTest {
        val store = MemoryStore(mapOf("/projects/gone" to "todo"))

        sync(store = store).sync(listOf(item(Activity.Stopped)), listOf(row()), prune = true)

        assertEquals(mapOf(path to "in-review"), store.statuses)
    }

    @Test
    fun `a single-worktree sync keeps the others remembered`() = runTest {
        val store = MemoryStore(mapOf("/projects/elsewhere" to "todo"))

        sync(store = store).sync(listOf(item(Activity.Stopped)), listOf(row()))

        assertEquals(mapOf("/projects/elsewhere" to "todo", path to "in-review"), store.statuses)
    }
    @Test
    fun `every activity has its comment or none`() {
        val comments = Activity.entries.associateWith { orcaComment(it, null, emptyList()) }

        assertEquals("Taxilane: agent working", comments[Activity.AgentWorking])
        assertEquals("Taxilane: new, no commits yet", comments[Activity.New])
        assertEquals("Taxilane: pushed, waiting", comments[Activity.Stopped])
        assertEquals("Taxilane: merged into its base", comments[Activity.Merged])
        assertEquals("Taxilane: inactive", comments[Activity.Inactive])
        assertNull(comments[Activity.Missing])
        assertNull(comments[Activity.Idle])
        assertNull(comments[Activity.Unknown])
    }

    @Test
    fun `a merged worktree or one without commits or a base adds no divergence`() {
        assertEquals("Taxilane: merged into develop", orcaComment(Activity.Merged, status(upstream = null, base = Divergence(0, 0)), emptyList()))
        assertEquals("Taxilane: inactive · 1 behind develop", orcaComment(Activity.Inactive, status(base = Divergence(0, 1)), emptyList()))
        assertEquals("Taxilane: inactive", orcaComment(Activity.Inactive, status(base = null), emptyList()))
    }

    @Test
    fun `issue numbers come only from a number or an issue prefix`() {
        assertEquals(42, issueNumberOf("feature/42-login"))
        assertEquals(7, issueNumberOf("fix/gh-7"))
        assertNull(issueNumberOf("feature/login"))
        assertNull(issueNumberOf("feature/99999999999"))
        assertNull(issueNumberOf(null))
    }

    @Test
    fun `folder rows, unreadable statuses and worktrees without a branch are handled`() = runTest {
        val orca = FakeOrcaClient()
        val store = object : OrcaWorkspaceStore by MemoryStore() {
            override fun boardMemory(): OrcaBoardMemory = throw IllegalStateException("unreadable")
        }
        val detached = Worktree("/projects/main-repo-worktrees/detached", null)

        val failures = OrcaWorktreeSync(orca, store, FakeGitHubClient(), { 0L }, canonical = { it }).sync(
            listOf(item(Activity.Stopped, status = null), item(Activity.Stopped, target = detached)),
            listOf(row(), row(rowPath = detached.path), row(rowPath = "/folder").copy(folderId = "f1")),
        ).failures

        assertTrue(failures.isEmpty())
        assertEquals(listOf(path, detached.path), orca.updates.map { it.first })
    }

    @Test
    fun `a comment written by someone else is kept`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row(comment = "reviewing tomorrow", workspaceStatus = "in-review")))
        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row(comment = null, workspaceStatus = "in-review")))

        assertEquals(listOf<String?>("Taxilane: pushed, waiting · 2 ahead of develop"), orca.updates.map { it.second.comment })
    }

    @Test
    fun `a comment already up to date isn't written again`() = runTest {
        val orca = FakeOrcaClient()

        sync(orca).sync(listOf(item(Activity.Stopped)), listOf(row(comment = "Taxilane: pushed, waiting · 2 ahead of develop", workspaceStatus = "in-review")))

        assertTrue(orca.updates.isEmpty())
    }
}
