package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.BranchType
import dev.taxilane.domain.model.LocalFileOrigin
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.UnavailableReason
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.infrastructure.NioFileManager
import dev.taxilane.infrastructure.ProcessBuilderShellCommandExecutor
import dev.taxilane.infrastructure.RepositoryProvisioningFiles
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Duration

class LocalFilesPreflightRegressionTest {

    private val root: Path = Files.createTempDirectory("preflight")
    private val repository: Path = root.resolve("main-repo")
    private val worktrees: Path = root.resolve("worktrees")
    private val git = RecordingExecutor(ProcessBuilderShellCommandExecutor(path = null))

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `a pattern-matched local file that can't be copied fails before git creates the worktree`() = runTest {
        initRepository()
        repository.resolve(".taxilane.json").writeText("""{ "copy": ["*.properties"] }""")
        repository.resolve("local.properties").writeText("sdk.dir=/opt/android")
        Files.createSymbolicLink(repository.resolve("keys.properties"), root.resolve("missing/keys.properties"))
        val config = ProjectConfig(repository.toString(), worktrees.toString(), secretFiles = emptyList())

        val result = CreateWorktreeUseCase(config, git, NioFileManager(), RepositoryProvisioningFiles())("TASK-123", BranchType.FEATURE)

        val error = assertIs<WorktreeError.LocalFilesUnavailable>(result.exceptionOrNull())
        val unavailable = error.files.single()
        assertEquals("keys.properties", unavailable.path)
        assertEquals(LocalFileOrigin.REPOSITORY, unavailable.origin)
        assertEquals(UnavailableReason.BrokenLink(root.resolve("missing/keys.properties").toString()), unavailable.reason)
        assertFalse(git.commands.any { it.take(3) == listOf("git", "worktree", "add") }, "git worktree add shouldn't run")
        assertFalse(worktrees.resolve("TASK-123").exists())
        assertFalse(git("branch", "--list", "feature/TASK-123").stdout.isNotBlank())
    }

    private suspend fun initRepository() {
        Files.createDirectories(repository)
        git("init", "-q", "-b", "main")
        repository.resolve(".gitignore").writeText("*.properties\n")
        git("add", ".gitignore")
        git("-c", "user.name=Test", "-c", "user.email=test@example.invalid", "commit", "-q", "-m", "Initial commit")
    }

    private suspend fun git(vararg args: String): CommandResult {
        val result = git.executeWithin(listOf("git") + args, CommandTimeouts.LOCAL_WORK, repository.toString())
        check(result.isSuccess) { result.stderr }
        return result
    }

    private class RecordingExecutor(private val delegate: ShellCommandExecutor) : ShellCommandExecutor by delegate {
        val commands = mutableListOf<List<String>>()

        override suspend fun executeWithin(
            command: List<String>,
            timeout: Duration,
            workingDirectory: String?,
            environment: Map<String, String>,
        ): CommandResult {
            commands += command
            return delegate.executeWithin(command, timeout, workingDirectory, environment)
        }
    }
}
