package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.model.HostFolders
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel

internal class LegacyLeftoversFixture(os: HostOs = HostOs.MACOS) {
    val repository = "/home/dev/projects/main-repo"
    val workingDirectory = "$repository/app"
    val userSettings = "/home/dev/.claude/settings.json"
    val projectSettings = "$repository/.claude/settings.json"
    val iosInitScript = "/home/dev/.gradle/init.d/shogunai-ios-simulator.init.gradle.kts"
    val headlessInitScript = "/home/dev/.taxilane/headless/shogunai-headless.init.gradle.kts"
    val files = FakeFileManager(listOf("$repository/.git"))
    val hooks = ClaudeCodeHooks(files)
    var launcher: String? = null
    var herdrPlugin = false
    var channel = InstallChannel.HOMEBREW
    val locations = LegacyLocations("/home/dev", "/home/dev/.gradle", userSettings, HostFolders.applications(os, "/home/dev"))

    val detect = DetectLegacyLeftoversUseCase(locations, files, hooks, { launcher }, { herdrPlugin }, { channel })

    fun create(vararg paths: String) = paths.forEach { files.writeText(it, "") }

    fun legacyHooks(path: String) =
        files.writeText(path, """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"shogun hook stop"}]}]}}""")

    fun everything() {
        create("/home/dev/.shogunai", "/home/dev/.taxilane", "$repository/.shogunai.json", "/home/dev/projects/.shogunai-multirepo.json")
        create(iosInitScript, headlessInitScript, "/Applications/ShogunAi.app")
        legacyHooks(userSettings)
        legacyHooks(projectSettings)
        launcher = "/usr/local/bin/shogun"
        herdrPlugin = true
        channel = InstallChannel.LEGACY_HOMEBREW
    }
}
