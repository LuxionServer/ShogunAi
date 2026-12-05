package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeUserFolderStore
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MigrateUserFolderUseCaseTest {

    private val home = "/home/dev"
    private val folder = "/home/dev/.taxilane"
    private val legacy = "/home/dev/.shogunai"

    @Test
    fun `nothing happens when the Taxilane folder exists`() {
        val store = FakeUserFolderStore(mutableSetOf(folder, legacy))

        assertEquals(UserFolderMigration.NothingToMove, MigrateUserFolderUseCase(home, store)().getOrThrow())
        assertEquals(emptyList(), store.moves)
    }

    @Test
    fun `nothing happens on a machine that never had ShogunAi`() {
        val store = FakeUserFolderStore()

        assertEquals(UserFolderMigration.NothingToMove, MigrateUserFolderUseCase(home, store)().getOrThrow())
    }

    @Test
    fun `the ShogunAi folder is moved when it's the only one`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy))

        assertEquals(UserFolderMigration.Moved(legacy, folder), MigrateUserFolderUseCase(home, store)().getOrThrow())
        assertEquals(listOf(legacy to folder), store.moves)
    }

    @Test
    fun `a running ShogunAi stops the move`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), lockedFiles = mutableSetOf("$legacy/app.lock"))

        val error = MigrateUserFolderUseCase(home, store)().exceptionOrNull()

        assertIs<UserFolderMigrationError.LegacyAppRunning>(error)
        assertEquals("ShogunAi is running and still uses $legacy. Quit ShogunAi and try again.", error.message)
        assertEquals(emptyList(), store.moves)
    }

    @Test
    fun `a failed move names both folders and the cause`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), failure = IOException("Permission denied"))

        val error = MigrateUserFolderUseCase(home, store)().exceptionOrNull()

        assertIs<UserFolderMigrationError.MoveFailed>(error)
        assertEquals("Could not move $legacy to $folder: Permission denied", error.message)
        assertTrue(legacy in store.folders)
    }

    @Test
    fun `a folder another process moved meanwhile is nothing to move`() {
        val lockedThenMoved = object : dev.taxilane.domain.io.UserFolderStore {
            var moved = false
            override fun exists(path: String) = if (moved) path == folder else path == legacy
            override fun isLocked(lockFile: String): Boolean {
                moved = true
                return true
            }
            override fun move(from: String, to: String) = error("not moved twice")
        }
        val lostTheRace = object : dev.taxilane.domain.io.UserFolderStore {
            var moved = false
            override fun exists(path: String) = if (moved) path == folder else path == legacy
            override fun isLocked(lockFile: String) = false
            override fun move(from: String, to: String) {
                moved = true
                throw IOException("No such file or directory")
            }
        }

        val copiedWhileRunning = object : dev.taxilane.domain.io.UserFolderStore {
            var copied = false
            override fun exists(path: String) = path == legacy || copied
            override fun isLocked(lockFile: String): Boolean {
                copied = true
                return true
            }
            override fun move(from: String, to: String) = error("not moved while running")
        }

        assertIs<UserFolderMigrationError.LegacyAppRunning>(MigrateUserFolderUseCase(home, copiedWhileRunning)().exceptionOrNull())
        assertEquals(UserFolderMigration.NothingToMove, MigrateUserFolderUseCase(home, lockedThenMoved)().getOrThrow())
        assertEquals(UserFolderMigration.NothingToMove, MigrateUserFolderUseCase(home, lostTheRace)().getOrThrow())
    }

    @Test
    fun `a failure without a message names its kind`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), failure = IOException())

        assertEquals("Could not move $legacy to $folder: IOException", MigrateUserFolderUseCase(home, store)().exceptionOrNull()?.message)
    }
}
