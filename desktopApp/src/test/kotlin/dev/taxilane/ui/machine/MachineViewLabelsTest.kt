package dev.taxilane.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.model.EmulatorSettings
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.SimulatorSettings
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MachineViewLabelsTest {

    private fun project(emulator: EmulatorSettings = EmulatorSettings(), simulator: SimulatorSettings = SimulatorSettings()) = Project(
        id = "p",
        name = "Main repo",
        config = ProjectConfig(
            baseRepositoryPath = "/home/dev/projects/main-repo",
            worktreesRoot = "/home/dev/projects",
            secretFiles = emptyList(),
            emulator = emulator,
            simulator = simulator,
        ),
    )

    private val worktreePath = "/home/dev/projects/TASK-1"

    @Test
    fun `column labels are shown for the device views`() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { MachineColumnHeader() }
            }
        }

        onNodeWithText("DEVICE").assertIsDisplayed()
        onNodeWithText("WORKTREE").assertIsDisplayed()
        onNodeWithText("STATE").assertIsDisplayed()
    }

    @Test
    fun `a stopped emulator shows the project's AVD as data or automatic as a mode`() {
        val stopped = MachineEmulator("p", worktreePath, null)

        assertEquals(DeviceLabel("Pixel_8_API_35", null), emulatorDeviceLabel(stopped, project(EmulatorSettings(avd = "Pixel_8_API_35")), EnglishStrings))
        assertEquals(DeviceLabel(data = null, note = "Automatic"), emulatorDeviceLabel(stopped, project(), EnglishStrings))
    }

    @Test
    fun `a running emulator shows its serial`() {
        val running = MachineEmulator("p", worktreePath, WorktreeEmulator("emulator-5554", EmulatorState.RUNNING))

        assertEquals(DeviceLabel("emulator-5554", null), emulatorDeviceLabel(running, project(EmulatorSettings(avd = "Pixel_8_API_35")), EnglishStrings))
    }

    @Test
    fun `a missing simulator shows not created with the configured device type`() {
        val missing = MachineSimulator("p", worktreePath, null)

        assertEquals(DeviceLabel(data = "iPhone 16", note = "Not created"), simulatorDeviceLabel(missing, project(simulator = SimulatorSettings(device = "iPhone 16")), EnglishStrings))
        assertEquals(DeviceLabel(data = null, note = "Not created"), simulatorDeviceLabel(missing, project(), EnglishStrings))
    }

    @Test
    fun `an existing simulator shows its name`() {
        val existing = MachineSimulator("p", worktreePath, WorktreeSimulator("udid", "Taxilane · main-repo · TASK-1", SimulatorState.SHUTDOWN))

        assertEquals(DeviceLabel("Taxilane · main-repo · TASK-1", null), simulatorDeviceLabel(existing, project(), EnglishStrings))
    }
}
