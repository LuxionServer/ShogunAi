package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.FlutterPubGet
import app.luxion.shogunai.domain.model.FlutterPubGetFailure
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun flutterJson(pubGet: FlutterPubGet): JsonObject = buildJsonObject {
    put(
        "pubGet",
        buildJsonObject {
            when (pubGet) {
                FlutterPubGet.Resolved -> put("status", "resolved")
                is FlutterPubGet.Needed -> {
                    put("status", "needed")
                    put("reason", flutterPubGetReason(pubGet.reason))
                }
            }
        },
    )
}

fun flutterPubGetReason(failure: FlutterPubGetFailure): String = when (failure) {
    is FlutterPubGetFailure.NotFound -> "${failure.executable} wasn't found"
    is FlutterPubGetFailure.Exited ->
        "exited with code ${failure.exitCode}" + failure.errorLines.takeIf { it.isNotEmpty() }?.joinToString(" | ", prefix = ": ").orEmpty()
    is FlutterPubGetFailure.Unexpected -> failure.message
}

fun flutterPubGetLine(pubGet: FlutterPubGet): String = when (pubGet) {
    FlutterPubGet.Resolved -> "flutter pub get: packages resolved"
    is FlutterPubGet.Needed -> "flutter pub get needed: ${flutterPubGetReason(pubGet.reason)}"
}
