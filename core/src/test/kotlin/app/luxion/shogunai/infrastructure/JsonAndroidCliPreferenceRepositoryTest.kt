package app.luxion.shogunai.infrastructure

import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteIfExists
import kotlin.io.path.listDirectoryEntries
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JsonAndroidCliPreferenceRepositoryTest {

    private val tempDir = createTempDirectory("android-cli-preference-test")
    private val storagePath = tempDir.resolve("settings.json")

    @AfterTest
    fun tearDown() {
        tempDir.listDirectoryEntries().forEach { it.deleteIfExists() }
        tempDir.deleteIfExists()
    }

    @Test
    fun `metrics are off when the file doesn't exist`() {
        assertFalse(JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath)).metricsAllowed())
    }

    @Test
    fun `metrics are off when the file was written before the setting existed`() {
        Files.writeString(storagePath, """{ "themeMode": "DARK" }""")

        assertFalse(JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath)).metricsAllowed())
    }

    @Test
    fun `turning metrics on is read back by another reader and keeps unknown fields`() {
        Files.writeString(storagePath, """{ "futureField": "kept" }""")

        JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath)).saveMetricsAllowed(true)

        assertTrue(JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath)).metricsAllowed())
        assertTrue(Regex(""""futureField"\s*:\s*"kept"""").containsMatchIn(Files.readString(storagePath)))
    }

    @Test
    fun `turning metrics off again stores it`() {
        val repository = JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath))
        repository.saveMetricsAllowed(true)

        repository.saveMetricsAllowed(false)

        assertFalse(JsonAndroidCliPreferenceRepository(JsonSettingsFile(storagePath)).metricsAllowed())
    }
}
