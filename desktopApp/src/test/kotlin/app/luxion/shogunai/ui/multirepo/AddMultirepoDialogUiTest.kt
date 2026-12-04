package app.luxion.shogunai.ui.multirepo

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.ui.i18n.EnglishStrings
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AddMultirepoDialogUiTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"

    @Test
    fun `the dialog can't be cancelled while the multirepo is saved`() = runComposeUiTest {
        val saving = TestScope()
        val state = AddMultirepoState(FakeMultirepoSetup(repositories = setOf(app), folders = mapOf(product to listOf(app))), saving)
        state.choose(product)
        saving.advanceUntilIdle()
        state.confirm {}
        var dismissed = 0
        setContent { MaterialTheme { AddMultirepoDialog(state, onDismiss = { dismissed++ }, onAdded = {}, pickFolder = { _, _ -> null }) } }

        assertTrue(state.isSaving)
        onNodeWithText(EnglishStrings.cancel).assertIsNotEnabled()
        onNodeWithText(EnglishStrings.chooseFolder).assertIsNotEnabled()
        assertTrue(dismissed == 0)
    }
}
