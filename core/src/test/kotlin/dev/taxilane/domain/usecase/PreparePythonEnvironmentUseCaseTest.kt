package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.ProviderToolId
import dev.taxilane.domain.model.PythonEnvironment
import dev.taxilane.domain.model.PythonEnvironmentFailure
import dev.taxilane.domain.model.PythonProject
import dev.taxilane.domain.model.PythonProvider
import dev.taxilane.domain.model.PythonTool
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreparePythonEnvironmentUseCaseTest {

    private val repository = "/home/dev/projects/main-repo"
    private val worktree = "/home/dev/projects/TASK-123"
    private val venv = "$worktree/.venv"
    private val uvSync = listOf("uv", "sync", "--locked")

    private val pythonRepository = FakeRepositoryProvisioningSource(
        byRepository = mapOf(repository to RepositoryProvisioning(providers = RepositoryProviders(python = PythonProvider))),
    )

    private fun worktreeWith(vararg files: String) = FakeFileManager(existing = files.map { "$worktree/$it" })

    private fun creatingEnvironment(fileManager: FakeFileManager, writesGitignore: Boolean = false): (List<String>) -> CommandResult = { command ->
        fileManager.writeText(venv, "")
        if (writesGitignore) fileManager.writeText("$venv/.gitignore", "# created by uv\n*\n")
        success(command)
    }

    private suspend fun prepare(
        executor: FakeShellCommandExecutor,
        fileManager: FakeFileManager,
        approved: Boolean = true,
        windows: Boolean = false,
        source: RepositoryProvisioningSource = pythonRepository,
    ): PythonEnvironment? = PreparePythonEnvironmentUseCase(executor, fileManager, source, windows).prepare(repository, worktree, approved)

    @Test
    fun `does nothing when the repository doesn't declare the provider`() = runTest {
        val executor = FakeShellCommandExecutor()

        assertNull(prepare(executor, worktreeWith("uv.lock"), source = FakeRepositoryProvisioningSource()))
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `leaves a worktree that already has an environment as it is`() = runTest {
        val executor = FakeShellCommandExecutor()

        assertEquals(PythonEnvironment.Present, prepare(executor, worktreeWith("uv.lock", ".venv")))
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `reports a repository with nothing to install from without running anything`() = runTest {
        val executor = FakeShellCommandExecutor()

        val result = prepare(executor, worktreeWith("pyproject.toml"))

        assertEquals(PythonEnvironment.Needed(null, PythonEnvironmentFailure.NothingToInstall), result)
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `an unapproved repository runs nothing and is told the commands`() = runTest {
        val executor = FakeShellCommandExecutor()

        val result = prepare(executor, worktreeWith("poetry.lock"), approved = false)

        assertEquals(PythonEnvironment.Needed(PythonProject(PythonTool.POETRY), PythonEnvironmentFailure.NotApproved), result)
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `syncs a uv repository in the worktree and ignores the environment`() = runTest {
        val fileManager = worktreeWith("pyproject.toml", "uv.lock")
        val executor = FakeShellCommandExecutor(creatingEnvironment(fileManager))

        val result = prepare(executor, fileManager)

        assertEquals(PythonEnvironment.Created(PythonTool.UV), result)
        assertEquals(listOf(uvSync), executor.executedCommands)
        assertEquals(listOf<String?>(worktree), executor.workingDirectories)
        assertEquals(CommandTimeouts.INSTALL, executor.timeouts[uvSync])
        assertEquals("*\n", fileManager.writtenTexts["$venv/.gitignore"])
    }

    @Test
    fun `keeps the gitignore the tool wrote`() = runTest {
        val fileManager = worktreeWith("uv.lock")
        val executor = FakeShellCommandExecutor(creatingEnvironment(fileManager, writesGitignore = true))

        assertEquals(PythonEnvironment.Created(PythonTool.UV), prepare(executor, fileManager))
        assertEquals("# created by uv\n*\n", fileManager.writtenTexts["$venv/.gitignore"])
    }

    @Test
    fun `installs a poetry repository with its environment in the project`() = runTest {
        val fileManager = worktreeWith("poetry.lock", "requirements.txt")
        val executor = FakeShellCommandExecutor(creatingEnvironment(fileManager))

        assertEquals(PythonEnvironment.Created(PythonTool.POETRY), prepare(executor, fileManager))
        val install = listOf("poetry", "install", "--no-interaction")
        assertEquals(listOf(install), executor.executedCommands)
        assertEquals(mapOf("POETRY_VIRTUALENVS_IN_PROJECT" to "true"), executor.environments[install])
    }

    @Test
    fun `creates a pip environment and installs the requirements into it`() = runTest {
        val fileManager = worktreeWith("requirements.txt")
        val executor = FakeShellCommandExecutor(creatingEnvironment(fileManager))

        assertEquals(PythonEnvironment.Created(PythonTool.PIP), prepare(executor, fileManager))
        assertEquals(
            listOf(listOf("python3", "-m", "venv", ".venv"), listOf(".venv/bin/python", "-m", "pip", "install", "-r", "requirements.txt")),
            executor.executedCommands,
        )
        assertEquals(listOf<String?>(worktree, worktree), executor.workingDirectories)
    }

    @Test
    fun `uses Windows' interpreter and environment layout`() = runTest {
        val fileManager = worktreeWith("requirements.txt")
        val executor = FakeShellCommandExecutor(creatingEnvironment(fileManager))

        prepare(executor, fileManager, windows = true)

        assertEquals(listOf("python", ".venv\\Scripts\\python.exe"), executor.executedCommands.map { it.first() })
    }

    @Test
    fun `a failed pip install removes the environment it created`() = runTest {
        val fileManager = worktreeWith("requirements.txt")
        val executor = FakeShellCommandExecutor { command ->
            if (command.first() == "python3") creatingEnvironment(fileManager)(command) else failure(command, exitCode = 1, stderr = "No matching distribution")
        }

        val result = prepare(executor, fileManager)

        assertEquals(
            PythonEnvironment.Needed(PythonProject(PythonTool.PIP), PythonEnvironmentFailure.Exited(1, listOf("No matching distribution"))),
            result,
        )
        assertEquals(listOf(venv), fileManager.deletedRecursively)
        assertFalse(fileManager.exists(venv))
    }

    @Test
    fun `a failure before any environment exists deletes nothing`() = runTest {
        val executor = FakeShellCommandExecutor { failure(it, exitCode = 2, stderr = "") }
        val fileManager = worktreeWith("uv.lock")

        assertEquals(
            PythonEnvironment.Needed(PythonProject(PythonTool.UV), PythonEnvironmentFailure.Exited(2, emptyList())),
            prepare(executor, fileManager),
        )
        assertTrue(fileManager.deletedRecursively.isEmpty())
    }

    @Test
    fun `an environment that can't be removed is still reported as needed`() = runTest {
        val fileManager = worktreeWith("uv.lock").apply { lockedFolders = setOf(venv) }
        val executor = FakeShellCommandExecutor { command -> fileManager.writeText(venv, ""); failure(command) }

        assertIs<PythonEnvironmentFailure.Exited>(assertIs<PythonEnvironment.Needed>(prepare(executor, fileManager)).reason)
    }

    @Test
    fun `reports the exit code and the last error lines`() = runTest {
        val stderr = (1..7).joinToString("\n") { "line $it" } + "\n\n"
        val executor = FakeShellCommandExecutor { failure(it, exitCode = 1, stderr = stderr) }

        val result = assertIs<PythonEnvironment.Needed>(prepare(executor, worktreeWith("uv.lock")))

        assertEquals(PythonEnvironmentFailure.Exited(1, listOf("line 3", "line 4", "line 5", "line 6", "line 7")), result.reason)
    }

    @Test
    fun `reports the tool that wasn't found`() = runTest {
        val executor = FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("No such file or directory")) }

        val result = assertIs<PythonEnvironment.Needed>(prepare(executor, worktreeWith("uv.lock")))

        assertEquals(PythonEnvironmentFailure.NotFound("uv"), result.reason)
    }

    @Test
    fun `an install that times out is reported with the timeout`() = runTest {
        val executor = FakeShellCommandExecutor { throw CommandExecutionException.TimedOut(it, CommandTimeouts.INSTALL) }

        val result = assertIs<PythonEnvironment.Needed>(prepare(executor, worktreeWith("uv.lock")))

        assertEquals(PythonEnvironmentFailure.Unexpected("The command did not finish within 30m: uv sync --locked"), result.reason)
    }

    @Test
    fun `cancelling stops the install`() = runTest {
        val executor = FakeShellCommandExecutor { throw CancellationException("cancelled") }

        assertFailsWith<CancellationException> { prepare(executor, worktreeWith("uv.lock")) }
    }

    @Test
    fun `an unreadable repository configuration is reported as needed`() = runTest {
        val executor = FakeShellCommandExecutor()

        val result = prepare(executor, worktreeWith("uv.lock"), source = FakeRepositoryProvisioningSource(unreadable = setOf(repository)))

        assertIs<PythonEnvironmentFailure.Unexpected>(assertIs<PythonEnvironment.Needed>(result).reason)
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `a failure without a message is reported by its type`() = runTest {
        val executor = FakeShellCommandExecutor { throw IllegalStateException() }

        val result = assertIs<PythonEnvironment.Needed>(prepare(executor, worktreeWith("uv.lock")))

        assertEquals(PythonEnvironmentFailure.Unexpected("IllegalStateException"), result.reason)
    }

    @Test
    fun `the doctor checks the tools each repository needs`() {
        fun tools(vararg files: String) = pythonTools(FakeFileManager(existing = files.map { "$repository/$it" }), repository)

        assertEquals(listOf(ProviderToolId.PYTHON), tools())
        assertEquals(listOf(ProviderToolId.PYTHON), tools("requirements.txt"))
        assertEquals(listOf(ProviderToolId.UV), tools("uv.lock"))
        assertEquals(listOf(ProviderToolId.PYTHON, ProviderToolId.POETRY), tools("poetry.lock"))
    }

    @Test
    fun `the interpreter's command depends on the system`() {
        assertEquals("python3", pythonToolCommand(ProviderToolId.PYTHON, HostOs.MACOS))
        assertEquals("python", pythonToolCommand(ProviderToolId.PYTHON, HostOs.WINDOWS))
        assertEquals("uv", pythonToolCommand(ProviderToolId.UV, HostOs.WINDOWS))
    }
}
