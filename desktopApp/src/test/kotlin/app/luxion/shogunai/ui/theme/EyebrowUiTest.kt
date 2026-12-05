package app.luxion.shogunai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalProvidableLocaleList
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.intl.LocaleList
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EyebrowUiTest {

    @Test
    fun `the text is upper-cased with the composition's locale`() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalProvidableLocaleList provides LocaleList("tr")) {
                MaterialTheme { Eyebrow("istanbul") }
            }
        }

        onNodeWithText("İSTANBUL").assertIsDisplayed()
    }
}
