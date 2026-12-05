package dev.taxilane.cli

import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeUserFolderStore
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.DetectInstallChannelUseCase
import dev.taxilane.engine.LegacyLeftovers
import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.engine.fakeEnginePorts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LegacyCliTest {

    private val repository = "/home/dev/projects/main-repo"
    private val files = FakeFileManager(listOf("$repository/.git"))
    private val out = StringBuilder()
    private val err = StringBuilder()
    private var answer: String? = null
    private var herdr = FakeHerdrClient()

    private fun cli(invokedAs: String? = null, withLegacy: Boolean = true): TaxilaneCli {
        val ports = fakeEnginePorts(fileManager = files, herdr = herdr).copy(hostOs = HostOs.LINUX)
        val leftovers = LegacyLeftovers(
            ports,
            claudeConfigDirectory = null,
            applicationFolders = emptyList(),
            commandLineTool = CommandLineTool(HostOs.LINUX, null, "/home/dev", { emptyList() }, emptyList(), { null }, FakeLauncherFiles(), FakeUserPath()),
            installChannel = DetectInstallChannelUseCase(HostOs.LINUX, "/opt/taxilane/lib/runtime", { false }, FakeShellCommandExecutor()),
            userFolderStore = FakeUserFolderStore(),
            moveToTrash = {},
        )
        return TaxilaneCli(
            engine = TaxilaneEngine(ports),
            workingDirectory = repository,
            out = out,
            err = err,
            readInput = { """{"session_id":"abc123","cwd":"$repository"}""" },
            environment = hostEnvironment(),
            legacy = LegacyCli(leftovers, repository, invokedAs, out, err) { answer }.takeIf { withLegacy },
        )
    }

    private fun legacyConfig() = files.writeText("$repository/.shogunai.json", """{"ports":["PORT"]}""")

    @Test
    fun `every command warns on standard error while a leftover remains and leaves standard output alone`() {
        legacyConfig()

        assertEquals(0, cli().run(listOf("version")))

        assertTrue(out.startsWith("taxilane "))
        assertEquals(
            "taxilane: ShogunAi leftovers found ($repository/.shogunai.json). Run 'taxilane migrate' before January 10, 2027, when the old names stop working.\n",
            err.toString(),
        )
    }

    @Test
    fun `a clean setup shows no notice`() {
        cli().run(listOf("version"))
        cli().run(listOf("hook", "session-start"))

        assertEquals("", err.toString())
        assertFalse("ShogunAi" in out)
    }

    @Test
    fun `check lists each leftover with what migrating does, and says when nothing is left`() {
        legacyConfig()

        assertEquals(1, cli().run(listOf("migrate", "--check")))
        assertEquals("ShogunAi leftovers:\n- $repository/.shogunai.json: renamed to .taxilane.json\n", out.toString())
        assertEquals("", err.toString())

        files.delete("$repository/.shogunai.json")
        out.clear()
        assertEquals(0, cli().run(listOf("migrate")))
        assertEquals("The migration from ShogunAi is complete: nothing is left.\n", out.toString())
    }

    @Test
    fun `JSON without --yes reports the plan and changes nothing`() {
        legacyConfig()

        assertEquals(1, cli().run(listOf("migrate", "--json")))

        assertTrue(out.startsWith("""{"complete":false,"applied":false,"leftovers":[{"kind":"repository-config""""))
        assertTrue(files.exists("$repository/.shogunai.json"))
        out.clear()
        files.delete("$repository/.shogunai.json")
        assertEquals(0, cli().run(listOf("migrate", "--check", "--json")))
        assertTrue(out.startsWith("""{"complete":true"""))
    }

    @Test
    fun `migrating with --yes renames the file and asks to commit it`() {
        legacyConfig()

        assertEquals(0, cli().run(listOf("migrate", "--yes")))

        assertTrue(files.exists("$repository/.taxilane.json"))
        assertFalse(files.exists("$repository/.shogunai.json"))
        assertTrue("Done: $repository/.shogunai.json: renamed to .taxilane.json\n" in out)
        assertTrue("Commit the renamed files: $repository/.shogunai.json.\n" in out)
        assertTrue(out.endsWith("The migration from ShogunAi is complete: nothing is left.\n"))
    }

    @Test
    fun `the user is asked first, and a no or a missing terminal changes nothing`() {
        legacyConfig()

        answer = "n"
        assertEquals(1, cli().run(listOf("migrate")))
        answer = null
        assertEquals(1, cli().run(listOf("migrate")))

        assertTrue(files.exists("$repository/.shogunai.json"))
        assertTrue(out.endsWith("Nothing was changed.\n"))
        assertEquals("Migrate these leftovers? [y/N] Migrate these leftovers? [y/N] \n", err.toString())

        answer = " Yes "
        assertEquals(0, cli().run(listOf("migrate")))
        assertTrue(files.exists("$repository/.taxilane.json"))
    }

    @Test
    fun `a failed step is reported with its error and the exit code is 1`() {
        val legacyPlugin = HerdrPlugin("shogunai.worktrees", enabled = true, sourceKind = "github", root = "/home/dev/plugins")
        herdr = FakeHerdrClient(
            plugins = listOf(legacyPlugin),
            pluginStepFailures = mapOf(HerdrPluginStep.Uninstall("shogunai.worktrees") to WorktreeError.HerdrNotInstalled),
        )

        assertEquals(1, cli().run(listOf("migrate", "--yes", "--json")))
        assertTrue(""""failed":[{"kind":"herdr-plugin","label":"the shogunai.worktrees Herdr plugin","action":"replaced by taxilane.worktrees","error":""" in out)
        assertTrue(""""applied":true""" in out)

        out.clear()
        assertEquals(1, cli().run(listOf("migrate", "--yes")))
        assertTrue("Failed: the shogunai.worktrees Herdr plugin: " in out)
        assertTrue("Left: the shogunai.worktrees Herdr plugin: replaced by taxilane.worktrees\n" in out)
    }

    @Test
    fun `session start asks the agent to have the setup migrated, also when called as shogun`() {
        legacyConfig()

        assertEquals(0, cli(invokedAs = "shogun").run(listOf("hook", "session-start")))

        assertTrue("Tell the user that this setup still has ShogunAi leftovers ($repository/.shogunai.json) and that they must run 'taxilane migrate' before January 10, 2027.\n" in out)
        assertTrue(out.endsWith("Tell the user that something (a hook, a script or an alias) still calls 'shogun', which stops working after January 10, 2027, and that they must run 'taxilane migrate' and change it to 'taxilane'.\n"))
    }

    @Test
    fun `a session start that fails adds no migration line`() {
        legacyConfig()

        val cli = TaxilaneCli(
            engine = TaxilaneEngine(fakeEnginePorts(fileManager = files)),
            workingDirectory = repository,
            out = out,
            err = err,
            readInput = { "not json" },
            environment = hostEnvironment(),
            legacy = LegacyCli(
                LegacyLeftovers(
                    fakeEnginePorts(fileManager = files),
                    null,
                    emptyList(),
                    CommandLineTool(HostOs.LINUX, null, "/home/dev", { emptyList() }, emptyList(), { null }, FakeLauncherFiles(), FakeUserPath()),
                    DetectInstallChannelUseCase(HostOs.LINUX, "", { false }, FakeShellCommandExecutor()),
                    FakeUserFolderStore(),
                    {},
                ),
                repository,
                "shogun",
                out,
                err,
            ) { null },
        )

        assertEquals(2, cli.run(listOf("hook", "session-start")))
        assertFalse("Tell the user" in out)
    }

    @Test
    fun `without the migration wired the command fails, and unknown options are usage errors`() {
        assertEquals(1, cli(withLegacy = false).run(listOf("migrate")))
        assertEquals(2, cli().run(listOf("migrate", "--force")))
        assertTrue("unknown argument '--force' for 'migrate'" in err)
        assertEquals(CliCommand.Migrate(check = true, yes = true), parseMigrate(listOf("--check", "-y")))
    }
}
