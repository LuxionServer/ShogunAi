package dev.taxilane

import dev.taxilane.domain.FakeUserFolderStore
import dev.taxilane.domain.usecase.MigrateUserFolderUseCase
import dev.taxilane.infrastructure.JsonLanguagePreferenceRepository
import dev.taxilane.infrastructure.JsonSettingsFile
import java.nio.file.Path
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartupTest {

    private val home = createTempDirectory("startup-test")
    private val folders = MigrateUserFolderUseCase(home.toString(), FakeUserFolderStore())
    private val legacy = folders.legacyFolder
    private val current = folders.folder
    private val reports = mutableListOf<String>()

    private fun languageAt(settings: Path) = JsonLanguagePreferenceRepository(JsonSettingsFile(settings)).load()

    @Test
    fun `the ShogunAi folder is moved before the window opens`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy))

        assertTrue(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(listOf(legacy to current), store.moves)
        assertEquals(emptyList(), reports)
    }

    @Test
    fun `a running ShogunAi is reported in English by default`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), lockedFiles = mutableSetOf("$legacy/app.lock"))

        assertFalse(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(listOf("ShogunAi is running and still uses $legacy. Quit ShogunAi and open Taxilane again."), reports)
    }

    @Test
    fun `the error follows the language chosen in ShogunAi`() {
        Files.createDirectories(home.resolve(".shogunai"))
        home.resolve(".shogunai/settings.json").writeText("""{ "language": "SPANISH" }""")
        val store = FakeUserFolderStore(mutableSetOf(legacy), failure = java.io.IOException("Permission denied"))

        assertFalse(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(
            listOf("Taxilane no ha podido mover $legacy a $current: Permission denied. Las dos carpetas se han quedado como estaban."),
            reports,
        )
    }
}
