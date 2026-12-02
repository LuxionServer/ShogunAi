package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.executor.CommandTimeouts
import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.io.RepositoryProvisioningSource
import app.luxion.shogunai.domain.model.HostOs
import app.luxion.shogunai.domain.model.ProviderToolId
import app.luxion.shogunai.domain.model.PythonEnvironment
import app.luxion.shogunai.domain.model.PythonEnvironmentFailure
import app.luxion.shogunai.domain.model.PythonProject
import app.luxion.shogunai.domain.model.PythonTool
import app.luxion.shogunai.domain.model.VIRTUAL_ENVIRONMENT
import app.luxion.shogunai.domain.model.choosePythonProject
import app.luxion.shogunai.domain.model.joinPath
import app.luxion.shogunai.domain.model.pythonInterpreter
import app.luxion.shogunai.domain.model.runSuspendCatching
import kotlinx.coroutines.CancellationException

fun interface PythonEnvironmentPreparer {
    suspend fun prepare(repositoryPath: String, worktreePath: String, approved: Boolean): PythonEnvironment?

    companion object {
        val NONE = PythonEnvironmentPreparer { _, _, _ -> null }
    }
}

fun findPythonProject(fileManager: FileManager, folder: String, windows: Boolean): PythonProject? =
    choosePythonProject(PythonTool.entries.map { it.file }.filter { fileManager.exists(joinPath(folder, it)) }.toSet(), windows)

class PreparePythonEnvironmentUseCase(
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val provisioningSource: RepositoryProvisioningSource,
    private val windows: Boolean,
) : PythonEnvironmentPreparer {

    override suspend fun prepare(repositoryPath: String, worktreePath: String, approved: Boolean): PythonEnvironment? = try {
        if (provisioningSource.read(repositoryPath).providers.python == null) null else environment(worktreePath, approved)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        PythonEnvironment.Needed(null, PythonEnvironmentFailure.Unexpected(error.message ?: error::class.java.simpleName))
    }

    private suspend fun environment(worktreePath: String, approved: Boolean): PythonEnvironment {
        val virtualEnvironment = joinPath(worktreePath, VIRTUAL_ENVIRONMENT)
        if (fileManager.exists(virtualEnvironment)) return PythonEnvironment.Present
        val project = findPythonProject(fileManager, worktreePath, windows)
            ?: return PythonEnvironment.Needed(null, PythonEnvironmentFailure.NothingToInstall)
        if (!approved) return PythonEnvironment.Needed(project, PythonEnvironmentFailure.NotApproved)
        val failure = install(worktreePath, project)
        if (failure != null) {
            if (fileManager.exists(virtualEnvironment)) runSuspendCatching { fileManager.deleteRecursively(virtualEnvironment) }
            return PythonEnvironment.Needed(project, failure)
        }
        val gitignore = joinPath(virtualEnvironment, GITIGNORE)
        if (!fileManager.exists(gitignore)) fileManager.writeText(gitignore, IGNORE_EVERYTHING)
        return PythonEnvironment.Created(project.tool)
    }

    private suspend fun install(worktreePath: String, project: PythonProject): PythonEnvironmentFailure? {
        for (command in project.commands) {
            val result = try {
                executor.executeWithin(command, CommandTimeouts.INSTALL, worktreePath, project.environment)
            } catch (error: CommandExecutionException.TimedOut) {
                return PythonEnvironmentFailure.Unexpected(error.message)
            } catch (error: CommandExecutionException) {
                return PythonEnvironmentFailure.NotFound(command.first())
            }
            if (!result.isSuccess) {
                val errorLines = result.stderr.lines().map { it.trimEnd() }.filter { it.isNotBlank() }.takeLast(ERROR_LINES)
                return PythonEnvironmentFailure.Exited(result.exitCode, errorLines)
            }
        }
        return null
    }

    private companion object {
        const val ERROR_LINES = 5
        const val GITIGNORE = ".gitignore"
        const val IGNORE_EVERYTHING = "*\n"
    }
}

fun pythonTools(fileManager: FileManager, repository: String): List<ProviderToolId> {
    val project = findPythonProject(fileManager, repository, windows = false) ?: return listOf(ProviderToolId.PYTHON)
    return when (project.tool) {
        PythonTool.UV -> listOf(ProviderToolId.UV)
        PythonTool.POETRY -> listOf(ProviderToolId.PYTHON, ProviderToolId.POETRY)
        PythonTool.PIP -> listOf(ProviderToolId.PYTHON)
    }
}

fun pythonToolCommand(tool: ProviderToolId, os: HostOs): String =
    if (tool == ProviderToolId.PYTHON) pythonInterpreter(os.isWindows) else tool.id
