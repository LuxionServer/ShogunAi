package app.luxion.shogunai.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.FakeAndroidCli
import app.luxion.shogunai.domain.FakeAndroidCliPreferences
import app.luxion.shogunai.domain.FakeToolDetector
import app.luxion.shogunai.domain.FakeToolPreferenceRepository
import app.luxion.shogunai.domain.model.DetectedTools
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.i18n.LocalStrings
import app.luxion.shogunai.ui.i18n.SpanishStrings
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AndroidCliPreferencesTest {

    private val location = "/opt/homebrew/bin/android"

    @Test
    fun `refreshing reads where the cli is and its version`() = runBlocking {
        val android = AndroidCliPreferences(FakeAndroidCli(location, "1.1.16919734"), FakeAndroidCliPreferences())
        assertNull(android.installation)

        android.refresh()

        assertEquals(AndroidCliInstallation(location, "1.1.16919734"), android.installation)
    }

    @Test
    fun `a missing cli is read without asking for a version`() = runBlocking {
        val androidCli = FakeAndroidCli()
        val android = AndroidCliPreferences(androidCli, FakeAndroidCliPreferences())

        android.refresh()

        assertEquals(AndroidCliInstallation(null, null), android.installation)
        assertEquals(emptyList(), androidCli.versionReads)
    }

    @Test
    fun `metrics start off and each change is saved`() {
        val repository = FakeAndroidCliPreferences()
        val android = AndroidCliPreferences(FakeAndroidCli(), repository)
        assertFalse(android.metricsAllowed)

        android.changeMetrics(true)

        assertTrue(android.metricsAllowed)
        assertTrue(repository.metricsAllowed)
    }

    @Test
    fun `the tools refresh also reads the android cli`() = runBlocking {
        val android = AndroidCliPreferences(FakeAndroidCli(location, "1.2.3"), FakeAndroidCliPreferences())
        val tools = ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector(DetectedTools()), android)

        tools.refresh()

        assertEquals(AndroidCliInstallation(location, "1.2.3"), tools.android.installation)
    }

    @Test
    fun `the tools section shows the cli and saves the metrics switch`() = runComposeUiTest {
        val repository = FakeAndroidCliPreferences()
        val android = AndroidCliPreferences(FakeAndroidCli(location, "1.1.16919734"), repository)
        runBlocking { android.refresh() }
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { AndroidCliChoice(android) } }
            }
        }

        onNodeWithText("1.1.16919734 at $location").assertIsDisplayed()
        onNodeWithTag(AndroidCliMetricsTag).assertIsOff()
        onNodeWithTag(AndroidCliMetricsTag).performClick()
        onNodeWithTag(AndroidCliMetricsTag).assertIsOn()
        assertTrue(repository.metricsAllowed)
    }

    @Test
    fun `a missing cli still shows the metrics switch`() = runComposeUiTest {
        val android = AndroidCliPreferences(FakeAndroidCli(), FakeAndroidCliPreferences())
        runBlocking { android.refresh() }
        setContent {
            CompositionLocalProvider(LocalStrings provides SpanishStrings) {
                MaterialTheme { Column { AndroidCliChoice(android) } }
            }
        }

        onNodeWithText(SpanishStrings.androidCliNotInstalled).assertIsDisplayed()
        onNodeWithTag(AndroidCliMetricsTag).assertExists()
    }

    @Test
    fun `the cli's place reads in both languages`() {
        assertEquals("At $location", EnglishStrings.androidCliFound(null, location))
        assertEquals("1.2.3 en $location", SpanishStrings.androidCliFound("1.2.3", location))
    }
}
