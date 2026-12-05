package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAndroidCli
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.DetectedStack
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.NodeDependencies
import dev.taxilane.domain.model.ProviderToolId
import dev.taxilane.domain.model.ProviderToolProblem
import dev.taxilane.domain.model.PythonEnvironment
import dev.taxilane.domain.model.PythonProvider
import dev.taxilane.domain.model.PythonTool
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Stack
import dev.taxilane.domain.model.SuggestedProvider
import dev.taxilane.domain.model.approvalSubject
import dev.taxilane.domain.model.suggestProviders
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PythonProviderFlowTest {

    private val repository = "/home/dev/projects/main-repo"
    private val worktree = "/home/dev/projects/worktrees/TASK-123"
    private val pythonProvisioning = RepositoryProvisioning(providers = RepositoryProviders(python = PythonProvider))

    private fun detect(vararg files: String, directories: Set<String> = emptySet()): List<DetectedStack> =
        DetectRepositoryStacksUseCase(
            FakeFileManager(existing = files.map { "$repository/$it" }, directories = directories.map { "$repository/$it" }.toSet()),
        )(repository)

    @Test
    fun `detects python from the main folder with its locks as evidence`() {
        assertEquals(listOf(DetectedStack(Stack.PYTHON, listOf("pyproject.toml", "uv.lock"))), detect("pyproject.toml", "uv.lock"))
        assertEquals(listOf(DetectedStack(Stack.PYTHON, listOf("requirements.txt"))), detect("requirements.txt"))
        assertEquals(
            listOf(DetectedStack(Stack.PYTHON, listOf("pyproject.toml", "requirements.txt", "poetry.lock"))),
            detect("pyproject.toml", "requirements.txt", "poetry.lock"),
        )
    }

    @Test
    fun `a python project only in a subfolder or a lone lock isn't detected`() {
        assertTrue(detect("docs/requirements.txt", "uv.lock", directories = setOf("docs")).isEmpty())
        assertEquals(
            listOf(DetectedStack(Stack.PYTHON, listOf("pyproject.toml"))),
            detect("pyproject.toml", "api/uv.lock", directories = setOf("api")),
        )
    }

    @Test
    fun `suggests python unless it is declared`() {
        val stacks = detect("pyproject.toml", "uv.lock")

        assertEquals(listOf(SuggestedProvider.PYTHON), suggestProviders(stacks, RepositoryProviders(), isMac = false).suggestions.map { it.provider })
        assertTrue(suggestProviders(stacks, RepositoryProviders(python = PythonProvider), isMac = false).suggestions.isEmpty())
    }

    @Test
    fun `the environment passes the repository's approval to the python step after node`() = runTest {
        val source = FakeRepositoryProvisioningSource(byRepository = mapOf(repository to pythonProvisioning))
        val order = mutableListOf<String>()
        val approvals = mutableListOf<Boolean>()

        suspend fun prepare(trust: FakeRepositoryTrust) = PrepareWorktreeEnvironmentUseCase(
            ResolveWorktreeEnvironmentUseCase(FakeShellCommandExecutor(), source, FakeEnvironmentStateStore(), FakePortProbe(), trust = trust),
            WriteEnvironmentFileUseCase(FakeShellCommandExecutor(), FakeFileManager(), source),
            nodeDependencies = { _, _, _ -> order += "node"; NodeDependencies.Present },
            pythonEnvironment = { _, _, approved -> order += "python"; approvals += approved; PythonEnvironment.Created(PythonTool.UV) },
        ).prepare(repository, worktree)

        val prepared = prepare(FakeRepositoryTrust())
        prepare(FakeRepositoryTrust(mapOf(repository to pythonProvisioning.approvalSubject)))

        assertEquals(PythonEnvironment.Created(PythonTool.UV), prepared.python)
        assertEquals(listOf("node", "python", "node", "python"), order)
        assertEquals(listOf(false, true), approvals)
    }

    private suspend fun doctor(files: List<String>, executables: Map<String, String>, os: HostOs = HostOs.MACOS): List<InstallationCheck> =
        CheckProviderToolsUseCase(
            FakeShellCommandExecutor(),
            { executables[it] },
            FakeFileManager(existing = files.map { "$repository/$it" }),
            FakeAndroidSdk(),
            FakeAndroidCli(),
            FakeAppleSimulators(),
            { null },
            os,
            "/home/dev",
        )("main-repo", repository, RepositoryProviders(python = PythonProvider))

    private fun InstallationCheck.toolAndLocation() = (finding as InstallationFinding.ProviderTool).let { it.tool to it.location }

    @Test
    fun `the doctor checks only uv for a uv repository`() = runTest {
        val checks = doctor(listOf("uv.lock"), mapOf("uv" to "/home/dev/.local/bin/uv"))

        assertEquals(listOf(CheckState.PASSED), checks.map { it.state })
        assertEquals(listOf(ProviderToolId.UV to "/home/dev/.local/bin/uv"), checks.map { it.toolAndLocation() })
    }

    @Test
    fun `a missing poetry warns with how to get it`() = runTest {
        val checks = doctor(listOf("poetry.lock"), mapOf("python3" to "/opt/homebrew/bin/python3"))

        assertEquals(listOf(ProviderToolId.PYTHON to "/opt/homebrew/bin/python3", ProviderToolId.POETRY to null), checks.map { it.toolAndLocation() })
        assertEquals(CheckState.WARNING, checks.last().state)
        assertEquals("Install Poetry (https://python-poetry.org/docs/#installation) and make sure it's on your PATH", InstallationReportText.fix(checks.last()))
    }

    @Test
    fun `the interpreter is python on Windows`() = runTest {
        val checks = doctor(listOf("requirements.txt"), mapOf("python" to "C:\\Python313\\python.exe"), HostOs.WINDOWS)

        assertEquals(listOf(ProviderToolId.PYTHON to "C:\\Python313\\python.exe"), checks.map { it.toolAndLocation() })
    }

    @Test
    fun `python tool fixes`() {
        fun fix(tool: ProviderToolId) = InstallationReportText.fix(
            InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", tool, null, ProviderToolProblem.NotFound(emptyList(), listOf(tool.id)))),
        )

        assertEquals("Install Python 3 (https://www.python.org/downloads/) and make sure it's on your PATH", fix(ProviderToolId.PYTHON))
        assertEquals("Install uv (https://docs.astral.sh/uv/getting-started/installation/) and make sure it's on your PATH", fix(ProviderToolId.UV))
    }
}
