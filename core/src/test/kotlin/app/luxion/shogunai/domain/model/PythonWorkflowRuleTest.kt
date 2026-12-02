package app.luxion.shogunai.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PythonWorkflowRuleTest {

    private val worktree = WorkflowContext(inMainCheckout = false, runnerAvailable = true, emulatorProvider = false, simulatorProvider = false)

    @Test
    fun `a repository that declares python gets the rule with its tool at session start`() {
        val context = worktree.copy(pythonProvider = true, pythonProject = PythonProject(PythonTool.UV))

        val rule = WorkflowRules.sessionStartRules(context).single { it.id == "resources.python" }

        assertEquals(WorkflowTopic.RESOURCES, rule.topic)
        assertTrue("`uv sync` after `pyproject.toml` or `uv.lock` change" in rule.text)
    }

    @Test
    fun `the rule applies only with the provider`() {
        assertTrue("resources.python" in WorkflowRules.rulesFor(worktree).inapplicable.map { it.id })
        assertTrue("resources.python" !in WorkflowRules.sessionStartRules(worktree).map { it.id })
    }

    @Test
    fun `the guide shows the rule`() {
        val rules = WorkflowRules.rulesFor(worktree.copy(pythonProvider = true), WorkflowTopic.RESOURCES).applicable

        assertTrue("own Python virtual environment in .venv" in rules.single { it.id == "resources.python" }.text)
    }
}
