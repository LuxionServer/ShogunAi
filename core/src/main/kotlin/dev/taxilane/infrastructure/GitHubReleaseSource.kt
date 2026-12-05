package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ReleaseSource
import dev.taxilane.domain.model.AppVersion
import dev.taxilane.domain.model.PublishedRelease
import dev.taxilane.domain.model.ReleaseAsset
import dev.taxilane.domain.model.ReleaseNotes
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class GitHubReleaseSource(
    private val appVersion: String,
    private val endpoint: String = "https://api.github.com/repos/CiroFeliu/Taxilane/releases?per_page=30",
    private val timeout: Duration = Duration.ofSeconds(10),
    private val client: HttpClient = HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NORMAL).build(),
) : ReleaseSource {

    override suspend fun published(): Result<List<PublishedRelease>> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(timeout)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Taxilane/$appVersion")
                .GET()
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) throw WorktreeError.UpdateCheckFailed("GitHub answered ${response.statusCode()}")
            parse(response.body())
        }.recoverCatching { error ->
            throw if (error is WorktreeError) error else WorktreeError.UpdateCheckFailed(error.message ?: error::class.simpleName)
        }
    }

    private fun parse(body: String): List<PublishedRelease> {
        val releases = runSuspendCatching { Json.parseToJsonElement(body).jsonArray }
            .getOrElse { throw WorktreeError.UpdateCheckFailed("The answer isn't a list of releases") }
        return releases.mapNotNull { (it as? JsonObject)?.toPublishedRelease() }
    }

    private fun JsonObject.toPublishedRelease(): PublishedRelease? {
        if (flag("draft") || flag("prerelease")) return null
        val version = text("tag_name")?.let(AppVersion::parse) ?: return null
        val assets = (this["assets"] as? JsonArray).orEmpty().mapNotNull { element ->
            val asset = element as? JsonObject ?: return@mapNotNull null
            ReleaseAsset(asset.text("name") ?: return@mapNotNull null, asset.text("browser_download_url") ?: return@mapNotNull null)
        }
        return PublishedRelease(version, text("html_url") ?: DefaultReleasePage, assets, ReleaseNotes.parse(text("body")))
    }

    private fun JsonObject.text(key: String): String? = runSuspendCatching { this[key]?.let { it.jsonPrimitive.contentOrNull } }.getOrNull()

    private fun JsonObject.flag(key: String): Boolean = runSuspendCatching { this[key]?.let { it.jsonPrimitive.booleanOrNull } }.getOrNull() == true

    private companion object {
        const val DefaultReleasePage = "https://github.com/CiroFeliu/Taxilane/releases/latest"
    }
}
