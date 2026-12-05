package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import dev.taxilane.domain.model.LegacyMigrationReport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LegacyLeftoversActions(
    val replaceAtStartup: suspend () -> List<LegacyMigrationFailure>,
    val detect: suspend () -> List<LegacyLeftover>,
    val migrate: suspend () -> LegacyMigrationReport,
)

class LegacyLeftoversState(private val actions: LegacyLeftoversActions, private val io: CoroutineDispatcher = Dispatchers.IO) {
    var leftovers by mutableStateOf<List<LegacyLeftover>>(emptyList())
        private set
    var failures by mutableStateOf<List<LegacyMigrationFailure>>(emptyList())
        private set
    var report by mutableStateOf<LegacyMigrationReport?>(null)
        private set
    var confirming by mutableStateOf(false)
        private set
    var migrating by mutableStateOf(false)
        private set

    val visible: Boolean get() = leftovers.isNotEmpty() || failures.isNotEmpty() || report != null

    suspend fun start() {
        failures = withContext(io) { actions.replaceAtStartup() }
        leftovers = withContext(io) { actions.detect() }
    }

    fun requestMigration() {
        confirming = true
    }

    fun cancel() {
        confirming = false
    }

    suspend fun migrate() {
        confirming = false
        migrating = true
        try {
            val result = withContext(io) { actions.migrate() }
            report = result
            failures = result.failed
            leftovers = result.remaining
        } finally {
            migrating = false
        }
    }

    fun dismissReport() {
        report = null
    }
}
