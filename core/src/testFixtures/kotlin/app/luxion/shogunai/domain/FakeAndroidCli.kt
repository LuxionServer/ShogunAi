package app.luxion.shogunai.domain

import app.luxion.shogunai.domain.io.AndroidCli
import app.luxion.shogunai.domain.io.AndroidCliPreferenceRepository

class FakeAndroidCli(
    var location: String? = null,
    var version: String? = null,
) : AndroidCli {

    val versionReads = mutableListOf<String>()

    override fun location(): String? = location

    override suspend fun version(location: String): String? {
        versionReads += location
        return version
    }
}

class FakeAndroidCliPreferences(var metricsAllowed: Boolean = false) : AndroidCliPreferenceRepository {

    override fun metricsAllowed(): Boolean = metricsAllowed

    override fun saveMetricsAllowed(allowed: Boolean) {
        metricsAllowed = allowed
    }
}
