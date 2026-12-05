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
import dev.taxilane.domain.model.DockerComposeProvider
import dev.taxilane.domain.model.FlutterPubGet
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.NodeDependencies
import dev.taxilane.domain.model.NodePackageManager
import dev.taxilane.domain.model.NodeProvider
import dev.taxilane.domain.model.ProviderToolId
import dev.taxilane.domain.model.ProviderToolProblem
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

class NodeProviderFlowTest {

    private val repository = "/home/dev/projects/main-repo"
    private val worktree = "/home/dev/projects/worktrees/TASK-123"
    private val nodeProvisioning = RepositoryProvisioning(providers = RepositoryProviders(node = NodeProvider))

    private fun detect(vararg files: String, directories: Set<String> = emptySet()): List<DetectedStack> =
        DetectRepositoryStacksUseCase(
            FakeFileManager(existing = files.map { "$repository/$it" }, directories = directories.map { "$repository/$it" }.toSet()),
        )(repository)

    @Test
    fun `detects node from the main folder's package json with its lockfiles as evidence`() {
        assertEquals(
            listOf(DetectedStack(Stack.DOCKER_COMPOSE, listOf("compose.yaml")), DetectedStack(Stack.NODE, listOf("package.json", "pnpm-lock.yaml"))),
            detect("package.json", "pnpm-lock.yaml", "compose.yaml"),
        )
        assertEquals(listOf(DetectedStack(Stack.NODE, listOf("package.json"))), detect("package.json"))
    }

    @Test
    fun `a node project only in a subfolder or a lone lockfile isn't detected`() {
        assertTrue(detect("web/package.json", "yarn.lock", directories = setOf("web")).isEmpty())
    }

    @Test
    fun `suggests node on every system unless it is declared`() {
        val stacks = detect("package.json", "package-lock.json", "compose.yaml")

        val suggested = suggestProviders(stacks, RepositoryProviders(), isMac = false).suggestions.map { it.provider }
        val declared = suggestProviders(stacks, RepositoryProviders(node = NodeProvider, dockerCompose = DockerComposeProvider()), isMac = false)

        assertEquals(listOf(SuggestedProvider.DOCKER_COMPOSE, SuggestedProvider.NODE), suggested)
        assertTrue(declared.suggestions.isEmpty())
    }

    @Test
    fun `the environment passes the repository's approval to the node step after flutter`() = runTest {
        val source = FakeRepositoryProvisioningSource(byRepository = mapOf(repository to nodeProvisioning))
        val order = mutableListOf<String>()
        val approvals = mutableListOf<Boolean>()

        suspend fun prepare(trust: FakeRepositoryTrust) = PrepareWorktreeEnvironmentUseCase(
            ResolveWorktreeEnvironmentUseCase(FakeShellCommandExecutor(), source, FakeEnvironmentStateStore(), FakePortProbe(), trust = trust),
            WriteEnvironmentFileUseCase(FakeShellCommandExecutor(), FakeFileManager(), source),
            flutterPackages = { _, _ -> order += "flutter"; FlutterPubGet.Resolved },
            nodeDependencies = { _, _, approved -> order += "node"; approvals += approved; NodeDependencies.Installed(NodePackageManager.NPM) },
        ).prepare(repository, worktree)

        val prepared = prepare(FakeRepositoryTrust())
        prepare(FakeRepositoryTrust(mapOf(repository to nodeProvisioning.approvalSubject)))

        assertEquals(NodeDependencies.Installed(NodePackageManager.NPM), prepared.node)
        assertEquals(listOf("flutter", "node", "flutter", "node"), order)
        assertEquals(listOf(false, true), approvals)
    }

    private suspend fun doctor(files: List<String>, executables: Map<String, String>): List<InstallationCheck> =
        CheckProviderToolsUseCase(
            FakeShellCommandExecutor(),
            { executables[it] },
            FakeFileManager(existing = files.map { "$repository/$it" }),
            FakeAndroidSdk(),
            FakeAndroidCli(),
            FakeAppleSimulators(),
            { null },
            HostOs.MACOS,
            "/home/dev",
        )("main-repo", repository, RepositoryProviders(node = NodeProvider))

    @Test
    fun `the doctor checks node and the manager found from the lockfile`() = runTest {
        val checks = doctor(listOf("pnpm-lock.yaml"), mapOf("node" to "/opt/homebrew/bin/node", "pnpm" to "/opt/homebrew/bin/pnpm"))

        assertEquals(listOf(CheckState.PASSED, CheckState.PASSED), checks.map { it.state })
        assertEquals(
            listOf(ProviderToolId.NODE to "/opt/homebrew/bin/node", ProviderToolId.PNPM to "/opt/homebrew/bin/pnpm"),
            checks.map { (it.finding as InstallationFinding.ProviderTool).let { tool -> tool.tool to tool.location } },
        )
    }

    @Test
    fun `a missing manager warns with how to get it`() = runTest {
        val check = doctor(listOf("yarn.lock"), mapOf("node" to "/opt/homebrew/bin/node")).last()

        assertEquals(CheckState.WARNING, check.state)
        assertEquals(ProviderToolId.YARN, (check.finding as InstallationFinding.ProviderTool).tool)
        assertEquals("Enable it with Corepack (corepack enable) or install it, and make sure it's on your PATH", InstallationReportText.fix(check))
    }

    @Test
    fun `node tool fixes`() {
        fun fix(tool: ProviderToolId) = InstallationReportText.fix(
            InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", tool, null, ProviderToolProblem.NotFound(emptyList(), listOf(tool.id)))),
        )

        assertEquals("Install Node.js, which includes npm (https://nodejs.org), and make sure it's on your PATH", fix(ProviderToolId.NODE))
        assertEquals(fix(ProviderToolId.NODE), fix(ProviderToolId.NPM))
        assertEquals(fix(ProviderToolId.YARN), fix(ProviderToolId.PNPM))
        assertEquals("Install bun (https://bun.sh) and make sure it's on your PATH", fix(ProviderToolId.BUN))
    }
}
