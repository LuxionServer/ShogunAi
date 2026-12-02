package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.PythonEnvironment
import app.luxion.shogunai.domain.model.PythonEnvironmentFailure
import app.luxion.shogunai.domain.model.ShellQuoting
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun pythonJson(environment: PythonEnvironment): JsonObject = buildJsonObject {
    put("environment", pythonEnvironmentJson(environment))
}

private fun pythonEnvironmentJson(environment: PythonEnvironment): JsonObject = buildJsonObject {
    when (environment) {
        is PythonEnvironment.Created -> {
            put("status", "created")
            put("tool", environment.tool.id)
        }
        PythonEnvironment.Present -> put("status", "present")
        is PythonEnvironment.Needed -> {
            put("status", "needed")
            environment.project?.let { put("tool", it.tool.id) }
            put("reason", pythonEnvironmentReason(environment.reason))
            environment.project?.let { project ->
                put("commands", JsonArray(project.commands.map { command -> JsonArray(command.map(::JsonPrimitive)) }))
            }
        }
    }
}

fun pythonEnvironmentReason(failure: PythonEnvironmentFailure): String = when (failure) {
    PythonEnvironmentFailure.NothingToInstall -> "there is no uv.lock, poetry.lock or requirements.txt in the main folder"
    PythonEnvironmentFailure.NotApproved -> "the repository isn't approved on this machine (review it with 'shogun trust')"
    is PythonEnvironmentFailure.NotFound -> "${failure.executable} wasn't found"
    is PythonEnvironmentFailure.Exited ->
        "exited with code ${failure.exitCode}" + failure.errorLines.takeIf { it.isNotEmpty() }?.joinToString(" | ", prefix = ": ").orEmpty()
    is PythonEnvironmentFailure.Unexpected -> failure.message
}

fun pythonEnvironmentLine(environment: PythonEnvironment): String = when (environment) {
    is PythonEnvironment.Created -> "python environment: .venv created with ${environment.tool.id}"
    PythonEnvironment.Present -> "python environment: .venv already present"
    is PythonEnvironment.Needed -> "python environment needed: ${pythonEnvironmentReason(environment.reason)}" +
        environment.project?.let { project ->
            "; run '${project.commands.joinToString(" && ") { ShellQuoting.posixCommand(it) }}' in the worktree"
        }.orEmpty()
}

const val PYTHON_INSTALL_APPROVAL_LINE = "Creates a Python virtual environment in .venv and installs its dependencies (uv sync, poetry install or pip)"
