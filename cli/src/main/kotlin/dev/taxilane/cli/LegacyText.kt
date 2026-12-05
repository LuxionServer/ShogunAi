package dev.taxilane.cli

import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.domain.model.LegacyNames
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object LegacyText {

    private const val MIGRATE = "'taxilane migrate'"

    fun notice(leftovers: List<LegacyLeftover>): String =
        "taxilane: ShogunAi leftovers found (${labels(leftovers)}). Run $MIGRATE before ${LegacyNames.TRANSITION_END}, when the old names stop working."

    fun agentLine(leftovers: List<LegacyLeftover>): String =
        "Tell the user that this setup still has ShogunAi leftovers (${labels(leftovers)}) and that they must run $MIGRATE before ${LegacyNames.TRANSITION_END}."

    const val CALLED_AS_SHOGUN: String =
        "Tell the user that something (a hook, a script or an alias) still calls 'shogun', which stops working after ${LegacyNames.TRANSITION_END}, and that they must run $MIGRATE and change it to 'taxilane'."

    const val COMPLETE = "The migration from ShogunAi is complete: nothing is left."

    fun plan(leftovers: List<LegacyLeftover>): List<String> =
        listOf("ShogunAi leftovers:") + leftovers.map { "- ${label(it)}: ${action(it)}" }

    fun report(report: LegacyMigrationReport): List<String> = buildList {
        report.cleaned.forEach { add("Done: ${label(it)}: ${action(it)}") }
        report.failed.forEach { add("Failed: ${label(it.leftover)}: ${it.reason}") }
        report.remaining.forEach { add("Left: ${label(it)}: ${action(it)}") }
        if (report.renamedFiles.isNotEmpty()) add("Commit the renamed files: ${report.renamedFiles.joinToString(", ")}.")
        if (report.otherProjects.isNotEmpty()) add("Run $MIGRATE in these projects too: ${report.otherProjects.joinToString(", ")}.")
        if (report.remaining.isEmpty() && report.failed.isEmpty()) add(COMPLETE)
    }

    fun json(leftovers: List<LegacyLeftover>, report: LegacyMigrationReport?): JsonObject = buildJsonObject {
        val remaining = if (report == null) leftovers else report.remaining
        put("complete", remaining.isEmpty())
        put("applied", report != null)
        put("leftovers", items(leftovers))
        put("cleaned", items(report?.cleaned.orEmpty()))
        put(
            "failed",
            buildJsonArray { report?.failed.orEmpty().forEach { failure -> add(item(failure.leftover, failure.reason)) } },
        )
        put("remaining", items(remaining))
        put("renamedFiles", strings(report?.renamedFiles.orEmpty()))
        put("otherProjects", strings(report?.otherProjects.orEmpty()))
    }

    private fun items(leftovers: List<LegacyLeftover>) = buildJsonArray { leftovers.forEach { add(item(it, null)) } }

    private fun item(leftover: LegacyLeftover, error: String?) = buildJsonObject {
        put("kind", kind(leftover))
        put("label", label(leftover))
        put("action", action(leftover))
        error?.let { put("error", it) }
    }

    private fun labels(leftovers: List<LegacyLeftover>): String = leftovers.joinToString(", ") { label(it) }

    private fun kind(leftover: LegacyLeftover): String = when (leftover) {
        is LegacyLeftover.UserFolder -> "user-folder"
        is LegacyLeftover.RepositoryConfig -> "repository-config"
        is LegacyLeftover.MultirepoDeclaration -> "multirepo-declaration"
        is LegacyLeftover.Hooks -> if (leftover.inRepository) "repository-hooks" else "user-hooks"
        is LegacyLeftover.InitScript -> "init-script"
        is LegacyLeftover.Launcher -> "launcher"
        LegacyLeftover.HerdrPlugin -> "herdr-plugin"
        is LegacyLeftover.MacApp -> "mac-app"
        is LegacyLeftover.Package -> "package"
    }

    fun label(leftover: LegacyLeftover): String = when (leftover) {
        is LegacyLeftover.UserFolder -> leftover.path
        is LegacyLeftover.RepositoryConfig -> leftover.path
        is LegacyLeftover.MultirepoDeclaration -> leftover.path
        is LegacyLeftover.Hooks -> "ShogunAi hooks in ${leftover.settingsPath}"
        is LegacyLeftover.InitScript -> leftover.path
        is LegacyLeftover.Launcher -> "the shogun command at ${leftover.path}"
        LegacyLeftover.HerdrPlugin -> "the ${LegacyNames.HERDR_PLUGIN_ID} Herdr plugin"
        is LegacyLeftover.MacApp -> leftover.path
        is LegacyLeftover.Package -> packageLabel(leftover.channel)
    }

    private fun action(leftover: LegacyLeftover): String = when (leftover) {
        is LegacyLeftover.UserFolder -> if (leftover.alongsideCurrent) "deleted, because ~/.taxilane already exists" else "moved to ~/.taxilane"
        is LegacyLeftover.RepositoryConfig -> "renamed to .taxilane.json"
        is LegacyLeftover.MultirepoDeclaration -> "renamed to .taxilane-multirepo.json"
        is LegacyLeftover.Hooks -> "replaced by taxilane hook commands"
        is LegacyLeftover.InitScript -> "replaced by its Taxilane name"
        is LegacyLeftover.Launcher -> "replaced by taxilane and the transition shogun command"
        LegacyLeftover.HerdrPlugin -> "replaced by taxilane.worktrees"
        is LegacyLeftover.MacApp -> "moved to the Trash"
        is LegacyLeftover.Package -> "run it yourself: ${leftover.command}"
    }

    private fun packageLabel(channel: InstallChannel): String = when (channel) {
        InstallChannel.LEGACY_SCOOP -> "the installation from Scoop's ${LegacyNames.SCOOP_APP} manifest"
        InstallChannel.LEGACY_WINGET -> "the installation from winget's ${LegacyNames.WINGET_ID}"
        else -> "the installation from the ${LegacyNames.HOMEBREW_CASK} Homebrew cask"
    }
}
