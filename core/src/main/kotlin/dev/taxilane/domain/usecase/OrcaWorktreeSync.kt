package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.GitHubClient
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.io.OrcaWorkspaceStore
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.OrcaBoardMemory
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.OrcaWorktreeUpdate
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.model.canonicalDirectory
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.CancellationException

const val ORCA_COMMENT_PREFIX = "Taxilane: "

private val ORCA_OWN_PREFIXES = listOf(ORCA_COMMENT_PREFIX, "${LegacyNames.PRODUCT}: ")

data class OrcaSyncItem(
    val worktree: Worktree,
    val status: WorktreeStatus?,
    val agents: List<RunningAgent>,
    val activity: Activity,
)

data class OrcaSyncFailure(val path: String, val error: Throwable)

data class OrcaSyncResult(val updated: List<String> = emptyList(), val failures: List<OrcaSyncFailure> = emptyList())

fun orcaBoardStatus(activity: Activity): String? = when (activity) {
    Activity.New -> "todo"
    Activity.WaitingForYou, Activity.AgentWorking, Activity.Unfinished -> "in-progress"
    Activity.Stopped, Activity.Inactive -> "in-review"
    Activity.Merged -> "completed"
    Activity.Missing, Activity.Idle, Activity.Unknown -> null
}

fun orcaComment(activity: Activity, status: WorktreeStatus?, agents: List<RunningAgent>): String? {
    val base = status?.baseName ?: "its base"
    val state = when (activity) {
        Activity.WaitingForYou -> "waiting for you"
        Activity.Unfinished -> "unfinished"
        Activity.AgentWorking -> "agent working"
        Activity.New -> "new, no commits yet"
        Activity.Stopped -> "pushed, waiting"
        Activity.Merged -> "merged into $base"
        Activity.Inactive -> "inactive"
        Activity.Missing, Activity.Idle, Activity.Unknown -> return null
    }
    val details = buildList {
        if (agents.any { it.waitsForUser }) add("agent waiting")
        if (status != null) {
            if (status.uncommittedChanges > 0) add(counted(status.uncommittedChanges, "uncommitted change"))
            val upstream = status.upstream
            if (upstream != null && upstream.ahead > 0) add(counted(upstream.ahead, "commit") + " not pushed")
            if (upstream == null && status.hasOwnCommits) add("branch not pushed")
            val divergence = status.base
            if (activity != Activity.Merged && divergence != null) {
                if (divergence.ahead > 0) add("${divergence.ahead} ahead of $base")
                if (divergence.behind > 0) add("${divergence.behind} behind $base")
            }
        }
    }
    return ORCA_COMMENT_PREFIX + (listOf(state) + details).joinToString(" · ")
}

fun issueNumberOf(branch: String?): Int? {
    if (branch == null) return null
    val match = ISSUE_BRANCH.matchEntire(branch.substringAfterLast('/')) ?: return null
    return match.groupValues[1].ifEmpty { match.groupValues[2] }.toIntOrNull()
}

private val ISSUE_BRANCH = Regex("""(?:(\d+)|(?:issue|gh)-(\d+))(?:[-_].*)?""", RegexOption.IGNORE_CASE)

private fun counted(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"

class OrcaWorktreeSync(
    private val orca: OrcaClient,
    private val store: OrcaWorkspaceStore,
    private val github: GitHubClient,
    private val now: () -> Long = System::currentTimeMillis,
    private val canonical: (String) -> String = ::canonicalDirectory,
) {

    suspend fun sync(items: List<OrcaSyncItem>, rows: List<OrcaWorktree>, prune: Boolean = false): OrcaSyncResult {
        val rowsByPath = rows.filter { it.folderId == null }.associateBy { canonical(it.path) }
        val memory = runSuspendCatching { store.boardMemory() }.getOrDefault(OrcaBoardMemory())
        val statuses = mutableMapOf<String, String>()
        val lookups = mutableMapOf<String, Long>()
        val updated = mutableListOf<String>()
        val failures = mutableListOf<OrcaSyncFailure>()
        items.filterNot { it.worktree.isMain }.forEach { item ->
            val key = canonical(item.worktree.path)
            val row = rowsByPath[key] ?: return@forEach
            val boardStatus = orcaBoardStatus(item.activity) ?: return@forEach
            try {
                val update = updateFor(item, row, boardStatus, memory, key, lookups)
                if (!update.isEmpty) {
                    orca.updateWorktree(row.path, update)
                    updated += item.worktree.path
                }
                if (memory.statuses[key] != boardStatus) statuses[key] = boardStatus
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failures += OrcaSyncFailure(item.worktree.path, error)
            }
        }
        val changes = OrcaBoardMemory(statuses, lookups)
        val keepOnly = rowsByPath.keys.takeIf { prune }
        if (memory.merged(changes, keepOnly) != memory) runSuspendCatching { store.rememberBoard(changes, keepOnly) }
        return OrcaSyncResult(updated, failures)
    }

    private suspend fun updateFor(
        item: OrcaSyncItem,
        row: OrcaWorktree,
        boardStatus: String,
        memory: OrcaBoardMemory,
        key: String,
        lookups: MutableMap<String, Long>,
    ): OrcaWorktreeUpdate {
        val comment = orcaComment(item.activity, item.status, item.agents)!!
            .takeIf { row.comment.isNullOrBlank() || ORCA_OWN_PREFIXES.any(row.comment::startsWith) }
            ?.takeIf { it != row.comment }
        val (pullRequest, issue) = links(item, row, memory.lookups[key]) { lookups[key] = now() }
        return OrcaWorktreeUpdate(
            comment = comment,
            workspaceStatus = boardStatus.takeIf { it != (memory.statuses[key] ?: row.workspaceStatus) },
            pullRequest = pullRequest,
            issue = issue,
        )
    }

    private suspend fun links(item: OrcaSyncItem, row: OrcaWorktree, lastLookup: Long?, recordLookup: () -> Unit): Pair<Int?, Int?> {
        val branch = item.worktree.branch ?: return null to null
        val looksForPullRequest = row.linkedPullRequest == null && item.status?.upstream != null
        val issueNumber = issueNumberOf(branch).takeIf { row.linkedIssue == null }
        if (!looksForPullRequest && issueNumber == null) return null to null
        if (lastLookup != null && now() - lastLookup < LOOKUP_INTERVAL_MILLIS) return null to null
        recordLookup()
        val pullRequest = if (looksForPullRequest) github.pullRequestFor(item.worktree.path, branch) else null
        val issue = issueNumber?.takeIf { github.issueExists(item.worktree.path, it) }
        return pullRequest to issue
    }

    private companion object {
        const val LOOKUP_INTERVAL_MILLIS = 10 * 60 * 1000L
    }
}
