package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MigrateLegacyLeftoversUseCaseTest {

    private val fixture = LegacyLeftoversFixture()
    private val kmp = FakeKmpTestWiring()
    private val trashed = mutableListOf<String>()
    private var moveUserFolder: () -> Result<UserFolderMigration> = {
        fixture.files.delete("/home/dev/.shogunai")
        Result.success(UserFolderMigration.Moved("/home/dev/.shogunai", "/home/dev/.taxilane"))
    }
    private var replaceLauncher: suspend () -> Result<Unit> = {
        fixture.launcher = null
        Result.success(Unit)
    }
    private val registered = mutableListOf<String>()
    private val multirepoFolders = mutableListOf<String>()
    private var registryFailure: Exception? = null
    private var legacyAppRunning = false

    private val migrate = MigrateLegacyLeftoversUseCase(
        fixture.detect,
        fixture.files,
        fixture.hooks,
        kmp,
        LegacyMigrationSteps(
            moveUserFolder = { moveUserFolder() },
            replaceHerdrPlugin = {
                fixture.herdrPlugin = false
                Result.success(true)
            },
            replaceLauncher = { replaceLauncher() },
            moveToTrash = {
                trashed += it
                fixture.files.delete(it)
            },
            registeredRepositories = { registryFailure?.let { throw it } ?: registered },
            knownMultirepoFolders = { registryFailure?.let { throw it } ?: multirepoFolders },
            legacyAppRunning = { legacyAppRunning },
        ),
    )

    @Test
    fun `every leftover is cleaned and only the old package remains to the user`() = runTest {
        fixture.everything()
        fixture.files.writeText("${fixture.repository}/.shogunai.json", """{"ports":["PORT"]}""")

        val report = migrate(fixture.workingDirectory)

        assertEquals(emptyList(), report.failed)
        assertEquals(listOf(LegacyLeftover.Package(InstallChannel.LEGACY_HOMEBREW, "brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai")), report.remaining)
        assertEquals(10, report.cleaned.size)
        assertEquals(
            listOf("${fixture.repository}/.shogunai.json", "/home/dev/projects/.shogunai-multirepo.json"),
            report.renamedFiles,
        )
        assertEquals("""{"ports":["PORT"]}""", fixture.files.readText("${fixture.repository}/.taxilane.json"))
        assertTrue(fixture.files.exists("/home/dev/projects/.taxilane-multirepo.json"))
        assertFalse(fixture.files.exists("/home/dev/.shogunai"))
        assertEquals(1, kmp.installs)
        assertEquals(listOf("/Applications/ShogunAi.app"), trashed)
        assertFalse(fixture.hooks.hasLegacyHooks(fixture.userSettings))
    }

    @Test
    fun `a legacy folder on its own is moved and a new file already in place wins`() = runTest {
        fixture.create("/home/dev/.shogunai", "${fixture.repository}/.shogunai.json")
        fixture.files.writeText("${fixture.repository}/.taxilane.json", "new")

        val report = migrate(fixture.repository)

        assertEquals(emptyList(), report.remaining)
        assertEquals("new", fixture.files.readText("${fixture.repository}/.taxilane.json"))
    }

    @Test
    fun `failures are reported with their reason and the rest is still cleaned`() = runTest {
        fixture.create("/home/dev/.shogunai", fixture.headlessInitScript)
        fixture.launcher = "/usr/local/bin/shogun"
        moveUserFolder = { Result.failure(IllegalStateException("ShogunAi is running")) }
        replaceLauncher = { Result.failure(IllegalStateException()) }

        val report = migrate(fixture.workingDirectory)

        assertEquals(
            listOf(
                LegacyMigrationFailure(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false), "ShogunAi is running"),
                LegacyMigrationFailure(LegacyLeftover.Launcher("/usr/local/bin/shogun"), "IllegalStateException"),
            ),
            report.failed,
        )
        assertEquals(listOf<LegacyLeftover>(LegacyLeftover.InitScript(fixture.headlessInitScript)), report.cleaned)
        assertEquals(0, kmp.installs)
    }

    @Test
    fun `other registered projects that still have the old file are listed`() = runTest {
        registered += listOf(fixture.repository, "/home/dev/projects/other-repo", "/home/dev/projects/clean-repo", "/home/dev/projects/third-repo")
        fixture.create("/home/dev/projects/other-repo/.shogunai.json", "/home/dev/projects/third-repo/.shogunai.json")

        assertEquals(listOf("/home/dev/projects/other-repo"), migrate("/home/dev/projects/third-repo").otherProjects)
        assertEquals(listOf("/home/dev/projects/other-repo", "/home/dev/projects/third-repo"), migrate(fixture.workingDirectory).otherProjects)
    }

    @Test
    fun `at startup only the user's integrations are replaced, never the repository's files or hooks`() = runTest {
        fixture.everything()
        fixture.herdrPlugin = true
        moveUserFolder = { error("not at startup") }

        assertEquals(emptyList(), migrate.replaceUserIntegrations())

        assertFalse(fixture.hooks.hasLegacyHooks(fixture.userSettings))
        assertTrue(fixture.hooks.hasLegacyHooks(fixture.projectSettings))
        assertTrue(fixture.files.exists("${fixture.repository}/.shogunai.json"))
        assertTrue(fixture.files.exists("/home/dev/.shogunai"))
        assertEquals(false, fixture.herdrPlugin)
        assertEquals(null, fixture.launcher)
        assertEquals(emptyList(), trashed)
    }

    @Test
    fun `the machine's migration also renames the old file of every registered project`() = runTest {
        registered += listOf(fixture.repository, "/home/dev/projects/other-repo")
        fixture.create("/home/dev/.shogunai", "/home/dev/projects/other-repo/.shogunai.json")

        assertEquals(
            listOf(
                LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false),
                LegacyLeftover.RepositoryConfig("/home/dev/projects/other-repo/.shogunai.json"),
            ),
            migrate.leftoversOfMachine("/home/dev"),
        )
        val report = migrate.migrateMachine("/home/dev")

        assertEquals(emptyList(), report.remaining)
        assertEquals(listOf("/home/dev/projects/other-repo/.shogunai.json"), report.renamedFiles)
        assertTrue(fixture.files.exists("/home/dev/projects/other-repo/.taxilane.json"))
    }

    @Test
    fun `the machine's migration reaches the hooks of registered projects and the old file of known multirepos`() = runTest {
        registered += fixture.repository
        multirepoFolders += listOf("/home/dev/group", "/home/dev/clean-group")
        fixture.create("/home/dev/group/.shogunai-multirepo.json")
        fixture.legacyHooks(fixture.projectSettings)

        assertEquals(
            listOf(
                LegacyLeftover.Hooks(fixture.projectSettings, inRepository = true),
                LegacyLeftover.MultirepoDeclaration("/home/dev/group/.shogunai-multirepo.json"),
            ),
            migrate.leftoversOfMachine("/home/dev"),
        )
        val report = migrate.migrateMachine("/home/dev")

        assertEquals(emptyList(), report.remaining)
        assertEquals(emptyList(), report.failed)
        assertFalse(fixture.hooks.hasLegacyHooks(fixture.projectSettings))
        assertTrue(fixture.files.exists("/home/dev/group/.taxilane-multirepo.json"))
    }

    @Test
    fun `unreadable registries leave the machine's own leftovers and the report in place`() = runTest {
        registryFailure = IllegalStateException("projects.json is unreadable")
        fixture.create("/home/dev/.shogunai")

        assertEquals(
            listOf<LegacyLeftover>(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false)),
            migrate.leftoversOfMachine("/home/dev"),
        )
        assertEquals(emptyList(), migrate(fixture.workingDirectory).otherProjects)
    }

    @Test
    fun `an old folder next to the new one is kept while ShogunAi is running`() = runTest {
        fixture.create("/home/dev/.shogunai", "/home/dev/.taxilane")
        legacyAppRunning = true

        val report = migrate(fixture.workingDirectory)

        assertEquals("ShogunAi is running and still uses /home/dev/.shogunai. Quit ShogunAi and try again.", report.failed.single().reason)
        assertTrue(fixture.files.exists("/home/dev/.shogunai"))

        legacyAppRunning = false
        assertEquals(emptyList(), migrate(fixture.workingDirectory).remaining)
    }

    @Test
    fun `an old file that can't be read is left in place and reported`() = runTest {
        fixture.create("${fixture.repository}/.shogunai.json")
        fixture.files.unreadableTexts += "${fixture.repository}/.shogunai.json"

        val report = migrate(fixture.repository)

        assertEquals("Could not read ${fixture.repository}/.shogunai.json", report.failed.single().reason)
        assertTrue(fixture.files.exists("${fixture.repository}/.shogunai.json"))
    }

    @Test
    fun `nothing is replaced at startup on a clean machine`() = runTest {
        assertEquals(emptyList(), migrate.replaceUserIntegrations())
    }
}
