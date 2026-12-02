package app.luxion.shogunai.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PythonEnvironmentTest {

    @Test
    fun `finds the tool from its file`() {
        assertEquals(PythonTool.UV, choosePythonProject(setOf("uv.lock"), windows = false)?.tool)
        assertEquals(PythonTool.POETRY, choosePythonProject(setOf("poetry.lock"), windows = false)?.tool)
        assertEquals(PythonTool.PIP, choosePythonProject(setOf("requirements.txt"), windows = false)?.tool)
        assertNull(choosePythonProject(setOf("pyproject.toml"), windows = false))
    }

    @Test
    fun `a lock wins over an exported requirements file and uv over poetry`() {
        assertEquals(PythonTool.POETRY, choosePythonProject(setOf("poetry.lock", "requirements.txt"), windows = false)?.tool)
        assertEquals(PythonTool.UV, choosePythonProject(setOf("poetry.lock", "uv.lock", "requirements.txt"), windows = false)?.tool)
    }

    @Test
    fun `commands keep the lock and the environment in the project`() {
        assertEquals(listOf(listOf("uv", "sync", "--locked")), PythonProject(PythonTool.UV).commands)
        assertEquals(emptyMap(), PythonProject(PythonTool.UV).environment)
        assertEquals(listOf(listOf("poetry", "install", "--no-interaction")), PythonProject(PythonTool.POETRY).commands)
        assertEquals(mapOf("POETRY_VIRTUALENVS_IN_PROJECT" to "true"), PythonProject(PythonTool.POETRY).environment)
    }

    @Test
    fun `pip creates the environment and installs into it on every system`() {
        assertEquals(
            listOf(listOf("python3", "-m", "venv", ".venv"), listOf(".venv/bin/python", "-m", "pip", "install", "-r", "requirements.txt")),
            PythonProject(PythonTool.PIP).commands,
        )
        assertEquals(
            listOf(listOf("python", "-m", "venv", ".venv"), listOf(".venv\\Scripts\\python.exe", "-m", "pip", "install", "-r", "requirements.txt")),
            choosePythonProject(setOf("requirements.txt"), windows = true)?.commands,
        )
    }

    @Test
    fun `the rule names each tool's sync and files`() {
        assertTrue("run `uv sync` after `pyproject.toml` or `uv.lock` change" in pythonRuleText(PythonProject(PythonTool.UV)))
        assertTrue("run `poetry install` after `pyproject.toml` or `poetry.lock` change" in pythonRuleText(PythonProject(PythonTool.POETRY)))
        assertTrue("run `.venv/bin/python -m pip install -r requirements.txt` after `requirements.txt` changes" in pythonRuleText(PythonProject(PythonTool.PIP)))
        assertTrue("never link or copy .venv from another worktree" in pythonRuleText(null))
        assertTrue("the repository's install command" in pythonRuleText(null))
    }
}
