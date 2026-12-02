package app.luxion.shogunai.domain.model

enum class PythonTool(val id: String, val file: String) {
    UV("uv", "uv.lock"),
    POETRY("poetry", "poetry.lock"),
    PIP("pip", "requirements.txt"),
}

const val PYPROJECT_TOML = "pyproject.toml"

const val VIRTUAL_ENVIRONMENT = ".venv"

const val POETRY_IN_PROJECT_VARIABLE = "POETRY_VIRTUALENVS_IN_PROJECT"

val PYTHON_DECLARING_FILES: List<String> = listOf(PYPROJECT_TOML, PythonTool.PIP.file)

val PYTHON_LOCKFILES: List<String> = listOf(PythonTool.UV.file, PythonTool.POETRY.file)

fun pythonInterpreter(windows: Boolean): String = if (windows) "python" else "python3"

data class PythonProject(val tool: PythonTool, val windows: Boolean = false) {
    val commands: List<List<String>>
        get() = when (tool) {
            PythonTool.UV -> listOf(listOf("uv", "sync", "--locked"))
            PythonTool.POETRY -> listOf(listOf("poetry", "install", "--no-interaction"))
            PythonTool.PIP -> listOf(
                listOf(pythonInterpreter(windows), "-m", "venv", VIRTUAL_ENVIRONMENT),
                listOf(environmentPython, "-m", "pip", "install", "-r", tool.file),
            )
        }

    val environment: Map<String, String>
        get() = if (tool == PythonTool.POETRY) mapOf(POETRY_IN_PROJECT_VARIABLE to "true") else emptyMap()

    private val environmentPython: String
        get() = if (windows) "$VIRTUAL_ENVIRONMENT\\Scripts\\python.exe" else "$VIRTUAL_ENVIRONMENT/bin/python"
}

fun choosePythonProject(files: Set<String>, windows: Boolean): PythonProject? =
    PythonTool.entries.firstOrNull { it.file in files }?.let { PythonProject(it, windows) }

sealed interface PythonEnvironment {
    data class Created(val tool: PythonTool) : PythonEnvironment

    data object Present : PythonEnvironment

    data class Needed(val project: PythonProject?, val reason: PythonEnvironmentFailure) : PythonEnvironment
}

sealed interface PythonEnvironmentFailure {
    data object NothingToInstall : PythonEnvironmentFailure

    data object NotApproved : PythonEnvironmentFailure

    data class NotFound(val executable: String) : PythonEnvironmentFailure

    data class Exited(val exitCode: Int, val errorLines: List<String>) : PythonEnvironmentFailure

    data class Unexpected(val message: String) : PythonEnvironmentFailure
}

fun pythonRuleText(project: PythonProject?): String {
    val sync = if (project == null) "the repository's install command after its dependency files change" else syncText(project)
    return "This worktree has its own Python virtual environment in $VIRTUAL_ENVIRONMENT: run $sync, " +
        "and never link or copy $VIRTUAL_ENVIRONMENT from another worktree, since it holds absolute paths into the folder that created it. " +
        "Give dev servers the port of a variable declared with `\${port}` in .shogunai.json's env instead of a fixed port."
}

private fun syncText(project: PythonProject): String = when (project.tool) {
    PythonTool.UV -> "`uv sync` after `$PYPROJECT_TOML` or `${PythonTool.UV.file}` change"
    PythonTool.POETRY -> "`poetry install` after `$PYPROJECT_TOML` or `${PythonTool.POETRY.file}` change"
    PythonTool.PIP -> "`${ShellQuoting.posixCommand(project.commands.last())}` after `${PythonTool.PIP.file}` changes"
}
