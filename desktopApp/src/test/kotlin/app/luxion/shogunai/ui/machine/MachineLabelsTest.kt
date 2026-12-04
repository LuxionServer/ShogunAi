package app.luxion.shogunai.ui.machine

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DesktopMac
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Storage
import app.luxion.shogunai.domain.model.EmulatorSettings
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.GradleProvider
import app.luxion.shogunai.domain.model.SimulatorSettings
import app.luxion.shogunai.domain.model.SimulatorState
import app.luxion.shogunai.domain.model.WorktreeEmulator
import app.luxion.shogunai.domain.model.WorktreeSimulator
import app.luxion.shogunai.domain.usecase.ProjectOwner
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.machine.MachineFake.Companion.project
import app.luxion.shogunai.ui.worktree.formatSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MachineLabelsTest {

    private val strings = EnglishStrings
    private val path = "/home/dev/projects/main-repo-TASK-1"

    private fun withEmulator(avd: String?) = project("p").let { it.copy(config = it.config.copy(emulator = EmulatorSettings(avd = avd))) }

    private fun withSimulator(device: String?) = project("p").let { it.copy(config = it.config.copy(simulator = SimulatorSettings(device = device))) }

    @Test
    fun `an emulator is named by its serial, its configured avd or as automatic`() {
        val stopped = MachineEmulator("p", path, null)

        assertEquals(DeviceLabel("emulator-5554", null), emulatorDeviceLabel(MachineEmulator("p", path, WorktreeEmulator("emulator-5554", EmulatorState.RUNNING)), null, strings))
        assertEquals(DeviceLabel("Pixel", null), emulatorDeviceLabel(stopped, withEmulator("Pixel"), strings))
        assertEquals(DeviceLabel(null, strings.automaticAvd), emulatorDeviceLabel(stopped, withEmulator(" "), strings))
        assertEquals(DeviceLabel(null, strings.automaticAvd), emulatorDeviceLabel(stopped, withEmulator(null), strings))
        assertEquals(DeviceLabel(null, strings.automaticAvd), emulatorDeviceLabel(stopped, null, strings))
    }

    @Test
    fun `a simulator is named by its device, its configured device or not at all`() {
        val missing = MachineSimulator("p", path, null)

        assertEquals(DeviceLabel("iPhone", null), simulatorDeviceLabel(MachineSimulator("p", path, WorktreeSimulator("u1", "iPhone", SimulatorState.BOOTED)), null, strings))
        assertEquals(DeviceLabel("iPhone 16", strings.simulatorNotCreated), simulatorDeviceLabel(missing, withSimulator("iPhone 16"), strings))
        assertEquals(DeviceLabel(null, strings.simulatorNotCreated), simulatorDeviceLabel(missing, withSimulator(""), strings))
        assertEquals(DeviceLabel(null, strings.simulatorNotCreated), simulatorDeviceLabel(missing, null, strings))
    }

    @Test
    fun `every resource has a title and an icon`() {
        assertEquals(
            listOf(
                strings.gradleDaemonsTitle, strings.androidEmulatorsTitle, strings.iosSimulatorsTitle, strings.xcodeDerivedDataTitle,
                strings.mavenDaemonsTitle, strings.composeProjectsTitle, strings.desktopTurnTitle, strings.physicalDevicesTitle,
            ),
            MachineResource.entries.map { it.title(strings) },
        )
        assertEquals(
            listOf(
                Icons.Default.Memory, Icons.Default.PhoneAndroid, Icons.Default.PhoneIphone, Icons.Default.Storage,
                Icons.Default.Memory, Icons.Default.Dns, Icons.Default.DesktopMac, Icons.Default.Devices,
            ),
            MachineResource.entries.map { it.icon },
        )
    }

    @Test
    fun `daemon summaries show their pool when they have one and memory`() {
        assertEquals("2 · ${formatSize(0)}", MachineSummary(2).text(MachineResource.GRADLE_DAEMONS, strings))
        assertEquals("1 of 4 · ${formatSize(10)}", MachineSummary(2, bytes = 10, poolInUse = 1, poolLimit = 4).text(MachineResource.GRADLE_DAEMONS, strings))
        assertEquals("3 · ${formatSize(0)}", MachineSummary(3, poolInUse = 1).text(MachineResource.MAVEN_DAEMONS, strings))
        assertEquals("3 · ${formatSize(5)}", MachineSummary(3, bytes = 5).text(MachineResource.MAVEN_DAEMONS, strings))
    }

    @Test
    fun `device and project summaries say what runs`() {
        assertEquals("1 running · 1 of 2", MachineSummary(1, poolInUse = 1, poolLimit = 2).text(MachineResource.ANDROID_EMULATORS, strings))
        assertEquals(strings.bootedCount(2), MachineSummary(2).text(MachineResource.IOS_SIMULATORS, strings))
        assertEquals(strings.composeProjectsSummary(1), MachineSummary(1).text(MachineResource.COMPOSE_PROJECTS, strings))
        assertEquals(strings.desktopTurnFree, MachineSummary(0).text(MachineResource.DESKTOP_TURN, strings))
        assertEquals(strings.desktopTurnSummary("agent", 0), MachineSummary(0, holder = "agent").text(MachineResource.DESKTOP_TURN, strings))
        assertEquals(strings.desktopTurnSummary(null, 2), MachineSummary(2).text(MachineResource.DESKTOP_TURN, strings))
        assertEquals(strings.physicalDevicesSummary(2, 1), MachineSummary(2, held = 1).text(MachineResource.PHYSICAL_DEVICES, strings))
    }

    @Test
    fun `derived data summaries say when they are calculating and their quota`() {
        val derived = MachineResource.XCODE_DERIVED_DATA

        assertEquals("3 · ${strings.calculating}", MachineSummary(3, calculating = true).text(derived, strings))
        assertEquals(strings.derivedDataQuotaUsage(formatSize(0), formatSize(100), true), MachineSummary(3, quotaBytes = 100, quotaAutomatic = true).text(derived, strings))
        assertEquals(strings.derivedDataQuotaUsage(formatSize(50), formatSize(100), false), MachineSummary(3, bytes = 50, quotaBytes = 100).text(derived, strings))
        assertEquals(formatSize(0), MachineSummary(3).text(derived, strings))
        assertEquals(formatSize(70), MachineSummary(3, bytes = 70).text(derived, strings))
    }

    @Test
    fun `memory settings are written with their unit`() {
        assertEquals("4 GB", formatMemorySetting("4g"))
        assertEquals("512 MB", formatMemorySetting("512M"))
        assertEquals("900 KB", formatMemorySetting("900k"))
    }

    @Test
    fun `gradle settings are described only when there are some`() {
        assertNull(GradleProvider().settingsText(strings))
        assertEquals(
            strings.gradleWorktreeSettings("2 GB", 10, "1 GB"),
            GradleProvider(daemonMaxHeap = "2g", idleTimeoutMinutes = 10, kotlinDaemonMaxHeap = "1g").settingsText(strings),
        )
        assertEquals(strings.gradleWorktreeSettings(null, 10, null), GradleProvider(idleTimeoutMinutes = 10).settingsText(strings))
    }

    @Test
    fun `owners are labelled by project and worktree, or by where they are`() {
        assertEquals("Main repo · main-repo-TASK-1", ProjectOwner.Owned("p", path).label(strings) { "Main repo" })
        assertEquals(strings.daemonOwnerRemoved, ProjectOwner.RemovedWorktree.label(strings) { it })
        assertEquals(strings.ownerOutsideProjects, ProjectOwner.Outside.label(strings) { it })
        assertEquals(strings.ownerLoading, ProjectOwner.Loading.label(strings) { it })
    }
}
