package dev.taxilane.infrastructure

import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NioTrashTest {

    private val home = Files.createTempDirectory("trash-home")

    @AfterTest
    fun cleanUp() {
        home.toFile().deleteRecursively()
    }

    @Test
    fun `an app is moved into the Trash, next to an earlier one with the same name`() {
        val applications = home.resolve("Applications").createDirectories()
        val trash = NioTrash(home.toString()) { 42 }

        applications.resolve("ShogunAi.app").createDirectories().resolve("first").writeText("1")
        trash.move(applications.resolve("ShogunAi.app").toString())
        applications.resolve("ShogunAi.app").createDirectories().resolve("second").writeText("2")
        trash.move(applications.resolve("ShogunAi.app").toString())

        assertFalse(applications.resolve("ShogunAi.app").exists())
        assertEquals("1", home.resolve(".Trash/ShogunAi.app/first").readText())
        assertTrue(home.resolve(".Trash/ShogunAi 42.app/second").exists())
    }
}
