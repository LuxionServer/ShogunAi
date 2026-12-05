package dev.taxilane.engine

import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeUserFolderStore
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.DetectInstallChannelUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyLeftoversTest {

    @Test
    fun `the migration is wired to the machine's hooks, Herdr, launcher, user folder, Trash and projects`() = runTest {
        val files = FakeFileManager(listOf("/home/dev/.shogunai", "/home/dev/projects/other-repo/.shogunai.json"))
        files.writeText("/home/dev/.claude/settings.json", """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"shogun hook stop"}]}]}}""")
        val herdr = FakeHerdrClient(plugins = listOf(HerdrPlugin("shogunai.worktrees", enabled = true, sourceKind = "github", root = "/home/dev/plugins")))
        val launcherFiles = FakeLauncherFiles().apply { links["/home/dev/.local/bin/shogun"] = "/opt/shogunai/bin/ShogunAi" }
        val tool = CommandLineTool(HostOs.LINUX, "/opt/taxilane/bin/Taxilane", "/home/dev", { emptyList() }, emptyList(), { null }, launcherFiles, FakeUserPath())
        val folders = FakeUserFolderStore(mutableSetOf("/home/dev/.shogunai"))
        val trashed = mutableListOf<String>()
        val projects = FakeProjectRepository(listOf(Project("1", "other-repo", ProjectConfig("/home/dev/projects/other-repo", "/home/dev/worktrees", emptyList()))))
        val leftovers = LegacyLeftovers(
            fakeEnginePorts(fileManager = files, herdr = herdr, projectRepository = projects).copy(hostOs = HostOs.LINUX),
            claudeConfigDirectory = null,
            applicationFolders = emptyList(),
            commandLineTool = tool,
            installChannel = DetectInstallChannelUseCase(HostOs.LINUX, "/opt/taxilane/lib/runtime", { false }, FakeShellCommandExecutor()),
            userFolderStore = folders,
            moveToTrash = { trashed += it },
        )

        assertEquals("/home/dev/.claude/settings.json", leftovers.userSettings)
        assertEquals(4, leftovers.detect.full("/tmp").size)

        val report = leftovers.migrate("/tmp")

        assertEquals(emptyList(), report.failed)
        assertEquals(listOf("/home/dev/.shogunai" to "/home/dev/.taxilane"), folders.moves)
        assertEquals(listOf(HerdrPlugin.TAXILANE_PLUGIN_ID), herdr.installedPlugins.map { it.id })
        assertEquals("/opt/taxilane/bin/Taxilane", launcherFiles.links["/home/dev/.local/bin/taxilane"])
        assertEquals(listOf("/home/dev/projects/other-repo"), report.otherProjects)
        assertEquals(listOf<LegacyLeftover>(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false)), report.remaining)
        assertEquals(emptyList(), trashed)
    }
}
