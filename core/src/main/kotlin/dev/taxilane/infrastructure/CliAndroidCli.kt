package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.AndroidCli

class CliAndroidCli(
    private val executor: ShellCommandExecutor,
    private val findExecutable: (String) -> String?,
) : AndroidCli {

    override fun location(): String? = findExecutable(ANDROID)

    override suspend fun version(location: String): String? {
        val result = try {
            executor.executeWithin(listOf(location, NO_METRICS, "--version"), CommandTimeouts.LISTING)
        } catch (error: CommandExecutionException) {
            return null
        }
        if (!result.isSuccess) return null
        return result.stdout.lineSequence().map { it.trim() }.firstOrNull { VERSION.matches(it) }
    }
}

private const val ANDROID = "android"
private const val NO_METRICS = "--no-metrics"
private val VERSION = Regex("""\d+(\.\d+)+""")
