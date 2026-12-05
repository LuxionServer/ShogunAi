package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.FakeAndroidSdk
import app.luxion.shogunai.domain.FakeEnvironmentStateStore
import app.luxion.shogunai.domain.FakeFileManager
import app.luxion.shogunai.domain.FakeRepositoryProvisioningSource
import app.luxion.shogunai.domain.FakeShellCommandExecutor
import app.luxion.shogunai.domain.ScriptedShellCommandExecutor
import app.luxion.shogunai.domain.cloneName
import app.luxion.shogunai.domain.io.AndroidSdk
import app.luxion.shogunai.domain.model.SdkLocation
import app.luxion.shogunai.domain.model.AvdFailure
import app.luxion.shogunai.domain.model.AvdProblem
import app.luxion.shogunai.domain.model.EmulatorProvider
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.RepositoryProviders
import app.luxion.shogunai.domain.model.RepositoryProvisioning
import app.luxion.shogunai.domain.model.Worktree
import app.luxion.shogunai.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WorktreeAvdRemovalTest {

    private val repository = "/home/dev/projects/main-repo"
    private val common = "$repository/.git"
    private val task = "/home/dev/projects/worktrees/TASK-123"
    private val other = "/home/dev/projects/worktrees/TASK-456"
    private val gone = "/home/dev/projects/worktrees/TASK-789"
    private val config = ProjectConfig(baseRepositoryPath = repository, worktreesRoot = "/home/dev/projects/worktrees", secretFiles = emptyList())
    private val taskClone = cloneName("Medium_Phone_API_35", task)
    private val otherClone = cloneName("Medium_Phone_API_35", other)

    private val git = object : ScriptedShellCommandExecutor() {
        val removals = mutableListOf<List<String>>()
        var failRemoval = false

        override suspend fun respond(command: List<String>, workingDirectory: String?) = when {
            workingDirectory == gone -> FakeShellCommandExecutor.failure(command, exitCode = 128, stderr = "fatal: not a git repository")
            command.take(3) == listOf("git", "worktree", "remove") -> {
                removals += command
                if (failRemoval) FakeShellCommandExecutor.failure(command, stderr = "fatal: something went wrong") else FakeShellCommandExecutor.success(command)
            }
            else -> FakeShellCommandExecutor.success(
                command,
                when (workingDirectory) {
                    task -> "$common/worktrees/TASK-123\n$common\n"
                    other -> "$common/worktrees/TASK-456\n$common\n"
                    else -> "$common\n$common\n"
                },
            )
        }
    }

    private val files = FakeFileManager().also {
        it.writeText("$common/worktrees/TASK-123/gitdir", "$task/.git")
        it.writeText("$common/worktrees/TASK-456/gitdir", "$other/.git")
    }

    private fun provisioning(emulator: EmulatorProvider? = EmulatorProvider()) = FakeRepositoryProvisioningSource(
        byRepository = mapOf(repository to RepositoryProvisioning(providers = RepositoryProviders(emulator = emulator))),
    )

    private val sdk = FakeAndroidSdk()
    private val store = FakeEnvironmentStateStore()

    private fun harness(source: FakeRepositoryProvisioningSource) = PoolHarness(git, source, store, sdk, files = files)

    private val pauses = mutableListOf<Long>()

    private fun removal(source: FakeRepositoryProvisioningSource = provisioning(), android: AndroidSdk = sdk): WorktreeAvdRemoval {
        val harness = harness(source)
        return WorktreeAvdRemoval(
            source,
            android,
            harness.resolve,
            StopWorktreeEmulatorUseCase(source, harness.resolve, android),
            pause = { pauses += it },
            pollIntervalMs = 1_000,
            exitTimeoutMs = 3_000,
        )
    }

    private suspend fun startEmulator(worktree: String, source: FakeRepositoryProvisioningSource = provisioning()) {
        val harness = harness(source)
        StartWorktreeEmulatorUseCase(source, harness.resolve, harness.acquire, sdk, pause = {})(config, worktree).getOrThrow()
    }

    @Test
    fun `a repository without the emulator provider has no worktree AVDs`() = runTest {
        sdk.clones[task] = mutableSetOf(taskClone)
        val avds = removal(provisioning(null))

        val pending = avds.beforeRemoving(config, task)

        assertEquals(PendingAvdDeletion(), pending)
        assertEquals(AvdDeletion(), avds.delete(config, pending))
        assertEquals(listOf(taskClone), sdk.worktreeAvds(task))
    }

    @Test
    fun `nothing is stopped before the folder is removed, and the emulator is stopped before its AVDs are deleted`() = runTest {
        startEmulator(task)
        startEmulator(other)
        val avds = removal()

        val pending = avds.beforeRemoving(config, task)

        assertEquals(PendingAvdDeletion(listOf(taskClone), "emulator-5554"), pending)
        assertTrue(sdk.stopped.isEmpty())
        assertEquals(AvdDeletion(deleted = listOf(taskClone)), avds.delete(config, pending))
        assertEquals(listOf("emulator-5554"), sdk.stopped)
        assertEquals(listOf(otherClone), sdk.worktreeAvds(other))
        assertEquals(EmulatorState.RUNNING, sdk.states["emulator-5556"])
    }

    @Test
    fun `AVDs of a worktree that never held an emulator are deleted without stopping anything`() = runTest {
        sdk.clones[task] = mutableSetOf(taskClone)
        val avds = removal()

        val pending = avds.beforeRemoving(config, task)

        assertEquals(PendingAvdDeletion(listOf(taskClone)), pending)
        assertEquals(AvdDeletion(deleted = listOf(taskClone)), avds.delete(config, pending))
        assertTrue(sdk.stopped.isEmpty())
    }

    @Test
    fun `a worktree whose environment can't be resolved has its AVDs deleted without a stop`() = runTest {
        sdk.clones[gone] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-789")

        val pending = removal().beforeRemoving(config, gone)

        assertEquals(PendingAvdDeletion(listOf("Medium_Phone_API_35__shogun_TASK-789")), pending)
    }

    @Test
    fun `by default the exit is polled with real pauses`() = runTest {
        startEmulator(task)
        var polls = 0
        val slowExit = object : AndroidSdk by sdk {
            override suspend fun deviceStates(sdk: SdkLocation, serials: Set<String>): Map<String, EmulatorState> =
                if (++polls < 3) mapOf("emulator-5554" to EmulatorState.RUNNING) else emptyMap()
        }
        val source = provisioning()
        val harness = harness(source)
        val avds = WorktreeAvdRemoval(source, slowExit, harness.resolve, StopWorktreeEmulatorUseCase(source, harness.resolve, slowExit))

        assertEquals(listOf(taskClone), avds.delete(config, PendingAvdDeletion(listOf(taskClone), "emulator-5554")).deleted)
    }

    @Test
    fun `deletion waits for the emulator to leave adb`() = runTest {
        startEmulator(task)
        var polls = 0
        val slowExit = object : AndroidSdk by sdk {
            override suspend fun deviceStates(sdk: SdkLocation, serials: Set<String>): Map<String, EmulatorState> =
                if (++polls < 4) mapOf("emulator-5554" to EmulatorState.RUNNING) else emptyMap()
        }

        val deletion = removal(android = slowExit).delete(config, PendingAvdDeletion(listOf(taskClone), "emulator-5554"))

        assertEquals(listOf(taskClone), deletion.deleted)
        assertEquals(listOf(1_000L, 1_000L), pauses)
    }

    @Test
    fun `an emulator that doesn't stop keeps the AVDs and is reported`() = runTest {
        startEmulator(task)
        val neverExits = object : AndroidSdk by sdk {
            override suspend fun stopEmulator(sdk: SdkLocation, serial: String) = Unit
        }

        val deletion = removal(android = neverExits).delete(config, PendingAvdDeletion(listOf(taskClone), "emulator-5554"))

        assertIs<WorktreeError.EmulatorDidNotExit>(deletion.failures.single())
        assertEquals(listOf(taskClone), sdk.worktreeAvds(task))

        val brokenAdb = object : AndroidSdk by sdk {
            override suspend fun stopEmulator(sdk: SdkLocation, serial: String) = throw IllegalStateException("adb is gone")
        }
        val failure = removal(android = brokenAdb).delete(config, PendingAvdDeletion(listOf(taskClone), "emulator-5554")).failures.single()
        assertEquals(AvdProblem.EmulatorNotStopped("emulator-5554", "java.lang.IllegalStateException: adb is gone"), assertIs<AvdFailure>(failure).problem)

        sdk.stopFailure = WorktreeError.EmulatorDidNotExit("emulator-5554", 5554)
        assertIs<WorktreeError.EmulatorDidNotExit>(removal().delete(config, PendingAvdDeletion(listOf(taskClone), "emulator-5554")).failures.single())
    }

    @Test
    fun `AVDs that can't be listed or deleted are reported`() = runTest {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(repository))
        val unreadableFailure = removal(unreadable).beforeRemoving(config, task).failure
        assertIs<WorktreeError>(unreadableFailure)
        assertEquals(AvdDeletion(failures = listOf(unreadableFailure)), removal().delete(config, PendingAvdDeletion(failure = unreadableFailure)))

        val listingFails = object : AndroidSdk by sdk {
            override fun worktreeAvds(worktreePath: String): List<String> = throw IllegalStateException("unreadable folder")
        }
        val failure = assertIs<AvdFailure>(removal(android = listingFails).beforeRemoving(config, task).failure)
        assertEquals(AvdProblem.ListFailed(task, "java.lang.IllegalStateException: unreadable folder"), failure.problem)

        sdk.deleteFailure = AvdFailure(AvdProblem.DeleteFailed(taskClone, "busy"))
        val deletion = removal().delete(config, PendingAvdDeletion(listOf(taskClone)))
        assertEquals(AvdDeletion(failures = listOf(sdk.deleteFailure as WorktreeError)), deletion)
    }

    @Test
    fun `cleaning up a worktree whose folder is gone deletes its AVDs`() = runTest {
        sdk.clones["/home/dev/projects/worktrees/TASK-789"] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-789")

        val report = CleanUpWorktreesUseCase(config, git, removeAvds = removal())(
            listOf(Worktree("/home/dev/projects/worktrees/TASK-789", "feature/TASK-789", isPrunable = true)),
            mainBranch = null,
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf("Medium_Phone_API_35__shogun_TASK-789"), report.deletedAvds)
        assertTrue(CleanUpWorktreesUseCase(config, git)(
            listOf(Worktree("/home/dev/projects/worktrees/TASK-789", "feature/TASK-789", isPrunable = true)),
            mainBranch = null,
            deleteBranches = false,
        ).getOrThrow().deletedAvds.isEmpty())
    }

    @Test
    fun `cleaning up a worktree deletes its AVDs and reports them`() = runTest {
        startEmulator(task)
        startEmulator(other)

        val report = CleanUpWorktreesUseCase(config, git, removeAvds = removal())(
            listOf(Worktree(task, "feature/TASK-123")),
            mainBranch = null,
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(task), report.removed)
        assertEquals(listOf(taskClone), report.deletedAvds)
        assertEquals(listOf(otherClone), sdk.worktreeAvds(other))
    }

    @Test
    fun `an AVD failure in a cleanup is reported for its worktree`() = runTest {
        startEmulator(task)
        sdk.deleteFailure = AvdFailure(AvdProblem.DeleteFailed(taskClone, "busy"))

        val report = CleanUpWorktreesUseCase(config, git, removeAvds = removal())(
            listOf(Worktree(task, "feature/TASK-123")),
            mainBranch = null,
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(task, report.avdFailures.single().path)
    }

    @Test
    fun `removing a worktree deletes its AVDs, unless its folder can't be removed`() = runTest {
        startEmulator(task)
        git.failRemoval = true

        assertTrue(RemoveWorktreeUseCase(config, git, removeAvds = removal())(task).isFailure)
        assertEquals(listOf(taskClone), sdk.worktreeAvds(task))

        git.failRemoval = false
        val removed = RemoveWorktreeUseCase(config, git, removeAvds = removal())(task).getOrThrow()

        assertEquals(listOf(taskClone), removed.avds.deleted)
        assertEquals(emptyList(), sdk.worktreeAvds(task))
    }
}
