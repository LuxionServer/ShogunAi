package dev.taxilane.ui.worktree

import dev.taxilane.domain.ScriptedShellCommandExecutor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.taxilane.ComposeUseCases
import dev.taxilane.EmulatorUseCases
import dev.taxilane.GradleUseCases
import dev.taxilane.HerdrUseCases
import dev.taxilane.MavenUseCases
import dev.taxilane.OrcaUseCases
import dev.taxilane.SimulatorUseCases
import dev.taxilane.XcodeUseCases
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.DockerComposeProvider
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.MavenProvider
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.SimulatorDevice
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.domain.model.XcodeProvider
import dev.taxilane.domain.usecase.CleanUpWorktreesUseCase
import dev.taxilane.domain.usecase.DeleteOrphanedDerivedDataUseCase
import dev.taxilane.domain.usecase.ListDerivedDataUseCase
import dev.taxilane.domain.usecase.ListGradleDaemonsUseCase
import dev.taxilane.domain.usecase.StopGradleDaemonsUseCase
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.multirepo.multirepoMemberships
import dev.taxilane.ui.shell.LocalAppMessages
import dev.taxilane.ui.shell.rememberAppMessages
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CleanupDialogUiTest {

    private val strings = EnglishStrings
    private val api = FakeWorktreeRepository("api", listOf("/home/dev/projects/api-TASK-1" to "feature/TASK-1", "/home/dev/projects/api-TASK-2" to "feature/TASK-2"))
    private val docs = FakeWorktreeRepository("docs", listOf("/home/dev/projects/docs-TASK-1" to "feature/TASK-1"))

    private fun ComposeUiTest.show(board: WorktreeBoard) {
        setContent {
            val messages = rememberAppMessages()
            CompositionLocalProvider(LocalAppMessages provides messages) {
                MaterialTheme {
                    Box(Modifier.size(1000.dp, 900.dp)) {
                        WorktreeScreen(board, onOpenProjectSettings = {}, onSeeAll = {}, onOpenMachine = {})
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 5_000) { board.isCatalogLoaded }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun everyProvider(repository: FakeWorktreeRepository, useCases: dev.taxilane.WorktreeUseCases, gate: CompletableDeferred<Unit>) =
        if (repository.id != "api") {
            useCases
        } else {
            useCases.copy(
                detectAgents = { Result.success(mapOf("/home/dev/projects/api-TASK-2" to listOf(RunningAgent("claude")))) },
                gradle = GradleUseCases(
                    provider = { GradleProvider() },
                    listDaemons = ListGradleDaemonsUseCase(FakeGradleDaemonSource(), FakeFileManager()),
                    stopDaemons = StopGradleDaemonsUseCase(FakeGradleDaemonSource(), repository.executor),
                    isBuildCacheEnabled = { true },
                ),
                maven = MavenUseCases(provider = { MavenProvider() }),
                compose = ComposeUseCases(provider = { DockerComposeProvider() }),
                emulator = EmulatorUseCases.NONE.copy(declared = { true }),
                simulator = SimulatorUseCases.NONE.copy(
                    declared = { true },
                    orphans = { Result.success(listOf(SimulatorDevice("SIM-9", "Taxilane · api · gone", SimulatorState.SHUTDOWN))) },
                ),
                xcode = XcodeUseCases(
                    provider = { XcodeProvider() },
                    supported = { true },
                    list = ListDerivedDataUseCase(
                        FakeDerivedDataSource(
                            existing = listOf(
                                DerivedDataFolder("/home/dev/DerivedData/App-a", "/home/dev/gone/App.xcodeproj", 2048L, null),
                                DerivedDataFolder("/home/dev/DerivedData/App-b", "/home/dev/gone/Other.xcodeproj", null, null),
                            ),
                        ),
                    ),
                    deleteOrphans = DeleteOrphanedDerivedDataUseCase(FakeDerivedDataSource()),
                ),
                herdr = HerdrUseCases.NONE.copy(openWorkspaces = { paths -> paths.associateWith { "w1" } }),
                orca = OrcaUseCases.NONE.copy(withTerminals = { paths -> paths.toSet() }),
                cleanUp = CleanUpWorktreesUseCase(
                    repository.config,
                    object : ScriptedShellCommandExecutor() {
                        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
                            gate.await()
                            return repository.executor.respond(command, workingDirectory)
                        }
                    },
                ),
            )
        }

    @Test
    fun `the cleanup dialog lists every project's candidates and offers every provider's options`() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val board = uiBoard(listOf(api, docs)) { repository, useCases -> everyProvider(repository, useCases, gate) }
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.holder("api")!!.isXcodeRepository && board.holder("api")!!.derivedDataOrphans.isNotEmpty() }

        runOnIdle { board.openCleanup() }
        waitForText(strings.alsoDeleteDerivedData)
        waitForText(strings.herdrCleanupNotice)
        val checkboxes = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        listOf(0, 4, 3, 7, 1, 2, 5, 6).forEach { index -> onAllNodes(checkboxes)[index].performSemanticsAction(SemanticsActions.OnClick) }
        runOnIdle {
            assertTrue(board.cleanupDeleteBranches)
            assertFalse(board.cleanupDownComposeProjects)
            assertFalse(board.cleanupRemoveComposeVolumes)
            assertFalse(board.cleanupDeleteDerivedData)
        }

        runOnIdle { board.confirmCleanup() }
        waitUntil { board.isCleaningUp }
        waitForIdle()
        gate.complete(Unit)
        waitUntil(timeoutMillis = 5_000) { !board.isCleaningUp }
    }

    @Test
    fun `a group cleanup leaves out the derived data and the orphans`() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        gate.complete(Unit)
        val board = uiBoard(listOf(api, docs)) { repository, useCases -> everyProvider(repository, useCases, gate) }
        val product = Multirepo(
            "/home/dev/projects/product",
            MultirepoDeclaration(repos = mapOf("api" to api.base, "docs" to docs.base), worktreesRoot = "../product-worktrees"),
            approved = true,
        )
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        board.showMultirepo(product.folder)
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.changeView.groups.isNotEmpty() }

        runOnIdle { board.openGroupCleanup(board.changeView.groups.single()) }
        waitForText(strings.cleanUpGroupTitle)

        runOnIdle { assertTrue(onAllNodesWithText(strings.alsoDeleteDerivedData).fetchSemanticsNodes().isEmpty()) }
    }

    @Test
    fun `a single project's cleanup of orphans only has no headings and no candidates`() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        gate.complete(Unit)
        api.respond = { command ->
            if (command == listOf("git", "rev-list", "--left-right", "--count", "origin/main...HEAD")) {
                dev.taxilane.domain.FakeShellCommandExecutor.success(command, "0\t1\n")
            } else {
                null
            }
        }
        val board = uiBoard(listOf(api)) { repository, useCases ->
            everyProvider(repository, useCases, gate).copy(
                xcode = XcodeUseCases(
                    provider = { XcodeProvider() },
                    supported = { true },
                    list = ListDerivedDataUseCase(FakeDerivedDataSource()),
                    deleteOrphans = DeleteOrphanedDerivedDataUseCase(FakeDerivedDataSource()),
                ),
            )
        }
        board.show("api")
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.holder("api")!!.orphanedSimulators.isNotEmpty() }

        runOnIdle { board.openCleanup() }
        waitForText(strings.alsoDeleteSimulators)

        runOnIdle { assertTrue(board.cleanupProjects.single().worktrees.isEmpty()) }
    }
}
