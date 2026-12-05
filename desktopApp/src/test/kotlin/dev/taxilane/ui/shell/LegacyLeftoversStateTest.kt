package dev.taxilane.ui.shell

import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import dev.taxilane.domain.model.LegacyMigrationReport
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LegacyLeftoversStateTest {

    private val app = LegacyLeftover.MacApp("/Applications/ShogunAi.app")
    private val plugin = LegacyLeftover.HerdrPlugin
    private var onDisk = listOf<LegacyLeftover>(app)
    private var startupFailures = emptyList<LegacyMigrationFailure>()
    private var migrationResult = LegacyMigrationReport(listOf(app), emptyList(), emptyList(), emptyList())
    private var replacedAtStartup = 0

    private fun state(scheduler: kotlinx.coroutines.test.TestCoroutineScheduler) = LegacyLeftoversState(
        LegacyLeftoversActions(
            replaceAtStartup = {
                replacedAtStartup++
                startupFailures
            },
            detect = { onDisk },
            migrate = { migrationResult },
        ),
        StandardTestDispatcher(scheduler),
    )

    @Test
    fun `every start replaces the user's integrations and shows what is left`() = runTest {
        val state = state(testScheduler)

        state.start()

        assertEquals(1, replacedAtStartup)
        assertEquals(listOf<LegacyLeftover>(app), state.leftovers)
        assertTrue(state.visible)
    }

    @Test
    fun `a clean setup shows nothing, and a failed startup step is shown on its own`() = runTest {
        onDisk = emptyList()
        val state = state(testScheduler)

        state.start()
        assertFalse(state.visible)

        startupFailures = listOf(LegacyMigrationFailure(plugin, "install failed"))
        state.start()
        assertTrue(state.visible)
        assertEquals(startupFailures, state.failures)
    }

    @Test
    fun `migrating asks first, can be cancelled, and reports what it did`() = runTest {
        val state = state(testScheduler)
        state.start()

        state.requestMigration()
        assertTrue(state.confirming)
        state.cancel()
        assertFalse(state.confirming)

        state.requestMigration()
        state.migrate()

        assertFalse(state.confirming)
        assertFalse(state.migrating)
        assertEquals(migrationResult, state.report)
        assertEquals(emptyList(), state.leftovers)
        assertTrue(state.visible)
        state.dismissReport()
        assertNull(state.report)
        assertFalse(state.visible)
    }

    @Test
    fun `a migration that throws doesn't stay in progress`() = runTest {
        val failing = LegacyLeftoversState(
            LegacyLeftoversActions(replaceAtStartup = { emptyList() }, detect = { onDisk }, migrate = { error("unexpected") }),
            StandardTestDispatcher(testScheduler),
        )

        assertFailsWith<IllegalStateException> { failing.migrate() }

        assertFalse(failing.migrating)
    }

    @Test
    fun `a failed step stays listed with its error`() = runTest {
        val failure = LegacyMigrationFailure(plugin, "install failed")
        migrationResult = LegacyMigrationReport(emptyList(), listOf(failure), listOf(plugin), emptyList())
        val state = state(testScheduler)

        state.migrate()

        assertEquals(listOf(failure), state.failures)
        assertEquals(listOf<LegacyLeftover>(plugin), state.leftovers)
    }
}
