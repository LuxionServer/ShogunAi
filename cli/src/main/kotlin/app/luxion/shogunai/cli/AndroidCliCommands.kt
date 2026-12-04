package app.luxion.shogunai.cli

import app.luxion.shogunai.cli.ShogunCli.Companion.EXIT_OK
import app.luxion.shogunai.domain.io.AndroidCli
import app.luxion.shogunai.domain.io.AndroidCliPreferenceRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

data class AndroidCliCommand(val metrics: Boolean? = null, val json: Boolean = false) : CliCommand, JsonOutput {
    override fun withJson(): CliCommand = copy(json = true)
}

internal fun parseAndroid(rest: List<String>): AndroidCliCommand {
    val subcommand = rest.firstOrNull() ?: return AndroidCliCommand()
    if (subcommand != "metrics") throw UsageException("unknown subcommand '$subcommand' for 'android', expected metrics")
    val value = rest.getOrNull(1) ?: throw UsageException("'android metrics' needs on or off")
    rest.getOrNull(2)?.let { throw UsageException("'android metrics' takes on or off only, got '$it'") }
    return when (value) {
        "on" -> AndroidCliCommand(metrics = true)
        "off" -> AndroidCliCommand(metrics = false)
        else -> throw UsageException("'android metrics' needs on or off, got '$value'")
    }
}

internal class AndroidCliCommands(
    private val androidCli: AndroidCli,
    private val preferences: AndroidCliPreferenceRepository,
    private val skillFolders: () -> List<String>,
    private val out: (String) -> Unit,
) {

    suspend fun run(command: AndroidCliCommand): Int {
        val metrics = command.metrics
        if (metrics == null) show(command.json) else setMetrics(metrics, command.json)
        return EXIT_OK
    }

    private suspend fun show(json: Boolean) {
        val location = androidCli.location()
        val state = AndroidCliState(location, location?.let { androidCli.version(it) }, preferences.metricsAllowed(), skillFolders())
        if (json) out(state.json().compact()) else state.lines().forEach(out)
    }

    private fun setMetrics(allowed: Boolean, json: Boolean) {
        preferences.saveMetricsAllowed(allowed)
        if (json) out(buildJsonObject { put("metrics", allowed) }.compact()) else out(metricsLine(allowed))
    }
}

private data class AndroidCliState(val location: String?, val version: String?, val metrics: Boolean, val skillFolders: List<String>) {

    fun lines(): List<String> = listOf(
        when {
            location == null -> "Android CLI isn't installed ($ANDROID_CLI_PAGE)"
            version == null -> "Android CLI at $location (couldn't read its version)"
            else -> "Android CLI $version at $location"
        },
        metricsLine(metrics),
        "android-cli skill: " + skillFolders.joinToString().ifEmpty { "not installed" },
    )

    fun json(): JsonObject = buildJsonObject {
        put("installed", location != null)
        put("path", location)
        put("version", version)
        put("metrics", metrics)
        putJsonArray("skillFolders") { skillFolders.forEach { add(JsonPrimitive(it)) } }
    }
}

private fun metricsLine(allowed: Boolean): String =
    if (allowed) "Metrics: on; agents aren't asked to pass --no-metrics, and ShogunAi's own calls still pass it"
    else "Metrics: off; ShogunAi passes --no-metrics and tells agents to pass it (turn them on with 'shogun android metrics on')"

private const val ANDROID_CLI_PAGE = "https://developer.android.com/tools/agents/android-cli"
