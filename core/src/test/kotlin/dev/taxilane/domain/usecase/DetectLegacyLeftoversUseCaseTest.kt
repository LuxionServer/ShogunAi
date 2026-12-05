package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DetectLegacyLeftoversUseCaseTest {

    @Test
    fun `the quick check finds what a command run in the repository would trip on`() {
        val fixture = LegacyLeftoversFixture().apply { everything() }

        assertEquals(
            listOf(
                LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = true),
                LegacyLeftover.RepositoryConfig("/home/dev/projects/main-repo/.shogunai.json"),
                LegacyLeftover.MultirepoDeclaration("/home/dev/projects/.shogunai-multirepo.json"),
                LegacyLeftover.Hooks("/home/dev/.claude/settings.json", inRepository = false),
                LegacyLeftover.Hooks("/home/dev/projects/main-repo/.claude/settings.json", inRepository = true),
                LegacyLeftover.InitScript(fixture.iosInitScript),
                LegacyLeftover.InitScript(fixture.headlessInitScript),
                LegacyLeftover.Launcher("/usr/local/bin/shogun"),
            ),
            fixture.detect.quick(fixture.workingDirectory),
        )
    }

    @Test
    fun `the full check adds the Herdr plugin, the old Mac app and the old package`() = runTest {
        val fixture = LegacyLeftoversFixture().apply { everything() }

        val full = fixture.detect.full(fixture.workingDirectory)

        assertEquals(fixture.detect.quick(fixture.workingDirectory), full.take(8))
        assertEquals(
            listOf(
                LegacyLeftover.HerdrPlugin,
                LegacyLeftover.MacApp("/Applications/ShogunAi.app"),
                LegacyLeftover.Package(InstallChannel.LEGACY_HOMEBREW, "brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai"),
            ),
            full.drop(8),
        )
    }

    @Test
    fun `a clean machine has no leftovers`() = runTest {
        val fixture = LegacyLeftoversFixture()

        assertEquals(emptyList(), fixture.detect.full(fixture.workingDirectory))
        assertEquals(emptyList(), fixture.detect.quick("/"))
    }

    @Test
    fun `a lone legacy folder outside a repository is to be moved, and only macOS has an old app`() = runTest {
        val fixture = LegacyLeftoversFixture(HostOs.LINUX)
        fixture.create("/home/dev/.shogunai", "/Applications/ShogunAi.app")

        assertEquals(listOf(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false)), fixture.detect.full("/tmp/elsewhere"))
    }

    @Test
    fun `the old app in the user's Applications folder counts too`() = runTest {
        val fixture = LegacyLeftoversFixture()
        fixture.create("/home/dev/Applications/ShogunAi.app")

        assertEquals(listOf(LegacyLeftover.MacApp("/home/dev/Applications/ShogunAi.app")), fixture.detect.full(fixture.workingDirectory))
    }
}
