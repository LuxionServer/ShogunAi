package dev.taxilane.ui.worktree

import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.EmulatorUseCases
import dev.taxilane.GradleUseCases
import dev.taxilane.SimulatorUseCases
import dev.taxilane.WorktreeUseCases
import dev.taxilane.XcodeUseCases
import dev.taxilane.domain.FakeClipboardWriter
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.ui.multirepo.MultirepoActions
import dev.taxilane.domain.usecase.CleanUpWorktreesUseCase
import dev.taxilane.domain.usecase.CopyWorktreeLaunchCommandUseCase
import dev.taxilane.domain.usecase.CreateWorktreeFromBranchUseCase
import dev.taxilane.domain.usecase.CreateWorktreeUseCase
import dev.taxilane.domain.usecase.DeleteBranchUseCase
import dev.taxilane.domain.usecase.DeleteOrphanedDerivedDataUseCase
import dev.taxilane.domain.usecase.DetectRunningAgentsUseCase
import dev.taxilane.domain.usecase.FetchRemoteUseCase
import dev.taxilane.domain.usecase.ListBranchesUseCase
import dev.taxilane.domain.usecase.ListDerivedDataUseCase
import dev.taxilane.domain.usecase.ListGradleDaemonsUseCase
import dev.taxilane.domain.usecase.ListWorktreesUseCase
import dev.taxilane.domain.usecase.MeasureWorktreeSizeUseCase
import dev.taxilane.domain.usecase.ReadGitMetadataFingerprintUseCase
import dev.taxilane.domain.usecase.ReadWorktreeStatusUseCase
import dev.taxilane.domain.usecase.RemoveWorktreeUseCase
import dev.taxilane.domain.usecase.RepairWorktreesUseCase
import dev.taxilane.domain.usecase.ResolveMainBranchUseCase
import dev.taxilane.domain.usecase.ResolveStartPointUseCase
import dev.taxilane.domain.usecase.StopGradleDaemonsUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal class FakeWorktreeRepository(
    val id: String = "main-repo",
    var worktrees: List<Pair<String, String>> = listOf("/home/dev/projects/TASK-123" to "feature/TASK-123"),
    var respond: (List<String>) -> CommandResult? = { null },
) {
    val base = "/home/dev/projects/$id"
    val config = ProjectConfig(baseRepositoryPath = base, worktreesRoot = "/home/dev/projects", secretFiles = emptyList())
    val project = Project(id = id, name = id, config = config)
    private val listCommand = listOf("git", "worktree", "list", "--porcelain")

    val porcelain: String
        get() = (listOf(base to "main") + worktrees).joinToString("\n\n") { (path, branch) ->
            if (branch.isEmpty()) "worktree $path\nHEAD abc\ndetached" else "worktree $path\nHEAD abc\nbranch refs/heads/$branch"
        }

    val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            respond(command)?.let { return it }
            return when {
                command == listCommand -> success(command, porcelain)
                command.getOrNull(1) == "symbolic-ref" -> success(command, "origin/main\n")
                command == listOf("git", "rev-list", "--left-right", "--count", "origin/main...HEAD") -> success(command, "2\t0\n")
                else -> success(command)
            }
        }
    }

    fun useCases(dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): WorktreeUseCases {
        val files = FakeFileManager(existing = listOf(base))
        return WorktreeUseCases(
            list = ListWorktreesUseCase(config, executor),
            create = CreateWorktreeUseCase(config, executor, files, FakeRepositoryProvisioningSource()),
            createFromBranch = CreateWorktreeFromBranchUseCase(config, executor, files, FakeRepositoryProvisioningSource()),
            listBranches = ListBranchesUseCase(config, executor),
            fetchRemote = FetchRemoteUseCase(config, executor),
            resolveStartPoint = { ref -> ResolveStartPointUseCase(executor)(base, ref) },
            remove = RemoveWorktreeUseCase(config, executor),
            deleteBranch = DeleteBranchUseCase(config, executor),
            copyLaunchCommand = CopyWorktreeLaunchCommandUseCase(config, FakeClipboardWriter()),
            repair = RepairWorktreesUseCase(config, executor, files),
            resolveMainBranch = ResolveMainBranchUseCase(config, executor),
            readStatus = ReadWorktreeStatusUseCase(executor, FakeFileManager()),
            cleanUp = CleanUpWorktreesUseCase(config, executor),
            detectAgents = { worktrees -> DetectRunningAgentsUseCase(executor)(config, worktrees) },
            measureSize = MeasureWorktreeSizeUseCase(FakeFileManager(), dispatcher),
            readFingerprint = ReadGitMetadataFingerprintUseCase(config, FakeFileManager(), dispatcher),
            readPorts = { Result.success(emptyMap()) },
            emulator = EmulatorUseCases.NONE,
            simulator = SimulatorUseCases.NONE,
            gradle = GradleUseCases(
                provider = { null },
                listDaemons = ListGradleDaemonsUseCase(FakeGradleDaemonSource(), FakeFileManager()),
                stopDaemons = StopGradleDaemonsUseCase(FakeGradleDaemonSource(), executor),
                isBuildCacheEnabled = { true },
            ),
            xcode = XcodeUseCases(
                provider = { null },
                supported = { false },
                list = ListDerivedDataUseCase(FakeDerivedDataSource()),
                deleteOrphans = DeleteOrphanedDerivedDataUseCase(FakeDerivedDataSource()),
            ),
        )
    }
}

internal fun uiBoard(
    repositories: List<FakeWorktreeRepository>,
    agents: Map<String, List<RunningAgent>> = emptyMap(),
    multirepoActions: MultirepoActions = MultirepoActions.NONE,
    approval: DialogRepositoryApproval = DialogRepositoryApproval(),
    customize: (FakeWorktreeRepository, WorktreeUseCases) -> WorktreeUseCases = { _, useCases -> useCases },
): WorktreeBoard = WorktreeBoard(
    useCasesFor = { config ->
        val repository = repositories.first { it.config.baseRepositoryPath == config.baseRepositoryPath }
        customize(repository, repository.useCases())
    },
    detectAgents = { Result.success(agents) },
    preferences = FakeShellPreferenceRepository(),
    ioDispatcher = Dispatchers.Unconfined,
    multirepoActions = multirepoActions,
    approval = approval,
).also {
    it.syncCatalog(repositories.map { repository -> repository.project })
    it.show(null)
}
