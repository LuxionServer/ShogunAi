package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class AvdFoldersTest {

    private val root: Path = Files.createTempDirectory("avd-folders")
    private val home: Path = root.resolve("avd").createDirectories()
    private val worktree = "/home/dev/projects/main-repo-worktrees/TASK-123"
    private val locked = mutableListOf<File>()

    @AfterTest
    fun cleanUp() {
        locked.forEach { it.setReadable(true); it.setWritable(true); it.setExecutable(true) }
        root.toFile().deleteRecursively()
    }

    private fun folders(
        osName: String = "Linux",
        executor: FakeShellCommandExecutor = FakeShellCommandExecutor(),
        environment: Map<String, String> = mapOf("ANDROID_AVD_HOME" to home.toString()),
    ) = AvdFolders(executor, { environment[it] }, "/home/dev", osName)

    private fun baseAvd(name: String = "Pixel_8_API_35", ini: String? = null): Path {
        val data = home.resolve("$name.avd").createDirectories()
        data.resolve("config.ini").writeText("AvdId=$name\navd.ini.displayname=Pixel 8\nhw.lcd.density=420\n")
        data.resolve("userdata-qemu.img").writeText("signed-in session")
        data.resolve("hardware-qemu.ini.lock").createDirectories().resolve("pid").writeText("42")
        data.resolve("multiinstance.lock").writeText("")
        data.resolve("snapshots/default_boot").createDirectories().resolve("ram.bin").writeText("ram")
        home.resolve("$name.ini").writeText(ini ?: "avd.ini.encoding=UTF-8\npath=$data\npath.rel=avd/$name.avd\ntarget=android-35\n\n")
        return data
    }

    private fun lock(path: Path) {
        assumeTrue(path.fileSystem.supportedFileAttributeViews().contains("posix"))
        val file = path.toFile()
        locked += file
        file.setReadable(false)
        file.setWritable(false)
        file.setExecutable(false)
    }

    @Test
    fun `the AVD folder follows the emulator's variables and falls back to the home folder`() {
        assertEquals(Paths.get("/opt/avds"), folders(environment = mapOf("ANDROID_AVD_HOME" to "/opt/avds", "ANDROID_EMULATOR_HOME" to "/opt/emu")).home)
        assertEquals(Paths.get("/opt/emu/avd"), folders(environment = mapOf("ANDROID_AVD_HOME" to " ", "ANDROID_EMULATOR_HOME" to "/opt/emu")).home)
        assertEquals(Paths.get("/opt/user/avd"), folders(environment = mapOf("ANDROID_USER_HOME" to "/opt/user")).home)
        assertEquals(Paths.get("/home/dev/.android/avd"), folders(environment = emptyMap()).home)
    }

    @Test
    fun `worktree keys keep the folder name and tell apart worktrees with the same name`() {
        val key = AvdFolders.worktreeKey(worktree)

        assertTrue(Regex("TASK-123_[0-9a-f]{8}").matches(key), key)
        assertEquals(key, AvdFolders.worktreeKey("$worktree/"))
        assertNotEquals(key, AvdFolders.worktreeKey("/home/dev/projects/api-worktrees/TASK-123"))
        assertTrue(AvdFolders.worktreeKey("C:\\projects\\fix login (v2)").startsWith("fix_login__v2__"))
        assertEquals(40 + 9, AvdFolders.worktreeKey("/projects/" + "a".repeat(60)).length)
        assertTrue(AvdFolders.isWorktreeAvd(folders().cloneName("Pixel_8_API_35", worktree)))
        assertFalse(AvdFolders.isWorktreeAvd("Pixel_8_API_35"))
    }

    @Test
    fun `cloning copies the AVD's files without its locks and points the copy at itself`() = runTest {
        val base = baseAvd()

        val name = folders().clone("Pixel_8_API_35", worktree)

        assertEquals("Pixel_8_API_35__taxilane_${AvdFolders.worktreeKey(worktree)}", name)
        val copy = home.resolve("$name.avd")
        assertEquals("signed-in session", copy.resolve("userdata-qemu.img").readText())
        assertEquals("ram", copy.resolve("snapshots/default_boot/ram.bin").readText())
        assertFalse(copy.resolve("hardware-qemu.ini.lock").exists())
        assertFalse(copy.resolve("multiinstance.lock").exists())
        assertEquals("AvdId=$name\navd.ini.displayname=$name\nhw.lcd.density=420\n", copy.resolve("config.ini").readText())
        assertEquals(
            "avd.ini.encoding=UTF-8\ntarget=android-35\npath=$copy\npath.rel=avd/$name.avd\n",
            home.resolve("$name.ini").readText(),
        )
        assertTrue(base.resolve("multiinstance.lock").exists())
        assertEquals("AvdId=Pixel_8_API_35\navd.ini.displayname=Pixel 8\nhw.lcd.density=420\n", base.resolve("config.ini").readText())
    }

    @Test
    fun `an existing clone is reused as it is`() = runTest {
        baseAvd()
        val executor = FakeShellCommandExecutor()
        val name = folders().clone("Pixel_8_API_35", worktree)
        home.resolve("$name.avd/userdata-qemu.img").writeText("the worktree's own data")

        assertEquals(name, folders(osName = "Mac OS X", executor = executor).clone("Pixel_8_API_35", worktree))

        assertEquals("the worktree's own data", home.resolve("$name.avd/userdata-qemu.img").readText())
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `an AVD whose ini names no folder is read from its default folder and may lack a config`() = runTest {
        val data = baseAvd(ini = "path=\ntarget=android-35\n")
        Files.delete(data.resolve("config.ini"))
        baseAvd("Tablet_API_35", ini = "target=android-35\n")

        val name = folders().clone("Pixel_8_API_35", worktree)
        val tablet = folders().clone("Tablet_API_35", worktree)

        assertEquals("signed-in session", home.resolve("$name.avd/userdata-qemu.img").readText())
        assertFalse(home.resolve("$name.avd/config.ini").exists())
        assertEquals("signed-in session", home.resolve("$tablet.avd/userdata-qemu.img").readText())
    }

    @Test
    fun `an interrupted clone is replaced`() = runTest {
        baseAvd()
        val name = folders().cloneName("Pixel_8_API_35", worktree)
        home.resolve("$name.avd/leftover").createDirectories().resolve("half.img").writeText("half")

        folders().clone("Pixel_8_API_35", worktree)

        assertFalse(home.resolve("$name.avd/leftover").exists())
        assertTrue(home.resolve("$name.avd/userdata-qemu.img").exists())
    }

    @Test
    fun `cloning an AVD whose files are missing fails naming them`() = runTest {
        val missingIni = assertFailsWith<AvdFailure> { folders().clone("Pixel_8_API_35", worktree) }
        assertEquals(AvdProblem.FolderMissing("Pixel_8_API_35", home.resolve("Pixel_8_API_35.ini").toString()), missingIni.problem)

        home.resolve("Pixel_8_API_35.ini").writeText("path=/opt/avds/gone.avd\n")
        val missingFolder = assertFailsWith<AvdFailure> { folders().clone("Pixel_8_API_35", worktree) }
        assertEquals(AvdProblem.FolderMissing("Pixel_8_API_35", Paths.get("/opt/avds/gone.avd").toString()), missingFolder.problem)
    }

    @Test
    fun `on macOS the files are cloned with cp`() = runTest {
        val base = baseAvd()
        val executor = FakeShellCommandExecutor { command ->
            File(command[3]).copyRecursively(File(command[4]))
            FakeShellCommandExecutor.success(command)
        }

        val name = folders(osName = "Mac OS X", executor = executor).clone("Pixel_8_API_35", worktree)

        assertEquals(listOf(listOf("cp", "-c", "-R", base.toString(), home.resolve("$name.avd").toString())), executor.executedCommands)
        assertTrue(home.resolve("$name.ini").exists())
        assertFalse(home.resolve("$name.avd/multiinstance.lock").exists())
    }

    @Test
    fun `a failed cp leaves no partial clone`() = runTest {
        baseAvd()
        val name = folders().cloneName("Pixel_8_API_35", worktree)
        val failing = FakeShellCommandExecutor { command ->
            home.resolve("$name.avd").createDirectories().resolve("half.img").writeText("half")
            FakeShellCommandExecutor.failure(command, stderr = "No space left on device\n")
        }

        val error = assertFailsWith<AvdFailure> { folders(osName = "Mac OS X", executor = failing).clone("Pixel_8_API_35", worktree) }

        assertEquals(AvdProblem.CloneFailed("Pixel_8_API_35", "No space left on device"), error.problem)
        assertFalse(home.resolve("$name.avd").exists())
        assertFalse(home.resolve("$name.ini").exists())
    }

    @Test
    fun `a cp that doesn't finish fails the clone`() = runTest {
        baseAvd()
        val hanging = FakeShellCommandExecutor { command -> throw CommandExecutionException.TimedOut(command, 1.seconds) }

        val error = assertFailsWith<AvdFailure> { folders(osName = "Mac OS X", executor = hanging).clone("Pixel_8_API_35", worktree) }

        assertIs<AvdProblem.CloneFailed>(error.problem)
        assertTrue("did not finish" in error.message)
    }

    @Test
    fun `a copy that can't read the AVD's files leaves no partial clone`() = runTest {
        val base = baseAvd()
        lock(base.resolve("snapshots"))
        val name = folders().cloneName("Pixel_8_API_35", worktree)

        val error = assertFailsWith<AvdFailure> { folders().clone("Pixel_8_API_35", worktree) }

        assertIs<AvdProblem.CloneFailed>(error.problem)
        assertFalse(home.resolve("$name.avd").exists())
        assertFalse(home.resolve("$name.ini").exists())
    }

    @Test
    fun `lists only the AVDs of one worktree`() = runTest {
        baseAvd()
        baseAvd("Tablet_API_35")
        val avds = folders()
        val pixel = avds.clone("Pixel_8_API_35", worktree)
        val tablet = avds.clone("Tablet_API_35", worktree)
        avds.clone("Pixel_8_API_35", "/home/dev/projects/main-repo-worktrees/TASK-456")
        home.resolve("notes.txt").writeText("")

        assertEquals(listOf(pixel, tablet), avds.worktreeAvds(worktree))
        assertEquals(emptyList(), folders(environment = mapOf("ANDROID_AVD_HOME" to root.resolve("missing").toString())).worktreeAvds(worktree))
    }

    @Test
    fun `deleting removes the clone's folder and ini and nothing else`() = runTest {
        baseAvd()
        val avds = folders()
        val name = avds.clone("Pixel_8_API_35", worktree)

        avds.delete(name)

        assertFalse(home.resolve("$name.avd").exists())
        assertFalse(home.resolve("$name.ini").exists())
        assertTrue(home.resolve("Pixel_8_API_35.avd/userdata-qemu.img").exists())
        assertEquals(emptyList(), avds.worktreeAvds(worktree))
    }

    @Test
    fun `refuses to delete an AVD that wasn't made for a worktree`() {
        baseAvd()

        val error = assertFailsWith<AvdFailure> { folders().delete("Pixel_8_API_35") }

        assertIs<AvdProblem.DeleteFailed>(error.problem)
        assertTrue(home.resolve("Pixel_8_API_35.ini").exists())
    }

    @Test
    fun `a clone that can't be deleted fails naming it`() = runTest {
        baseAvd()
        val avds = folders()
        val name = avds.clone("Pixel_8_API_35", worktree)
        lock(home.resolve("$name.avd/snapshots"))

        val error = assertFailsWith<AvdFailure> { avds.delete(name) }

        assertEquals(name, assertIs<AvdProblem.DeleteFailed>(error.problem).avd)
    }
}
