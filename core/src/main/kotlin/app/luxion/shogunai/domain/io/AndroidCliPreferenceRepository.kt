package app.luxion.shogunai.domain.io

interface AndroidCliPreferenceRepository {
    fun metricsAllowed(): Boolean
    fun saveMetricsAllowed(allowed: Boolean)
}
