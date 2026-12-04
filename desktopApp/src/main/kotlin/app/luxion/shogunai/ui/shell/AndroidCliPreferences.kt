package app.luxion.shogunai.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.luxion.shogunai.domain.io.AndroidCli
import app.luxion.shogunai.domain.io.AndroidCliPreferenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AndroidCliInstallation(val location: String?, val version: String?)

class AndroidCliPreferences(
    private val androidCli: AndroidCli,
    private val repository: AndroidCliPreferenceRepository,
) {
    var installation by mutableStateOf<AndroidCliInstallation?>(null)
        private set
    var metricsAllowed by mutableStateOf(repository.metricsAllowed())
        private set

    suspend fun refresh() {
        installation = withContext(Dispatchers.IO) {
            val location = androidCli.location()
            AndroidCliInstallation(location, location?.let { androidCli.version(it) })
        }
    }

    fun changeMetrics(allowed: Boolean) {
        metricsAllowed = allowed
        repository.saveMetricsAllowed(allowed)
    }

    companion object {
        val NONE = AndroidCliPreferences(NoAndroidCli, NoAndroidCliPreferences)
    }
}

internal object NoAndroidCli : AndroidCli {
    override fun location(): String? = null
    override suspend fun version(location: String): String? = null
}

internal object NoAndroidCliPreferences : AndroidCliPreferenceRepository {
    override fun metricsAllowed(): Boolean = false
    override fun saveMetricsAllowed(allowed: Boolean) = Unit
}
