package app.luxion.shogunai.ui.i18n

import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.model.AppLanguage
import app.luxion.shogunai.domain.model.AgentStateSource
import app.luxion.shogunai.ui.components.AgentPhase
import app.luxion.shogunai.domain.model.InstallChannel
import app.luxion.shogunai.domain.model.PoolHolder
import app.luxion.shogunai.domain.model.PoolHolderState
import app.luxion.shogunai.domain.model.RepositoryConfigIssue
import app.luxion.shogunai.domain.model.RepositoryConfigRules
import app.luxion.shogunai.domain.model.ResourceKind
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.LocalFileOrigin
import app.luxion.shogunai.domain.model.UnavailableLocalFile
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.ui.worktree.StateGroupKind
import app.luxion.shogunai.ui.worktree.criterion
import app.luxion.shogunai.ui.worktree.hint
import java.io.IOException
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StringsTest {

    private val poolHolders = listOf(
        PoolHolder(
            ResourceKind.EMULATOR,
            "/home/dev/worktrees/TASK-1",
            "/home/dev/projects/api/.git/worktrees/TASK-1",
            PoolHolderState.RUNNING,
            false,
            null,
        ),
        PoolHolder(
            ResourceKind.EMULATOR,
            "/home/dev/worktrees/TASK-2",
            "/home/dev/projects/main-repo/.git/worktrees/TASK-2",
            PoolHolderState.BOOTING,
            false,
            null,
        ),
    )

    @Test
    fun `a cleanup kept for running agents names the worktrees and agents when they fit`() {
        val many = listOf("TASK-1", "TASK-2", "TASK-3", "TASK-4")

        assertEquals(
            "Merged worktree TASK-1 is kept because claude is running in it; close it to clean it up",
            EnglishStrings.cleanUpBlockedAgentRunning(listOf("TASK-1"), listOf("claude")),
        )
        assertEquals(
            "2 merged worktrees are kept because claude, codex are running in them (TASK-1, TASK-2); close them to clean them up",
            EnglishStrings.cleanUpBlockedAgentRunning(many.take(2), listOf("claude", "codex")),
        )
        assertEquals(
            "4 merged worktrees are kept because claude is running in them; close it to clean them up",
            EnglishStrings.cleanUpBlockedAgentRunning(many, listOf("claude")),
        )
        assertEquals(
            "El worktree mergeado TASK-1 se conserva porque claude está en ejecución en él; ciérralo para limpiarlo",
            SpanishStrings.cleanUpBlockedAgentRunning(listOf("TASK-1"), listOf("claude")),
        )
        assertEquals(
            "2 worktrees mergeados se conservan porque claude, codex están en ejecución en ellos (TASK-1, TASK-2); ciérralos para limpiarlos",
            SpanishStrings.cleanUpBlockedAgentRunning(many.take(2), listOf("claude", "codex")),
        )
        assertEquals(
            "4 worktrees mergeados se conservan porque claude está en ejecución en ellos; ciérralo para limpiarlos",
            SpanishStrings.cleanUpBlockedAgentRunning(many, listOf("claude")),
        )
    }

    @Test
    fun `a full pool names the limit, each holder as project and worktree and the way out`() {
        val error = WorktreeError.ResourcePoolFull(ResourceKind.EMULATOR, 2, poolHolders)

        val english = EnglishStrings.describe(error)
        assertTrue(english.summary.contains("limit of 2 emulators"))
        assertTrue(english.summary.contains("api · TASK-1 (running)"))
        assertTrue(english.summary.contains("main-repo · TASK-2 (booting)"))
        assertTrue(english.nextStep.contains("Preferences"))
        assertEquals(ErrorFix.OpenPreferences, english.fix)

        val spanish = SpanishStrings.describe(error)
        assertTrue(spanish.summary.contains("api · TASK-1 (en ejecución)"))
        assertTrue(spanish.nextStep.contains("Preferencias"))
    }

    @Test
    fun `a full pool names an unresponsive holder in both languages`() {
        val hung = listOf(poolHolders.first().copy(state = PoolHolderState.UNRESPONSIVE))
        val error = WorktreeError.ResourcePoolFull(ResourceKind.EMULATOR, 1, hung)

        assertTrue(EnglishStrings.describe(error).summary.contains("api · TASK-1 (unresponsive)"))
        assertTrue(SpanishStrings.describe(error).summary.contains("api · TASK-1 (no responde)"))
    }

    @Test
    fun `a full pool says how many worktrees wait and a timed-out wait names the holders`() {
        val full = WorktreeError.ResourcePoolFull(ResourceKind.EMULATOR, 2, poolHolders, waiting = 2)

        assertTrue(EnglishStrings.describe(full).summary.contains("2 worktrees are waiting for one"))
        assertTrue(SpanishStrings.describe(full).summary.contains("2 worktrees esperan uno"))

        val timedOut = WorktreeError.DeviceWaitTimedOut(ResourceKind.EMULATOR, Duration.ofMinutes(30), 2, poolHolders)

        assertTrue(EnglishStrings.describe(timedOut).summary.startsWith("No emulator was freed within 30 min: api · TASK-1"))
        assertTrue(SpanishStrings.describe(timedOut).summary.startsWith("No se liberó ningún emulador en 30 min"))
    }

    private val allStrings = AppLanguage.entries.map { it.strings() }

    @Test
    fun `each language maps to its own string table`() {
        assertEquals(EnglishStrings, AppLanguage.ENGLISH.strings())
        assertEquals(SpanishStrings, AppLanguage.SPANISH.strings())
    }

    @Test
    fun `the worktree list strings are translated and differ between languages`() {
        val english = EnglishStrings
        val spanish = SpanishStrings

        assertEquals("Worktree", english.menuWorktree)
        assertEquals("Worktree", spanish.menuWorktree)
        assertNotEquals(english.mainWorktree, spanish.mainWorktree)
        assertEquals("main", english.mainWorktree)
        assertEquals("Copy path", english.copyPath)
        assertNotEquals(english.copyPath, spanish.copyPath)
        assertEquals("Status", english.statusTitle)
        assertNotEquals(english.statusTitle, spanish.statusTitle)
        assertEquals("Agents", english.agentsTitle)
        assertNotEquals(english.agentsTitle, spanish.agentsTitle)
        assertEquals("Environment", english.environmentTitle)
        assertNotEquals(english.environmentTitle, spanish.environmentTitle)
        assertEquals("Devices", english.devicesTitle)
        assertNotEquals(english.devicesTitle, spanish.devicesTitle)
        assertEquals("Disk", english.diskTitle)
        assertNotEquals(english.diskTitle, spanish.diskTitle)
        assertEquals("Delete worktree", english.deleteWorktree)
        assertNotEquals(english.deleteWorktree, spanish.deleteWorktree)
        assertEquals("Clear selection", english.clearSelection)
        assertNotEquals(english.clearSelection, spanish.clearSelection)
    }

    @Test
    fun `the project form validation strings are translated and differ between languages`() {
        val english = EnglishStrings
        val spanish = SpanishStrings

        assertNotEquals(english.baseRepositoryNotTopLevelError, spanish.baseRepositoryNotTopLevelError)
        assertNotEquals(english.baseRepositoryAlreadyAdded("api"), spanish.baseRepositoryAlreadyAdded("api"))
        assertTrue(english.baseRepositoryAlreadyAdded("api").contains("api"))
        assertNotEquals(english.worktreesRootEmptyError, spanish.worktreesRootEmptyError)
        assertNotEquals(english.agentCommandEmptyError, spanish.agentCommandEmptyError)
        assertNotEquals(english.discardRepositoryEditsTitle, spanish.discardRepositoryEditsTitle)
        assertTrue(spanish.discardRepositoryEditsMessage("/p").contains("/p"))
    }

    @Test
    fun `the local files strings mention folders in both languages`() {
        val english = EnglishStrings
        val spanish = SpanishStrings

        assertTrue(english.removeLocalFile.contains("folder"))
        assertTrue(spanish.removeLocalFile.contains("carpeta"))
        assertTrue(english.localFilePickerDescription("/p").contains("folders"))
        assertTrue(spanish.localFilePickerDescription("/p").contains("carpetas"))
        assertTrue(english.localFilesDescription.contains("folder"))
        assertTrue(spanish.localFilesDescription.contains("carpeta"))
        assertNotEquals(english.newLocalFileLabel, spanish.newLocalFileLabel)
    }

    @Test
    fun `the worktree view strings are translated and differ between languages`() {
        val english = EnglishStrings
        val spanish = SpanishStrings
        assertEquals("All worktrees", english.allWorktrees)
        assertEquals("Todos los worktrees", spanish.allWorktrees)
        assertNotEquals(english.viewsTitle, spanish.viewsTitle)
        assertNotEquals(english.allProjects, spanish.allProjects)
        assertNotEquals(english.projectLabel, spanish.projectLabel)
        assertNotEquals(english.filterWorktreesPlaceholder, spanish.filterWorktreesPlaceholder)
        assertNotEquals(english.noWorktreeMatches, spanish.noWorktreeMatches)
        assertNotEquals(english.clearFilter, spanish.clearFilter)
        assertNotEquals(english.menuFind, spanish.menuFind)
        assertNotEquals(english.loadingWorktrees, spanish.loadingWorktrees)
        assertEquals("1 worktree", english.worktreeCount(1))
        assertEquals("3 worktrees", spanish.worktreeCount(3))
    }

    private val gitOutput = "fatal: 'TASK-123' is not a working tree"

    private val missingLocalFile = WorktreeError.LocalFilesUnavailable(
        "~/projects/main-repo",
        listOf(UnavailableLocalFile("local.properties", "~/projects/main-repo/local.properties", LocalFileOrigin.PROJECT, UnavailableReason.Missing)),
    )

    private val everyError: List<Throwable> = listOf(
        WorktreeError.BaseRepositoryNotFound("~/projects/main-repo"),
        WorktreeError.WorktreeAlreadyExists("~/projects/TASK-123"),
        WorktreeError.InvalidTaskId("bad..id"),
        missingLocalFile,
        WorktreeError.InvalidRepositoryConfig("~/projects/main-repo/.shogunai.json", "unexpected token"),
        WorktreeError.RepositoryNotFound("~/projects/main-repo"),
        WorktreeError.NotAWorktree("~/projects/TASK-123"),
        WorktreeError.LocalFileUnreadable("~/.shogunai/projects.json", "unexpected token"),
        WorktreeError.LocalFileUnreadable("~/.shogunai/settings.json", null),
        WorktreeError.LocalFileFromNewerVersion("~/.shogunai/projects.json", 2, 1),
        WorktreeError.BareRepositoryNotSupported("~/projects/main-repo.git"),
        WorktreeError.RepositoryHasNoCommits,
        WorktreeError.RepositoryConfigChanged("~/projects/main-repo/.shogunai.json"),
        WorktreeError.SecretCopyFailed(IOException("disk full")),
        WorktreeError.PostCreateCommandFailed("~/projects/TASK-123", listOf("npm", "install"), 1, "npm ERR! missing script"),
        WorktreeError.ClipboardWriteFailed(IOException("busy")),
        WorktreeError.GitLfsNotFound,
        WorktreeError.BranchNotFound("feature/TASK-123"),
        WorktreeError.StartPointNotFound("epic/redesign"),
        WorktreeError.NotABranch("v1.2.0"),
        WorktreeError.BranchAlreadyCheckedOut("feature/TASK-123", "~/projects/TASK-123"),
        WorktreeError.ProcessListingFailed(listOf("lsof", "-d", "cwd"), 1),
        WorktreeError.NoFreePort(20000, 29999),
        WorktreeError.NoEmulatorPort(5554, 5584),
        WorktreeError.ResourcePoolFull(ResourceKind.EMULATOR, 2, poolHolders),
        WorktreeError.DeviceWaitTimedOut(ResourceKind.EMULATOR, Duration.ofMinutes(30), 2, poolHolders),
        WorktreeError.AndroidSdkNotFound(listOf("ANDROID_HOME (/opt/sdk)")),
        WorktreeError.NoAvdAvailable,
        WorktreeError.EmulatorBootTimeout("emulator-5556", 180),
        WorktreeError.EmulatorExitedEarly("emulator-5556", "PANIC: Broken AVD system path"),
        WorktreeError.EmulatorUnresponsive("emulator-5556", 180),
        WorktreeError.EmulatorDidNotExit("emulator-5556", 5556),
        WorktreeError.AndroidToolFailed(listOf("adb", "devices"), 1, "adb: device offline"),
        WorktreeError.NoIosRuntime,
        WorktreeError.SimulatorBootTimeout("ShogunAi · main-repo · TASK-123", 120),
        WorktreeError.IosSimulatorProviderNotDeclared,
        WorktreeError.IosSimulatorsNotSupported,
        WorktreeError.AppleToolFailed(listOf("xcrun", "simctl", "boot"), 1, "Unable to boot device"),
        WorktreeError.EmulatorProviderNotDeclared,
        WorktreeError.EnvironmentFileTracked(".env"),
        WorktreeError.EnvironmentFileWriteFailed(".env", IOException("read-only")),
        WorktreeError.WorktreeFolderInUse("~/projects/TASK-123", true, listOf("git", "worktree", "remove", "~/projects/TASK-123"), 255, "error: failed to delete: Permission denied"),
        WorktreeError.WorktreeLocked("~/projects/TASK-123", "orca-create-preparation:v1", listOf("git", "worktree", "remove", "~/projects/TASK-123"), 128, "fatal: cannot remove a locked working tree"),
        WorktreeError.WorktreeLocked("~/projects/TASK-123", null, listOf("git", "worktree", "remove", "~/projects/TASK-123"), 128, "fatal: cannot remove a locked working tree"),
        WorktreeError.HerdrNotInstalled,
        WorktreeError.HerdrCommandFailed(listOf("herdr", "pane", "list"), "no herdr server is running"),
        WorktreeError.HerdrAgentNotStarted("w1:p2", "headroom wrap claude"),
        WorktreeError.HerdrAgentNotStarted("w1:p2", "claude", "~/projects/TASK-123"),
        WorktreeError.OrcaNotInstalled,
        WorktreeError.OrcaNotStarted,
        WorktreeError.OrcaCommandFailed(listOf("orca", "repo", "list", "--json"), "runtime_unavailable"),
        WorktreeError.OrcaAgentNotStarted("term_1", "env 'PORT=4100' claude -n main-repo-task-1"),
        WorktreeError.OrcaMultirepoFolderNotOpen("~/projects/product"),
        WorktreeError.GitCommandFailed(listOf("git", "worktree", "remove", "TASK-123"), 128, gitOutput),
        CommandExecutionException(listOf("git", "status"), IOException("No such file or directory")),
        IllegalStateException("boom"),
    )

    private val everyGitFailure: List<WorktreeError.GitCommandFailed> = listOf(
        "fatal: Unable to create '~/projects/main-repo/.git/index.lock': File exists.",
        "fatal: could not create leading directories of '~/projects/task-1': Permission denied",
        "fatal: not a git repository (or any of the parent directories): .git",
        "fatal: a branch named 'TASK-123' already exists",
        "fatal: '~/projects/task-1' contains modified or untracked files, use --force to delete it",
        "fatal: something nobody expected",
    ).map { WorktreeError.GitCommandFailed(listOf("git", "worktree", "add"), 128, it) }

    @Test
    fun `the upstream arrows explain what is not pushed and not pulled in both languages`() {
        assertEquals("1 commit not pushed · 3 commits not pulled", EnglishStrings.upstreamArrows(1, 3))
        assertEquals("2 commits not pushed", EnglishStrings.upstreamArrows(2, 0))
        assertEquals("1 commit not pulled", EnglishStrings.upstreamArrows(0, 1))
        assertEquals("1 commit sin subir · 3 commits sin traer", SpanishStrings.upstreamArrows(1, 3))
        assertEquals("2 commits sin subir", SpanishStrings.upstreamArrows(2, 0))
        assertEquals("1 commit sin traer", SpanishStrings.upstreamArrows(0, 1))
        assertEquals("in sync with its upstream", EnglishStrings.upstreamArrows(0, 0))
        assertEquals("al día con su upstream", SpanishStrings.upstreamArrows(0, 0))
    }

    @Test
    fun `the working agents are counted in both languages`() {
        assertEquals(listOf("No agents working", "1 agent working", "3 agents working"), listOf(0, 1, 3).map(EnglishStrings::agentsWorking))
        assertEquals(listOf("Ningún agente trabajando", "1 agente trabajando", "3 agentes trabajando"), listOf(0, 1, 3).map(SpanishStrings::agentsWorking))
    }

    @Test
    fun `the inactive criterion reads well for a single day in both languages`() {
        assertEquals("No agent running and no activity in the last day, even with uncommitted or unpushed work.", EnglishStrings.groupInactiveCriterion(1))
        assertEquals("Sin agente en marcha y sin actividad en el último día, aunque tenga trabajo sin commit o sin subir.", SpanishStrings.groupInactiveCriterion(1))
        assertEquals("Sin agente en marcha y sin actividad en los últimos 3 días, aunque tenga trabajo sin commit o sin subir.", SpanishStrings.groupInactiveCriterion(3))
    }

    @Test
    fun `every state group has its own hint and criterion in both languages`() {
        assertEquals("agent blocked or done", StateGroupKind.WAITING_FOR_YOU.hint(EnglishStrings))
        assertEquals("agente bloqueado o terminado", StateGroupKind.WAITING_FOR_YOU.hint(SpanishStrings))
        assertEquals("uncommitted or unpushed", StateGroupKind.UNFINISHED.hint(EnglishStrings))
        assertEquals("sin commit o sin subir", StateGroupKind.UNFINISHED.hint(SpanishStrings))
        allStrings.forEach { strings ->
            val hints = StateGroupKind.entries.map { it.hint(strings) }
            val criteria = StateGroupKind.entries.map { it.criterion(strings) }
            assertTrue((hints + criteria).all { it.isNotBlank() })
            assertEquals(hints.size, hints.toSet().size)
            assertEquals(criteria.size, criteria.toSet().size)
        }
        StateGroupKind.entries.forEach { kind ->
            assertNotEquals(kind.hint(EnglishStrings), kind.hint(SpanishStrings))
            assertNotEquals(kind.criterion(EnglishStrings), kind.criterion(SpanishStrings))
        }
    }

    @Test
    fun `the forced removal of a locked worktree names the lock and its reason`() {
        assertEquals(
            "\"~/projects/TASK-123\" is locked: orca-create-preparation:v1. Forcing the deletion overrides the lock.",
            EnglishStrings.forceRemoveLockedMessage("~/projects/TASK-123", "orca-create-preparation:v1"),
        )
        assertEquals(
            "\"~/projects/TASK-123\" está bloqueado. Forzar la eliminación se salta el bloqueo.",
            SpanishStrings.forceRemoveLockedMessage("~/projects/TASK-123", null),
        )
        allStrings.forEach { strings ->
            assertTrue(strings.forceRemoveLockedMessage("~/projects/TASK-123", null).contains("~/projects/TASK-123"))
            assertTrue(strings.forceRemoveLockedMessage("~/projects/TASK-123", "preparing").contains("preparing"))
        }
    }

    @Test
    fun `every error has a summary and a next step in both languages`() {
        (everyError + everyGitFailure).forEach { error ->
            val english = EnglishStrings.describe(error)
            val spanish = SpanishStrings.describe(error)
            listOf(english, spanish).forEach {
                assertTrue(it.summary.isNotBlank(), error.toString())
                assertTrue(it.nextStep.isNotBlank(), error.toString())
            }
            assertNotEquals(english.summary, spanish.summary, error.toString())
            assertNotEquals(english.nextStep, spanish.nextStep, error.toString())
        }
    }

    @Test
    fun `summaries never contain raw command lines, exit codes or tool output`() {
        val rawFragments = listOf(
            gitOutput, "128", "git worktree remove", "adb devices", "adb: device offline",
            "Unable to boot device", "xcrun simctl boot", "lsof -d cwd", "no herdr server is running",
            "disk full", "unexpected token", "ANDROID_HOME (/opt/sdk)", "boom", "exit code", "runtime_unavailable",
        )
        (everyError + everyGitFailure).forEach { error ->
            allStrings.forEach { strings ->
                val description = strings.describe(error)
                rawFragments.forEach { fragment ->
                    assertTrue(!description.summary.contains(fragment), "${description.summary} contains $fragment")
                    assertTrue(!description.nextStep.contains(fragment), "${description.nextStep} contains $fragment")
                }
            }
        }
    }

    @Test
    fun `domain errors name the data they are about`() {
        val named = listOf(
            WorktreeError.BaseRepositoryNotFound("~/projects/main-repo") to "~/projects/main-repo",
            WorktreeError.WorktreeAlreadyExists("~/projects/TASK-123") to "~/projects/TASK-123",
            WorktreeError.InvalidTaskId("bad..id") to "bad..id",
            missingLocalFile to "local.properties",
            WorktreeError.InvalidRepositoryConfig("~/projects/main-repo/.shogunai.json", "x") to "~/projects/main-repo/.shogunai.json",
            WorktreeError.RepositoryConfigChanged("~/projects/main-repo/.shogunai.json") to "~/projects/main-repo/.shogunai.json",
            WorktreeError.BranchNotFound("feature/TASK-123") to "feature/TASK-123",
            WorktreeError.StartPointNotFound("epic/redesign") to "epic/redesign",
            WorktreeError.NotABranch("v1.2.0") to "v1.2.0",
            WorktreeError.BranchAlreadyCheckedOut("feature/TASK-123", "~/projects/TASK-123") to "~/projects/TASK-123",
            WorktreeError.NoEmulatorPort(5554, 5584) to "5584",
            WorktreeError.EmulatorBootTimeout("emulator-5556", 180) to "emulator-5556",
            WorktreeError.EmulatorUnresponsive("emulator-5560", 180) to "emulator-5560",
            WorktreeError.EmulatorDidNotExit("emulator-5560", 5560) to "5560",
            WorktreeError.EnvironmentFileTracked(".env") to ".env",
            WorktreeError.WorktreeLocked("~/projects/TASK-123", "orca-create-preparation:v1", emptyList(), 128, "") to "orca-create-preparation:v1",
        )
        named.forEach { (error, expected) ->
            allStrings.forEach { strings ->
                val description = strings.describe(error)
                assertTrue((description.summary + description.nextStep).contains(expected), description.summary)
            }
        }
    }

    @Test
    fun `a locked worktree keeps Git's refusal in the technical details`() {
        val command = listOf("git", "worktree", "remove", "~/projects/TASK-123")
        val error = WorktreeError.WorktreeLocked("~/projects/TASK-123", null, command, 128, "fatal: cannot remove a locked working tree")

        allStrings.forEach { strings ->
            val details = strings.describe(error).details
            assertEquals(command, details?.command)
            assertEquals(128, details?.exitCode)
            assertEquals("fatal: cannot remove a locked working tree", details?.output)
        }
    }

    @Test
    fun `git failures keep Git's output verbatim in the technical details`() {
        val error = WorktreeError.GitCommandFailed(listOf("git", "worktree", "remove", "TASK-123"), 128, gitOutput)

        allStrings.forEach { strings ->
            val details = strings.describe(error).details
            assertEquals(gitOutput, details?.output)
            assertEquals(128, details?.exitCode)
            assertEquals(listOf("git", "worktree", "remove", "TASK-123"), details?.command)
            assertEquals("git worktree remove TASK-123\nexit code 128\n$gitOutput", details?.asPlainText())
        }
    }

    @Test
    fun `recognized git causes get a specific explanation`() {
        val lock = WorktreeError.GitCommandFailed(
            listOf("git", "worktree", "add"),
            128,
            "fatal: Unable to create '~/projects/main-repo/.git/index.lock': File exists.",
        )
        val unknown = WorktreeError.GitCommandFailed(listOf("git", "worktree", "add"), 128, "fatal: something nobody expected")

        val lockDescription = EnglishStrings.describe(lock)
        assertTrue(lockDescription.summary.contains("Another Git process"))
        assertTrue(lockDescription.nextStep.contains("~/projects/main-repo/.git/index.lock"))
        val unknownDescription = EnglishStrings.describe(unknown)
        assertEquals("The Git operation failed.", unknownDescription.summary)
        assertEquals("Check the technical details.", unknownDescription.nextStep)
    }

    @Test
    fun `errors wrapping a cause keep the cause's message in the technical details`() {
        val error = WorktreeError.SecretCopyFailed(IOException("disk full"))

        allStrings.forEach { assertEquals("disk full", it.describe(error).details?.output) }
    }

    @Test
    fun `an agent that doesn't start in Herdr keeps its pane and command in the details`() {
        val error = WorktreeError.HerdrAgentNotStarted("w1:p2", "headroom wrap claude")

        allStrings.forEach { strings ->
            val output = strings.describe(error).details?.output.orEmpty()
            assertTrue(output.contains("w1:p2") && output.contains("headroom wrap claude"), output)
        }
    }

    @Test
    fun `an agent whose Herdr shell lost its folder suggests changing into it`() {
        val error = WorktreeError.HerdrAgentNotStarted("w1:p2", "claude", "~/projects/TASK-123")

        allStrings.forEach { strings ->
            val description = strings.describe(error)
            assertTrue(description.summary.contains("Herdr"), description.summary)
            assertTrue(description.nextStep.contains("cd '~/projects/TASK-123'"), description.nextStep)
            assertTrue(description.details?.output.orEmpty().contains("lost folder: ~/projects/TASK-123"))
        }
    }

    @Test
    fun `an agent that doesn't start in Orca keeps its terminal and command in the details`() {
        val error = WorktreeError.OrcaAgentNotStarted("term_1", "env 'PORT=4100' claude -n main-repo-task-1")

        allStrings.forEach { strings ->
            val output = strings.describe(error).details?.output.orEmpty()
            assertTrue(output.contains("term_1") && output.contains("claude -n main-repo-task-1"), output)
        }
    }

    @Test
    fun `Orca's error message is kept in the details and Orca's site is named when it is missing`() {
        val failed = WorktreeError.OrcaCommandFailed(listOf("orca", "repo", "list", "--json"), "runtime_unavailable")

        allStrings.forEach { strings ->
            assertEquals("runtime_unavailable", strings.describe(failed).details?.output)
            assertTrue(strings.describe(WorktreeError.OrcaNotInstalled).nextStep.contains("https://onorca.dev"))
        }
    }

    @Test
    fun `a multirepo folder without an Orca workspace names the folder and both ways to add it`() {
        val error = WorktreeError.OrcaMultirepoFolderNotOpen("~/projects/product")

        allStrings.forEach { strings ->
            val description = strings.describe(error)
            assertTrue(description.summary.contains("~/projects/product"), description.summary)
            assertTrue(description.nextStep.contains("\"") && description.nextStep.count { it == ';' } >= 1, description.nextStep)
        }
        assertTrue(error.message.orEmpty().contains("Open as Folder") && error.message.orEmpty().contains("folder workspace"))
    }

    @Test
    fun `the Orca outcomes, origin and notices are translated and keep their data`() {
        allStrings.forEach { strings ->
            assertNotEquals(strings.agentStartedInOrca("TASK-123"), strings.focusedInOrca("TASK-123"))
            assertTrue(strings.agentStartedInOrca("TASK-123").contains("TASK-123"))
            val failed = strings.orcaCloseFailed("~/projects/TASK-123", "runtime_unavailable")
            assertTrue(failed.contains("~/projects/TASK-123") && failed.contains("runtime_unavailable"), failed)
        }
        assertNotEquals(EnglishStrings.agentStartedInOrca("TASK-123"), SpanishStrings.agentStartedInOrca("TASK-123"))
        assertNotEquals(EnglishStrings.focusedInOrca("TASK-123"), SpanishStrings.focusedInOrca("TASK-123"))
        assertNotEquals(EnglishStrings.openInOrca, SpanishStrings.openInOrca)
        assertNotEquals(EnglishStrings.orcaTerminalsWillClose, SpanishStrings.orcaTerminalsWillClose)
        assertNotEquals(EnglishStrings.orcaCleanupNotice, SpanishStrings.orcaCleanupNotice)
        assertNotEquals(EnglishStrings.openInOrcaMark, SpanishStrings.openInOrcaMark)
        assertEquals("Orca", EnglishStrings.originOrca)
        assertEquals("Orca", SpanishStrings.originOrca)
    }

    @Test
    fun `the three Herdr outcomes read differently in both languages`() {
        allStrings.forEach { strings ->
            val worktree = listOf(strings.openedInHerdr("TASK-123"), strings.agentStartedInHerdr("TASK-123"), strings.focusedInHerdr("TASK-123"))
            val multirepo = listOf(strings.multirepoAgentOpened, strings.multirepoAgentStarted, strings.multirepoAgentFocused)
            assertEquals(3, worktree.toSet().size)
            assertEquals(3, multirepo.toSet().size)
        }
        assertNotEquals(EnglishStrings.agentStartedInHerdr("TASK-123"), SpanishStrings.agentStartedInHerdr("TASK-123"))
        assertNotEquals(EnglishStrings.multirepoAgentStarted, SpanishStrings.multirepoAgentStarted)
    }

    @Test
    fun `commands that can't start name the tool and keep the command in the details`() {
        val error = CommandExecutionException(listOf("git", "status"), IOException("No such file or directory"))

        assertTrue(EnglishStrings.describe(error).summary.contains("git"))
        assertTrue(SpanishStrings.describe(error).summary.contains("git"))
        assertEquals(listOf("git", "status"), EnglishStrings.describe(error).details?.command)
    }

    @Test
    fun `unexpected throwables use the generic message and keep theirs in the details`() {
        val description = EnglishStrings.describe(IllegalStateException("boom"))

        assertEquals("Something unexpected went wrong.", description.summary)
        assertEquals("boom", description.details?.output)
    }

    @Test
    fun `unavailable local files are named with a fix built from their reasons`() {
        val base = "~/projects/main-repo"
        val error = WorktreeError.LocalFilesUnavailable(
            base,
            listOf(
                UnavailableLocalFile("local.properties", "$base/local.properties", LocalFileOrigin.PROJECT, UnavailableReason.Missing),
                UnavailableLocalFile("keys.properties", "$base/keys.properties", LocalFileOrigin.REPOSITORY, UnavailableReason.BrokenLink("/missing/keys.properties")),
            ),
        )

        val english = EnglishStrings.describe(error)
        assertEquals(
            "These local files can't be copied or linked from $base: local.properties, keys.properties. Nothing was changed.",
            english.summary,
        )
        assertEquals(
            "Create the missing ones there, restore the targets of the broken links, or remove them from the project's local files and .shogunai.json or .worktreeinclude.",
            english.nextStep,
        )
        val spanish = SpanishStrings.describe(error)
        assertEquals(
            "No se pueden copiar ni enlazar estos archivos locales desde $base: local.properties, keys.properties. No se ha cambiado nada.",
            spanish.summary,
        )
        assertEquals(
            "Crea los que faltan ahí, restaura los destinos de los enlaces rotos, o quítalos de los archivos locales del proyecto y .shogunai.json o .worktreeinclude.",
            spanish.nextStep,
        )
        assertEquals(
            listOf(
                "local.properties: not found at $base/local.properties. Create it there, or remove it from the project's local files",
                "keys.properties: $base/keys.properties is a link to /missing/keys.properties, which doesn't exist. " +
                    "Restore /missing/keys.properties or replace the link with the file, or stop matching it in .shogunai.json or .worktreeinclude",
            ),
            english.details?.output?.lines(),
        )
        assertEquals(ErrorFix.OpenProjectSettings, english.fix)
    }

    @Test
    fun `an unreadable local file asks to make it readable`() {
        val error = WorktreeError.LocalFilesUnavailable(
            "~/projects/main-repo",
            listOf(UnavailableLocalFile("local.properties", "~/projects/main-repo/local.properties", LocalFileOrigin.PROJECT, UnavailableReason.Unreadable(null))),
        )

        assertEquals("Make the unreadable ones readable for your user, or remove them from the project's local files.", EnglishStrings.describe(error).nextStep)
        assertEquals("Da permiso de lectura a tu usuario sobre los que no se pueden leer, o quítalos de los archivos locales del proyecto.", SpanishStrings.describe(error).nextStep)
    }

    @Test
    fun `errors about a project's repository offer to open its settings`() {
        listOf(
            WorktreeError.BaseRepositoryNotFound("~/projects/main-repo"),
            WorktreeError.RepositoryNotFound("~/projects/main-repo"),
            WorktreeError.EmulatorProviderNotDeclared,
        ).forEach { assertEquals(ErrorFix.OpenProjectSettings, EnglishStrings.describe(it).fix) }
        assertNull(EnglishStrings.describe(WorktreeError.NoAvdAvailable).fix)
    }

    @Test
    fun `each language names itself in its own language`() {
        assertEquals("English", EnglishStrings.languageName)
        assertEquals("Español", SpanishStrings.languageName)
    }

    @Test
    fun `the current branch start point says it is the same as shogun new`() {
        assertEquals("Current branch of the repository (develop) · same as shogun new", EnglishStrings.startFromCurrentBranch("develop"))
        assertEquals("Current commit of the repository · same as shogun new", EnglishStrings.startFromCurrentBranch(null))
        assertEquals("Rama actual del repositorio (develop) · igual que shogun new", SpanishStrings.startFromCurrentBranch("develop"))
        assertEquals("Commit actual del repositorio · igual que shogun new", SpanishStrings.startFromCurrentBranch(null))
    }

    @Test
    fun `agent labels name the agent and translate each phase`() {
        AgentPhase.entries.forEach { phase ->
            val english = EnglishStrings.agentLabel("Claude", phase)
            val spanish = SpanishStrings.agentLabel("Claude", phase)

            assertTrue(english.startsWith("Claude · ") && spanish.startsWith("Claude · "))
            assertNotEquals(english, spanish)
        }
        assertEquals("Claude · needs you", EnglishStrings.agentLabel("Claude", AgentPhase.NEEDS_YOU))
        assertEquals("Claude · te necesita", SpanishStrings.agentLabel("Claude", AgentPhase.NEEDS_YOU))
    }

    @Test
    fun `the agent's source and the environment summary are translated`() {
        assertEquals("State from Orca", EnglishStrings.agentStateSource(AgentStateSource.ORCA))
        assertEquals("Estado de Orca", SpanishStrings.agentStateSource(AgentStateSource.ORCA))
        assertNotEquals(EnglishStrings.agentStateSource(null), SpanishStrings.agentStateSource(null))
        assertEquals("2 ports · 5 vars", EnglishStrings.environmentSummary(2, 5))
        assertEquals("1 puerto · 1 variable", SpanishStrings.environmentSummary(1, 1))
        assertEquals("", EnglishStrings.environmentSummary(0, 0))
    }

    @Test
    fun `the Herdr close warning and notices are translated and keep their data`() {
        val english = EnglishStrings.herdrCloseFailed("~/projects/TASK-123", "workspace w2 not found")
        val spanish = SpanishStrings.herdrCloseFailed("~/projects/TASK-123", "workspace w2 not found")

        listOf(english, spanish).forEach {
            assertTrue(it.contains("~/projects/TASK-123") && it.contains("workspace w2 not found"), it)
        }
        assertNotEquals(english, spanish)
        assertNotEquals(EnglishStrings.herdrWorkspaceWillClose, SpanishStrings.herdrWorkspaceWillClose)
        assertNotEquals(EnglishStrings.herdrCleanupNotice, SpanishStrings.herdrCleanupNotice)
        assertNotEquals(EnglishStrings.openInHerdrMark, SpanishStrings.openInHerdrMark)
    }

    @Test
    fun `every documented template resolves`() {
        allStrings.forEach { strings ->
            assertTrue(strings.templateHelp.isNotEmpty())
            strings.templateHelp.forEach { help ->
                assertNull(RepositoryConfigRules.templateIssue("VAR", help.template), help.template)
                assertTrue(help.description.isNotBlank())
            }
        }
        assertEquals(EnglishStrings.templateHelp.map { it.template }, SpanishStrings.templateHelp.map { it.template })
    }

    @Test
    fun `every repository configuration issue has a translated message`() {
        val issues = listOf(
            RepositoryConfigIssue.InvalidMemorySize,
            RepositoryConfigIssue.InvalidMinutes,
            RepositoryConfigIssue.InvalidVariableName,
            RepositoryConfigIssue.ReservedVariableName,
            RepositoryConfigIssue.DuplicateVariableName,
            RepositoryConfigIssue.UnclosedPlaceholder,
            RepositoryConfigIssue.UnknownPlaceholder("branch"),
            RepositoryConfigIssue.EnvFileOutsideWorktree,
        )
        issues.forEach { issue ->
            val english = EnglishStrings.repositoryConfigIssue(issue)
            val spanish = SpanishStrings.repositoryConfigIssue(issue)
            assertTrue(english.isNotBlank() && spanish.isNotBlank())
            assertNotEquals(english, spanish)
        }
        assertTrue(EnglishStrings.repositoryConfigIssue(RepositoryConfigIssue.UnknownPlaceholder("branch")).contains("branch"))
    }

    @Test
    fun `the command palette strings are translated`() {
        assertEquals("Command palette", EnglishStrings.menuCommandPalette)
        assertNotEquals(EnglishStrings.menuCommandPalette, SpanishStrings.menuCommandPalette)
        assertNotEquals(EnglishStrings.paletteNoResults, SpanishStrings.paletteNoResults)
        assertNotEquals(EnglishStrings.paletteKindAction, SpanishStrings.paletteKindAction)
        assertNotEquals(EnglishStrings.paletteNewWorktreeIn("api"), SpanishStrings.paletteNewWorktreeIn("api"))
        assertNotEquals(EnglishStrings.paletteSettingsOf("api"), SpanishStrings.paletteSettingsOf("api"))
        allStrings.forEach { assertTrue(it.paletteNewWorktreeIn("api").contains("api")) }
    }

    @Test
    fun `the post-creation approval strings are translated`() {
        listOf<(app.luxion.shogunai.ui.i18n.Strings) -> String>(
            { it.postCreateApprovalTitle },
            { it.postCreateApprovalExplanation },
            { it.runAndRemember },
            { it.skipCommands },
            { it.postCreateCommandsTitle },
            { it.postCreateApproved },
            { it.postCreateNotApproved },
            { it.approveCommands },
            { it.revokeApproval },
            { it.worktreeCreatedCommandsSkipped("TASK-1") },
        ).forEach { text ->
            assertTrue(text(EnglishStrings).isNotBlank() && text(SpanishStrings).isNotBlank())
            assertNotEquals(text(EnglishStrings), text(SpanishStrings))
        }
    }

    @Test
    fun `the update strings are translated and name both versions`() {
        assertEquals("Check for Updates…", EnglishStrings.menuCheckForUpdates)
        assertNotEquals(EnglishStrings.menuCheckForUpdates, SpanishStrings.menuCheckForUpdates)
        assertNotEquals(EnglishStrings.updateSkipVersion, SpanishStrings.updateSkipVersion)
        assertNotEquals(EnglishStrings.updateCheckAutomaticallyLabel, SpanishStrings.updateCheckAutomaticallyLabel)
        allStrings.forEach { strings ->
            val message = strings.updateAvailableMessage("1.3.0", "1.2.0")
            assertTrue("1.3.0" in message && "1.2.0" in message)
            assertTrue("brew upgrade --cask shogunai" in strings.updateCommandReminder(InstallChannel.HOMEBREW, "brew upgrade --cask shogunai"))
        }
    }

    @Test
    fun `grouped release summaries count the resources in both languages`() {
        assertEquals(
            "3 emulators were released to make room for other worktrees",
            EnglishStrings.releasedSummary(ResourceKind.EMULATOR, 3),
        )
        assertEquals(
            "Se borraron 2 simuladores para dejar sitio a otros worktrees",
            SpanishStrings.releasedSummary(ResourceKind.IOS_SIMULATOR, 2),
        )
        assertEquals("Details (3)", EnglishStrings.noticeDetails(3))
        assertEquals("Detalles (3)", SpanishStrings.noticeDetails(3))
    }

    @Test
    fun `the gradle daemons summary counts gradle and kotlin daemons apart`() {
        assertEquals("5 Gradle daemons and 2 Kotlin · 4.5 GB", EnglishStrings.gradleDaemonsSummary(5, 2, "4.5 GB"))
        assertEquals("5 daemons de Gradle y 2 de Kotlin · 4.5 GB", SpanishStrings.gradleDaemonsSummary(5, 2, "4.5 GB"))
        assertEquals("1 Gradle daemon · 300 MB", EnglishStrings.gradleDaemonsSummary(1, 0, "300 MB"))
        assertEquals("3 daemons de Gradle · 1 GB", SpanishStrings.gradleDaemonsSummary(3, 0, "1 GB"))
    }

    @Test
    fun `over the limit with nothing idle explains why`() {
        assertEquals(
            "None can be stopped now: 4 are running a build and 1 has an unknown state. Idle ones are stopped automatically while over the limit.",
            EnglishStrings.overLimitNothingIdle(4, 1),
        )
        assertEquals(
            "Ninguno se puede parar ahora: 4 tienen un build en curso y 1 tiene un estado desconocido. " +
                "Los que queden inactivos se paran automáticamente mientras se supere el límite.",
            SpanishStrings.overLimitNothingIdle(4, 1),
        )
        assertEquals(
            "None can be stopped now: 1 is running a build. Idle ones are stopped automatically while over the limit.",
            EnglishStrings.overLimitNothingIdle(1, 0),
        )
    }

    @Test
    fun `an accumulated trim names its trims and the last time`() {
        assertEquals(
            "Se detuvieron 22 daemons de Gradle inactivos para mantenerse dentro del límite de 3 · 15 veces, la última a las 00:09",
            SpanishStrings.trimmedNotice(22, 3, 15, "00:09"),
        )
        assertEquals(
            "Se detuvo 1 daemon de Gradle inactivo para mantenerse dentro del límite de 3 a las 00:09",
            SpanishStrings.trimmedNotice(1, 3, 1, "00:09"),
        )
    }
}
