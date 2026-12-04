package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.executor.CommandTimeouts
import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.model.BackgroundShell
import app.luxion.shogunai.domain.model.runSuspendCatching

class ClaudeBackgroundShells(private val executor: ShellCommandExecutor) {

    suspend fun of(claudePids: Set<Long>): Map<Long, List<BackgroundShell>> {
        if (claudePids.isEmpty()) return emptyMap()
        val command = listOf("ps", "-A", "-o", "ppid=,command=")
        val result = runSuspendCatching { executor.executeWithin(command, CommandTimeouts.LISTING) }.getOrNull()
        if (result == null || !result.isSuccess) return emptyMap()
        return parseBackgroundShells(result.stdout, claudePids)
    }

    suspend fun hasAny(claudePid: Long): Boolean = of(setOf(claudePid)).isNotEmpty()
}

fun parseBackgroundShells(psOutput: String, claudePids: Set<Long>): Map<Long, List<BackgroundShell>> =
    psOutput.lineSequence()
        .map { it.trim() }
        .mapNotNull { line ->
            val parent = line.substringBefore(' ').toLongOrNull() ?: return@mapNotNull null
            val commandLine = line.substringAfter(' ', "").trim()
            if (parent !in claudePids || SHELL_SNAPSHOT_SIGNATURE !in commandLine) return@mapNotNull null
            parent to BackgroundShell(backgroundCommand(commandLine))
        }
        .groupBy({ it.first }, { it.second })

internal fun backgroundCommand(commandLine: String): String? {
    if (EVAL_PREFIX !in commandLine) return null
    val argument = commandLine.substringAfter(EVAL_PREFIX).substringBeforeLast(STDIN_REDIRECT).trim()
    val unquoted = if (argument.length > 1 && argument.startsWith('\'') && argument.endsWith('\'')) argument.substring(1, argument.length - 1) else argument
    return unquoted.replace(ESCAPED_QUOTE, "'").trim().ifEmpty { null }
}

private const val SHELL_SNAPSHOT_SIGNATURE = "/.claude/shell-snapshots/snapshot-"
private const val EVAL_PREFIX = " eval "
private const val STDIN_REDIRECT = " < /dev/null"
private const val ESCAPED_QUOTE = "'\\''"
