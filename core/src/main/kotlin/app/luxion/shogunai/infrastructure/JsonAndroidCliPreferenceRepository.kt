package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.io.AndroidCliPreferenceRepository

class JsonAndroidCliPreferenceRepository(
    private val settingsFile: JsonSettingsFile,
) : AndroidCliPreferenceRepository {

    override fun metricsAllowed(): Boolean = settingsFile.read().androidCliMetrics

    override fun saveMetricsAllowed(allowed: Boolean) {
        settingsFile.update { it.copy(androidCliMetrics = allowed) }
    }
}
