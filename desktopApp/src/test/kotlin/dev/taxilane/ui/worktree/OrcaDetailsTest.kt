package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.AgentActivity
import dev.taxilane.domain.model.AgentTool
import dev.taxilane.domain.model.ObservedPort
import dev.taxilane.ui.components.SectionState
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import dev.taxilane.ui.worktree.inspector.agentActivityLines
import dev.taxilane.ui.worktree.inspector.environmentProperties
import dev.taxilane.ui.worktree.inspector.environmentSectionState
import dev.taxilane.ui.worktree.inspector.observedPortLabel
import dev.taxilane.ui.worktree.inspector.shortened
import kotlin.test.Test
import kotlin.test.assertEquals

class OrcaDetailsTest {

    @Test
    fun `an agent waiting on a tool shows the tool with its input, then its prompt`() {
        val activity = AgentActivity(AgentTool("Bash", "curl -s https://example.com -o page.html"), prompt = "Download the page")

        assertEquals(
            listOf("Waiting on Bash: curl -s https://example.com -o page.html", "Prompt: Download the page"),
            agentActivityLines(activity, EnglishStrings),
        )
        assertEquals(
            listOf("Esperando a Bash: curl -s https://example.com -o page.html", "Prompt: Download the page"),
            agentActivityLines(activity, SpanishStrings),
        )
    }

    @Test
    fun `a tool without input is named alone`() {
        assertEquals(listOf("Waiting on Bash"), agentActivityLines(AgentActivity(AgentTool("Bash")), EnglishStrings))
    }

    @Test
    fun `a ten-line last message shows its first three lines marked as shortened`() {
        val message = (1..10).joinToString("\n") { "line $it" }

        assertEquals(listOf("Last message: line 1\nline 2\nline 3…"), agentActivityLines(AgentActivity(lastMessage = message), EnglishStrings))
    }

    @Test
    fun `a short text isn't shortened`() {
        assertEquals("one\ntwo\nthree", shortened("one\ntwo\nthree"))
    }

    @Test
    fun `reserved ports Orca sees listening are marked`() {
        val properties = environmentProperties(null, mapOf("PORT" to 20001, "port:api" to 20002), setOf(20001, 8765), EnglishStrings::portListening)

        assertEquals(listOf("PORT (listening) 20001", "api 20002"), properties.map { "${it.key} ${it.value}" })
    }

    @Test
    fun `observed ports alone show the environment section`() {
        assertEquals(SectionState.Content, environmentSectionState(null, emptyMap(), listOf(ObservedPort(8765))))
    }

    @Test
    fun `an observed port shows its process and address when there are`() {
        assertEquals("8765 · Python · http://127.0.0.1:8765", observedPortLabel(ObservedPort(8765, "Python", "http://127.0.0.1:8765")))
        assertEquals("20001 · java", observedPortLabel(ObservedPort(20001, "java")))
        assertEquals("5580", observedPortLabel(ObservedPort(5580)))
    }
}
