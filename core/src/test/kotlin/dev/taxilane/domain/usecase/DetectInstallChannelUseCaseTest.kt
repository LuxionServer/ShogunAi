package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DetectInstallChannelUseCaseTest {

    private fun detect(
        os: HostOs,
        appLocation: String = "/somewhere",
        existing: Set<String> = emptySet(),
        executor: FakeShellCommandExecutor = FakeShellCommandExecutor(),
    ) = DetectInstallChannelUseCase(os, appLocation, { it in existing }, executor)

    @Test
    fun `Homebrew on Apple Silicon and on Intel`() = runTest {
        assertEquals(InstallChannel.HOMEBREW, detect(HostOs.MACOS, existing = setOf("/opt/homebrew/Caskroom/taxilane"))())
        assertEquals(InstallChannel.HOMEBREW, detect(HostOs.MACOS, existing = setOf("/usr/local/Caskroom/taxilane"))())
    }

    @Test
    fun `a dmg install when there is no cask`() = runTest {
        assertEquals(InstallChannel.DMG, detect(HostOs.MACOS)())
    }

    @Test
    fun `Scoop by the app location`() = runTest {
        val executor = FakeShellCommandExecutor()

        val channel = detect(HostOs.WINDOWS, "C:\\Users\\someone\\scoop\\apps\\taxilane\\current\\runtime", executor = executor)()

        assertEquals(InstallChannel.SCOOP, channel)
        assertEquals(emptyList(), executor.executedCommands)
    }

    @Test
    fun `winget when it lists the app`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "Taxilane CiroFeliu.Taxilane 1.2.0") }

        assertEquals(InstallChannel.WINGET, detect(HostOs.WINDOWS, executor = executor)())
        assertEquals(listOf("winget", "list", "--id", "CiroFeliu.Taxilane", "--exact"), executor.executedCommands.single())
    }

    @Test
    fun `an msi install when winget doesn't list the app`() = runTest {
        val notListed = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it) }
        val noMatch = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "No installed package found") }

        assertEquals(InstallChannel.MSI, detect(HostOs.WINDOWS, executor = notListed)())
        assertEquals(InstallChannel.MSI, detect(HostOs.WINDOWS, executor = noMatch)())
    }

    @Test
    fun `an msi install when winget isn't available`() = runTest {
        val executor = FakeShellCommandExecutor { throw CommandExecutionException(it, RuntimeException("not found")) }

        assertEquals(InstallChannel.MSI, detect(HostOs.WINDOWS, executor = executor)())
    }

    @Test
    fun `a deb install under opt and anything else on Linux`() = runTest {
        assertEquals(InstallChannel.DEB, detect(HostOs.LINUX, "/opt/taxilane/lib/runtime")())
        assertEquals(InstallChannel.UNKNOWN, detect(HostOs.LINUX, "/home/someone/taxilane")())
    }

    @Test
    fun `the ShogunAi cask is a legacy Homebrew install`() = runTest {
        assertEquals(InstallChannel.LEGACY_HOMEBREW, detect(HostOs.MACOS, existing = setOf("/opt/homebrew/Caskroom/shogunai"))())
        assertEquals(
            InstallChannel.HOMEBREW,
            detect(HostOs.MACOS, existing = setOf("/opt/homebrew/Caskroom/shogunai", "/opt/homebrew/Caskroom/taxilane"))(),
        )
    }

    @Test
    fun `the ShogunAi Scoop folder is a legacy Scoop install`() = runTest {
        val channel = detect(HostOs.WINDOWS, "C:\\Users\\someone\\scoop\\apps\\shogunai\\current\\runtime")()

        assertEquals(InstallChannel.LEGACY_SCOOP, channel)
    }

    @Test
    fun `winget listing only the ShogunAi id is a legacy winget install`() = runTest {
        val executor = FakeShellCommandExecutor { command ->
            if ("CiroFeliu.ShogunAi" in command) FakeShellCommandExecutor.success(command, "ShogunAi CiroFeliu.ShogunAi 0.14.0")
            else FakeShellCommandExecutor.success(command, "No installed package found")
        }

        assertEquals(InstallChannel.LEGACY_WINGET, detect(HostOs.WINDOWS, executor = executor)())
        assertEquals(listOf("winget", "list", "--id", "CiroFeliu.ShogunAi", "--exact"), executor.executedCommands.last())
    }
}
