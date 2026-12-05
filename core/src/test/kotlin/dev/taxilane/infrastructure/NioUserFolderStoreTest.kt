package dev.taxilane.infrastructure

import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NioUserFolderStoreTest {

    private val home = createTempDirectory("user-folder-test")
    private val legacy = home.resolve(".shogunai")
    private val store = NioUserFolderStore()

    @Test
    fun `moves the folder with its files`() {
        Files.createDirectories(legacy)
        legacy.resolve("projects.json").writeText("{}")

        store.move(legacy.toString(), home.resolve(".taxilane").toString())

        assertFalse(store.exists(legacy.toString()))
        assertEquals("{}", home.resolve(".taxilane/projects.json").readText())
    }

    @Test
    fun `a lock file nobody holds isn't locked, and a missing one isn't created`() {
        Files.createDirectories(legacy)
        val lock = legacy.resolve("app.lock")

        assertFalse(store.isLocked(lock.toString()))
        assertFalse(lock.exists())
        lock.writeText("")
        assertFalse(store.isLocked(lock.toString()))
    }

    @Test
    fun `a lock held by a running app is locked`() {
        Files.createDirectories(legacy)
        val lock = legacy.resolve("app.lock")
        val running = FileAppInstanceLock(lock)
        running.acquire()

        assertTrue(store.isLocked(lock.toString()))
        running.release()
    }
}
