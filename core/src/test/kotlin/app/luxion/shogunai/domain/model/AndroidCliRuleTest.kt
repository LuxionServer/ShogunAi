package app.luxion.shogunai.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidCliRuleTest {

    private val ruleId = "resources.android-cli"
    private val emulatorWorktree = WorkflowContext(inMainCheckout = false, runnerAvailable = true, emulatorProvider = true, simulatorProvider = false, androidCliInstalled = true)

    private fun rule(context: WorkflowContext): WorkflowRule? = WorkflowRules.rulesFor(context).applicable.firstOrNull { it.id == ruleId }

    @Test
    fun `the rule applies with the emulator provider and the cli installed, in the session start too`() {
        val text = checkNotNull(rule(emulatorWorktree)).text

        assertTrue("--device \"\$ANDROID_SERIAL\"" in text, text)
        assertTrue("`shogun emulator start`" in text, text)
        listOf("run", "install", "layout", "screen", "input").forEach { assertTrue("`android $it`" in text, it) }
        assertTrue("`android emulator start`" in text && "`android emulator stop`" in text, text)
        assertTrue(WorkflowRules.sessionStartLines(emulatorWorktree).any { "--device \"\$ANDROID_SERIAL\"" in it })
    }

    @Test
    fun `without the cli the rule is listed with its condition and left out of the session start`() {
        val context = emulatorWorktree.copy(androidCliInstalled = false)

        val inapplicable = WorkflowRules.rulesFor(context).inapplicable.single { it.id == ruleId }

        assertEquals(WorkflowCondition.ANDROID_CLI, inapplicable.condition)
        assertFalse(WorkflowRules.sessionStartLines(context).any { "android run" in it })
    }

    @Test
    fun `without the emulator provider the rule doesn't apply even with the cli installed`() {
        val context = emulatorWorktree.copy(emulatorProvider = false)

        assertEquals(null, rule(context))
        assertFalse(WorkflowRules.sessionStartLines(context).any { "android run" in it })
    }

    @Test
    fun `with metrics off the rule asks for no-metrics`() {
        assertTrue("`--no-metrics`" in checkNotNull(rule(emulatorWorktree)).text)
    }

    @Test
    fun `with metrics allowed the rule says nothing about them`() {
        val text = checkNotNull(rule(emulatorWorktree.copy(androidCliMetrics = true))).text

        assertFalse("metrics" in text, text)
    }

    @Test
    fun `the rule takes precedence over the android skill and never suggests android init`() {
        val text = checkNotNull(rule(emulatorWorktree)).text

        assertTrue("take precedence over the `android-cli` skill" in text, text)
        assertTrue("Don't run `android init`" in text, text)
    }

    @Test
    fun `the session start with every provider and the cli still fits twelve lines`() {
        val richest = WorkflowContext(
            inMainCheckout = false, runnerAvailable = true, emulatorProvider = true, simulatorProvider = true,
            composeProvider = true, desktopAppProvider = true, flutterProvider = true, androidCliInstalled = true,
        )

        assertTrue(WorkflowRules.sessionStartLines(richest).size <= 12, WorkflowRules.sessionStartLines(richest).joinToString("\n"))
    }
}
