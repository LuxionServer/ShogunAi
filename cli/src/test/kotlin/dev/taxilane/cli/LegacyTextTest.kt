package dev.taxilane.cli

import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationReport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegacyTextTest {

    @Test
    fun `every leftover kind has its label and action`() {
        val leftovers = listOf(
            LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false),
            LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = true),
            LegacyLeftover.MultirepoDeclaration("/home/dev/projects/.shogunai-multirepo.json"),
            LegacyLeftover.Hooks("/home/dev/.claude/settings.json", inRepository = false),
            LegacyLeftover.Hooks("/home/dev/projects/main-repo/.claude/settings.json", inRepository = true),
            LegacyLeftover.InitScript("/home/dev/.gradle/init.d/shogunai-ios-simulator.init.gradle.kts"),
            LegacyLeftover.Launcher("/usr/local/bin/shogun"),
            LegacyLeftover.HerdrPlugin,
            LegacyLeftover.MacApp("/Applications/ShogunAi.app"),
            LegacyLeftover.Package(InstallChannel.LEGACY_HOMEBREW, "brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai"),
            LegacyLeftover.Package(InstallChannel.LEGACY_SCOOP, "scoop uninstall shogunai; scoop install taxilane"),
            LegacyLeftover.Package(InstallChannel.LEGACY_WINGET, "winget install CiroFeliu.Taxilane"),
        )

        assertEquals(
            listOf(
                "ShogunAi leftovers:",
                "- /home/dev/.shogunai: moved to ~/.taxilane",
                "- /home/dev/.shogunai: deleted, because ~/.taxilane already exists",
                "- /home/dev/projects/.shogunai-multirepo.json: renamed to .taxilane-multirepo.json",
                "- ShogunAi hooks in /home/dev/.claude/settings.json: replaced by taxilane hook commands",
                "- ShogunAi hooks in /home/dev/projects/main-repo/.claude/settings.json: replaced by taxilane hook commands",
                "- /home/dev/.gradle/init.d/shogunai-ios-simulator.init.gradle.kts: replaced by its Taxilane name",
                "- the shogun command at /usr/local/bin/shogun: replaced by taxilane and the transition shogun command",
                "- the shogunai.worktrees Herdr plugin: replaced by taxilane.worktrees",
                "- /Applications/ShogunAi.app: moved to the Trash",
                "- the installation from the shogunai Homebrew cask: run it yourself: brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai",
                "- the installation from Scoop's shogunai manifest: run it yourself: scoop uninstall shogunai; scoop install taxilane",
                "- the installation from winget's CiroFeliu.ShogunAi: run it yourself: winget install CiroFeliu.Taxilane",
            ),
            LegacyText.plan(leftovers),
        )
        val kinds = LegacyText.json(leftovers, null)["leftovers"].toString()
        listOf("user-folder", "multirepo-declaration", "user-hooks", "repository-hooks", "init-script", "launcher", "herdr-plugin", "mac-app", "package")
            .forEach { assertTrue("\"$it\"" in kinds, it) }
    }

    @Test
    fun `the report names the other projects still to migrate`() {
        val left = LegacyLeftover.MacApp("/Applications/ShogunAi.app")
        val report = LegacyMigrationReport(emptyList(), emptyList(), listOf(left), listOf("/home/dev/projects/other-repo"))

        assertEquals(
            listOf(
                "Left: /Applications/ShogunAi.app: moved to the Trash",
                "Run 'taxilane migrate' in these projects too: /home/dev/projects/other-repo.",
            ),
            LegacyText.report(report),
        )
    }

    @Test
    fun `a failure with nothing left doesn't call the migration complete`() {
        val failure = dev.taxilane.domain.model.LegacyMigrationFailure(LegacyLeftover.HerdrPlugin, "denied")
        val report = LegacyMigrationReport(emptyList(), listOf(failure), emptyList(), emptyList())

        assertEquals(listOf("Failed: the shogunai.worktrees Herdr plugin: denied"), LegacyText.report(report))
    }
}
