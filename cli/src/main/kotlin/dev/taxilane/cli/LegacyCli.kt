package dev.taxilane.cli

import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.engine.LegacyLeftovers

class LegacyCli(
    private val leftovers: LegacyLeftovers,
    private val workingDirectory: String,
    private val invokedAs: String?,
    private val out: Appendable,
    private val err: Appendable,
    private val readAnswer: () -> String?,
) {

    fun warn(command: CliCommand) {
        if (command is CliCommand.Migrate) return
        val found = leftovers.detect.quick(workingDirectory)
        if (found.isNotEmpty()) err.append(LegacyText.notice(found)).append('\n')
    }

    fun sessionStartLines(): List<String> = buildList {
        val found = leftovers.detect.quick(workingDirectory)
        if (found.isNotEmpty()) add(LegacyText.agentLine(found))
        if (LegacyNames.invokedAsLegacyCommand(invokedAs)) add(LegacyText.CALLED_AS_SHOGUN)
    }

    suspend fun migrate(command: CliCommand.Migrate): Int {
        val found = leftovers.detect.full(workingDirectory)
        val planOnly = command.check || (command.json && !command.yes)
        if (found.isEmpty() || planOnly) {
            if (command.json) line(LegacyText.json(found, null).compact())
            else if (found.isEmpty()) line(LegacyText.COMPLETE) else LegacyText.plan(found).forEach(::line)
            return if (found.isEmpty()) TaxilaneCli.EXIT_OK else TaxilaneCli.EXIT_FAILURE
        }
        if (!command.json) LegacyText.plan(found).forEach(::line)
        if (!command.yes && !confirmed()) {
            line("Nothing was changed.")
            return TaxilaneCli.EXIT_FAILURE
        }
        val report = leftovers.migrate(workingDirectory)
        if (command.json) line(LegacyText.json(found, report).compact()) else LegacyText.report(report).forEach(::line)
        return if (report.failed.isEmpty()) TaxilaneCli.EXIT_OK else TaxilaneCli.EXIT_FAILURE
    }

    private fun confirmed(): Boolean {
        err.append("Migrate these leftovers? [y/N] ")
        val answer = readAnswer() ?: return false.also { err.append('\n') }
        return answer.trim().lowercase() in setOf("y", "yes")
    }

    private fun line(text: String) {
        out.append(text).append('\n')
    }
}

internal fun parseMigrate(arguments: List<String>): CliCommand.Migrate {
    var command = CliCommand.Migrate()
    arguments.forEach { argument ->
        command = when (argument) {
            "--check" -> command.copy(check = true)
            "--yes", "-y" -> command.copy(yes = true)
            else -> throw UsageException("unknown argument '$argument' for 'migrate'")
        }
    }
    return command
}
