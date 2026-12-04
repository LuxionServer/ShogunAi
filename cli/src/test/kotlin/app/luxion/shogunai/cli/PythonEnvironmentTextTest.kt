package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.FlutterPubGet
import app.luxion.shogunai.domain.model.NodeDependencies
import app.luxion.shogunai.domain.model.PythonEnvironment
import app.luxion.shogunai.domain.model.PythonEnvironmentFailure
import app.luxion.shogunai.domain.model.PythonProject
import app.luxion.shogunai.domain.model.PythonTool
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PythonEnvironmentTextTest {

    private fun json(environment: PythonEnvironment): JsonObject = pythonJson(environment).getValue("environment").jsonObject

    @Test
    fun `a present environment has only a status`() {
        assertEquals("python environment: .venv already present", pythonEnvironmentLine(PythonEnvironment.Present))
        assertEquals(setOf("status"), json(PythonEnvironment.Present).keys)
        assertEquals("present", json(PythonEnvironment.Present).getValue("status").jsonPrimitive.content)
    }

    @Test
    fun `a needed environment without a tool has no commands`() {
        val needed = PythonEnvironment.Needed(null, PythonEnvironmentFailure.Unexpected(".shogunai.json is invalid"))

        assertEquals("python environment needed: .shogunai.json is invalid", pythonEnvironmentLine(needed))
        assertFalse("commands" in json(needed))
        assertFalse("tool" in json(needed))
    }

    @Test
    fun `pip's two commands are joined in the line`() {
        val needed = PythonEnvironment.Needed(PythonProject(PythonTool.PIP), PythonEnvironmentFailure.NotFound("python3"))

        assertEquals(
            "python environment needed: python3 wasn't found; " +
                "run 'python3 -m venv .venv && .venv/bin/python -m pip install -r requirements.txt' in the worktree",
            pythonEnvironmentLine(needed),
        )
        assertEquals("pip", json(needed).getValue("tool").jsonPrimitive.content)
    }

    @Test
    fun `reasons`() {
        assertEquals("exited with code 1", pythonEnvironmentReason(PythonEnvironmentFailure.Exited(1, emptyList())))
        assertEquals("exited with code 1: a | b", pythonEnvironmentReason(PythonEnvironmentFailure.Exited(1, listOf("a", "b"))))
    }

    @Test
    fun `preparation lines follow the order of the steps`() {
        assertEquals(
            listOf("Pods: pod install needed (the base has no pods)", "flutter pub get: packages resolved", "node dependencies: node_modules already present", "python environment: .venv already present"),
            preparationLines(listOf("Pods: pod install needed (the base has no pods)"), FlutterPubGet.Resolved, NodeDependencies.Present, PythonEnvironment.Present),
        )
        assertEquals(emptyList(), preparationLines(emptyList(), null, null, null))
    }
}
