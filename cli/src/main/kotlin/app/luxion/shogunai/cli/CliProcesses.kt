package app.luxion.shogunai.cli

import java.io.File

internal fun absolutePath(path: String, workingDirectory: String, isAbsolute: (String) -> Boolean = { File(it).isAbsolute }): String =
    if (path.startsWith('/') || isAbsolute(path)) path else File(workingDirectory, path).toPath().normalize().toString().replace('\\', '/')

internal fun claudeAncestorPid(
    start: ProcessHandle? = ProcessHandle.current().parent().orElse(null),
    commandOf: (ProcessHandle) -> String = { it.info().command().orElse("") },
): Long? =
    generateSequence(start) { it.parent().orElse(null) }
        .firstOrNull { commandOf(it).substringAfterLast('/') == "claude" }
        ?.pid()

internal fun addJvmShutdownHook(hook: Thread): () -> Unit {
    Runtime.getRuntime().addShutdownHook(hook)
    return { runCatching { Runtime.getRuntime().removeShutdownHook(hook) } }
}
