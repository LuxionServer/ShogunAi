package dev.taxilane.engine

import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.FakeBuildTurnStore
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeForegroundCommandRunner
import dev.taxilane.domain.FakeRepositoryApproval
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.ApprovalDecision
import dev.taxilane.domain.model.CustomPoolFailure
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.WorktreeEnvironmentCache
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TaxilaneEngineTest {

    private val repository = "/home/dev/projects/main-repo"
    private val common = "$repository/.git"
    private val task = "/home/dev/projects/worktrees/TASK-123"
    private val admin = "$common/worktrees/TASK-123"
    private val config = ProjectConfig(repository, "/home/dev/projects/worktrees", emptyList())

    private val gitExecutor = object : ScriptedShellCommandExecutor() {
        val commands = mutableListOf<List<String>>()

        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, stdoutFor(command)).also { commands += command }

        private fun stdoutFor(command: List<String>) =
            if ("--is-bare-repository" in command) "$common\nfalse\n" else "$admin\n$common\n"
    }

    private fun provisioning(providers: RepositoryProviders) = FakeRepositoryProvisioningSource(
        mapOf(repository to RepositoryProvisioning(providers = providers), task to RepositoryProvisioning(providers = providers)),
    )

    @Test
    fun `the engine tells a Mac host from the DerivedData source`() {
        assertTrue(TaxilaneEngine(fakeEnginePorts(derivedData = FakeDerivedDataSource(supported = true))).isMac)
        assertFalse(TaxilaneEngine(fakeEnginePorts(derivedData = FakeDerivedDataSource(supported = false))).isMac)
    }

    @Test
    fun `the default options pause for real and keep no environment cache`() = runTest {
        val options = EngineOptions()

        options.pauseWhileWaiting(Duration.ZERO)
        options.pauseWhileStartingApp(0)

        assertNull(options.environmentCache)
        assertTrue(Duration.between(options.clock(), Instant.now()).abs() < Duration.ofMinutes(1))
    }

    @Test
    fun `resolving an environment uses the trusted repository's providers and the given cache`() = runTest {
        val cache = WorktreeEnvironmentCache { "gitdir: $admin" }
        val engine = TaxilaneEngine(
            fakeEnginePorts(
                executor = gitExecutor,
                provisioningSource = provisioning(RepositoryProviders(gradle = GradleProvider(daemonMaxHeap = "2g"))),
                trust = FakeRepositoryTrust(approvesEverything = true),
            ),
            EngineOptions(environmentCache = cache),
        )

        engine.resolveEnvironment(repository, task, reserve = false).getOrThrow()
        engine.resolveEnvironment(repository, task, reserve = false).getOrThrow()

        assertEquals(1, gitExecutor.commands.count { it.take(2) == listOf("git", "rev-parse") })
    }

    @Test
    fun `the headless app of a worktree is looked up under its Git admin directory`() = runTest {
        val engine = TaxilaneEngine(
            fakeEnginePorts(
                executor = gitExecutor,
                provisioningSource = provisioning(RepositoryProviders(desktopApp = DesktopAppProvider(":desktopApp"))),
            ),
        )

        assertTrue(engine.readHeadlessApp(task).isSuccess)
        assertTrue(gitExecutor.commands.isNotEmpty())
    }

    @Test
    fun `the desktop turn and physical devices start empty`() = runTest {
        val engine = TaxilaneEngine(fakeEnginePorts(executor = gitExecutor))

        assertTrue(engine.readDesktopTurn().isSuccess)
        assertTrue(engine.readPhysicalDevices().isSuccess)
    }

    @Test
    fun `custom pools resolve the worktree's repository and start empty`() = runTest {
        val engine = TaxilaneEngine(fakeEnginePorts(executor = gitExecutor))

        assertIs<CustomPoolFailure>(engine.acquireCustomPool(task, "db").exceptionOrNull())
        assertFalse(gitExecutor.commands.any { it.take(2) == listOf("git", "config") })
        assertEquals(emptyList(), engine.customPoolLedger.variablesFor(task))
        assertEquals(emptyList(), engine.readCustomPools(repository).getOrThrow())
        assertEquals(emptyList(), engine.releaseCustomPool.onWorktreeRemoved(task))
    }

    @Test
    fun `a build runs in a slot of the build turn and gives it back`() = runTest {
        val runner = FakeForegroundCommandRunner(exitCode = 0)
        val slots = FakeBuildTurnStore()
        val engine = TaxilaneEngine(fakeEnginePorts(executor = gitExecutor, buildTurns = slots, foregroundCommands = runner))

        val run = engine.runInBuildTurn("/home/dev/projects/main-repo", "/home/dev/projects/main-repo", listOf("./gradlew", "test")).getOrThrow()

        assertEquals(0, run.exitCode)
        assertEquals(listOf("./gradlew", "test"), runner.runs.single().first)
        assertTrue(slots.slots.isEmpty())
        assertTrue(engine.readBuildTurn().getOrThrow().running.isEmpty())
    }

    @Test
    fun `a project's use cases check its base repository before listing`() = runTest {
        val listed = TaxilaneEngine(fakeEnginePorts(fileManager = FakeFileManager())).project(config).listWorktrees()

        assertIs<WorktreeError.BaseRepositoryNotFound>(listed.exceptionOrNull())
    }

    @Test
    fun `a project's creation asks the given approval`() = runTest {
        val approval = FakeRepositoryApproval(ApprovalDecision.SKIP)
        val project = TaxilaneEngine(fakeEnginePorts()).project(config)

        assertSame(config, project.config)
        project.create(approval)
        project.createFromBranch(approval)
        project.provision(approval)
        TaxilaneEngine(fakeEnginePorts()).createGroup(approval)
    }
}
