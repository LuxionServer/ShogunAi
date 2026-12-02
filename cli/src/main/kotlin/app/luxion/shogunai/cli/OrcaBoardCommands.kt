package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.io.BackgroundCommandLauncher
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.usecase.OrcaSyncFailure
import app.luxion.shogunai.domain.usecase.OrcaSyncItem
import app.luxion.shogunai.domain.usecase.OrcaSyncResult
import app.luxion.shogunai.domain.usecase.OrcaWorktreeSync
import app.luxion.shogunai.domain.usecase.findWorktreeTarget
import app.luxion.shogunai.domain.usecase.orcaDetail
import app.luxion.shogunai.domain.usecase.worktreeActivity
import app.luxion.shogunai.engine.ShogunEngine
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant

data class OrcaSyncCommand(val target: String? = null, val json: Boolean = false) : CliCommand

internal fun parseOrca(rest: List<String>): OrcaSyncCommand {
    val action = rest.firstOrNull() ?: throw UsageException("'orca' needs an action: sync")
    if (action != "sync") throw UsageException("unknown action '$action' for 'orca', expected sync")
    var command = OrcaSyncCommand()
    rest.drop(1).forEach { argument ->
        command = when {
            argument == "--json" -> command.copy(json = true)
            argument.startsWith("-") -> throw UsageException("unknown option '$argument' for 'orca sync'")
            command.target != null -> throw UsageException("'orca sync' takes a single target, got '${command.target}' and '$argument'")
            else -> command.copy(target = argument)
        }
    }
    return command
}

internal class OrcaBoardCommands(
    private val engine: ShogunEngine,
    private val workingDirectory: String,
    private val out: (String) -> Unit,
    private val err: (String) -> Unit,
    private val configFor: suspend (String) -> ProjectConfig,
    private val canonical: (String) -> String,
    private val now: () -> Instant,
    private val launcher: BackgroundCommandLauncher?,
) {
    private val sync by lazy { OrcaWorktreeSync(engine.ports.orca, engine.ports.orcaWorkspaces, engine.ports.gitHub, { now().toEpochMilli() }) }

    suspend fun run(command: OrcaSyncCommand): Int {
        val config = configFor(workingDirectory)
        val worktrees = engine.project(config).listWorktrees().getOrThrow()
        val chosen = if (command.target == null) worktrees.filterNot { it.isMain || it.isPrunable } else listOf(findWorktreeTarget(command.target, worktrees, config, canonical))
        val result = syncAll(config, chosen)
        if (command.json) out(orcaSyncJson(result).compact())
        if (result == null) {
            err(ORCA_NOT_RUNNING)
            return EXIT_FAILURE
        }
        if (!command.json) result.updated.forEach { out("updated $it in Orca") }
        result.failures.forEach { err(failureLine(it.path, it.error)) }
        return if (result.failures.isEmpty()) EXIT_OK else EXIT_FAILURE
    }

    suspend fun syncAfterOpen(worktree: Worktree, config: ProjectConfig) {
        val failures = try {
            syncAll(config, listOf(worktree))?.failures.orEmpty()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            listOf(OrcaSyncFailure(worktree.path, error))
        }
        failures.forEach { err(failureLine(it.path, it.error)) }
    }

    fun startSync(worktree: Worktree) {
        if (worktree.isMain || !engine.ports.orca.isInstalled()) return
        launcher?.startInBackground(listOf("orca", "sync", worktree.path))
    }

    private suspend fun syncAll(config: ProjectConfig, worktrees: List<Worktree>): OrcaSyncResult? {
        val agents = engine.detectRunningAgents(config, worktrees).getOrNull().orEmpty()
        val rows = engine.orcaReader.lastRows() ?: return null
        val project = engine.project(config)
        val mainBranch = project.resolveMainBranch().getOrNull()
        val bases = project.resolveRecordedBases()
        val items = worktrees.map { worktree ->
            val base = worktree.branch?.let(bases::get) ?: mainBranch
            val status = engine.readWorktreeStatus(worktree, mainBranch, base).getOrNull()
            val worktreeAgents = agents[worktree.path].orEmpty()
            OrcaSyncItem(worktree, status, worktreeAgents, worktreeActivity(worktree, status, worktreeAgents, now()))
        }
        return sync.sync(items, rows)
    }

    private fun failureLine(path: String, error: Throwable): String = "shogun: couldn't update $path in Orca: ${orcaFailureReason(error)}"

    private companion object {
        const val EXIT_OK = 0
        const val EXIT_FAILURE = 1
        const val ORCA_NOT_RUNNING = "shogun: Orca isn't running, so its board wasn't updated"
    }
}

internal fun orcaSyncJson(result: OrcaSyncResult?): JsonObject = buildJsonObject {
    put("orcaRunning", result != null)
    putJsonArray("updated") { result?.updated.orEmpty().forEach { add(it) } }
    putJsonArray("failures") {
        result?.failures.orEmpty().forEach { failure ->
            addJsonObject {
                put("path", failure.path)
                put("message", orcaFailureReason(failure.error))
            }
        }
    }
}

private fun orcaFailureReason(error: Throwable): String = if (error is WorktreeError) error.orcaDetail() else failureReason(error)

internal fun failureReason(error: Throwable): String {
    val gitOutput = (error as? WorktreeError.GitCommandFailed)?.errorOutput.orEmpty()
    val line = gitOutput.ifBlank { error.message.orEmpty() }.lineSequence().firstOrNull { it.isNotBlank() }
    return if (line == null) error::class.simpleName.orEmpty() else line.trim()
}
