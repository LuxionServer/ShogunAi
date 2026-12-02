package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.model.OrcaBoardMemory
import java.nio.file.Files
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JsonOrcaWorkspaceStoreTest {

    private val folder = Files.createTempDirectory("orca-store")
    private val file = folder.resolve(".shogunai/orca.json")

    @Test
    fun `nothing is remembered at first`() {
        assertNull(JsonOrcaWorkspaceStore(file).workspacesRoot())
    }

    @Test
    fun `a remembered folder is read back by another instance`() {
        JsonOrcaWorkspaceStore(file).remember("/home/dev/orca/workspaces")

        assertEquals("/home/dev/orca/workspaces", JsonOrcaWorkspaceStore(file).workspacesRoot())
    }

    @Test
    fun `an unreadable file remembers nothing`() {
        Files.createDirectories(file.parent)
        file.writeText("{not json")

        assertNull(JsonOrcaWorkspaceStore(file).workspacesRoot())
    }

    @Test
    fun `board statuses and the workspaces folder survive each other's writes`() {
        JsonOrcaWorkspaceStore(file).remember("/home/dev/orca/workspaces")
        JsonOrcaWorkspaceStore(file).rememberBoard(OrcaBoardMemory(mapOf("/projects/worktrees/TASK-1" to "in-review")))
        JsonOrcaWorkspaceStore(file).remember("/home/dev/orca/other")

        val store = JsonOrcaWorkspaceStore(file)
        assertEquals("/home/dev/orca/other", store.workspacesRoot())
        assertEquals(mapOf("/projects/worktrees/TASK-1" to "in-review"), store.boardMemory().statuses)
    }

    @Test
    fun `a file written before board statuses reads with none`() {
        Files.createDirectories(file.parent)
        file.writeText("""{"workspacesRoot": "/home/dev/orca/workspaces"}""")

        assertEquals(OrcaBoardMemory(), JsonOrcaWorkspaceStore(file).boardMemory())
        assertEquals("/home/dev/orca/workspaces", JsonOrcaWorkspaceStore(file).workspacesRoot())
    }

    @Test
    fun `remembering what is already stored writes nothing and a blank or unreadable file remembers nothing`() {
        val store = JsonOrcaWorkspaceStore(file)
        store.remember("/home/dev/workspaces")
        store.rememberBoard(OrcaBoardMemory(mapOf("/w" to "todo"), mapOf("/w" to 5L)))
        val written = Files.getLastModifiedTime(file)

        store.remember("/home/dev/workspaces")
        store.rememberBoard(OrcaBoardMemory(mapOf("/w" to "todo"), mapOf("/w" to 5L)))
        assertEquals(written, Files.getLastModifiedTime(file))

        Files.writeString(file, " ")
        assertNull(store.workspacesRoot())
        Files.delete(file)
        Files.createDirectories(file)
        assertNull(store.workspacesRoot())
    }

    @Test
    fun `remembered entries merge with what another process wrote`() {
        JsonOrcaWorkspaceStore(file).rememberBoard(OrcaBoardMemory(mapOf("/w1" to "todo"), mapOf("/w1" to 1L)))
        JsonOrcaWorkspaceStore(file).rememberBoard(OrcaBoardMemory(mapOf("/w2" to "in-review"), mapOf("/w2" to 2L)))
        JsonOrcaWorkspaceStore(file).rememberBoard(OrcaBoardMemory(mapOf("/w1" to "completed")))

        assertEquals(
            OrcaBoardMemory(mapOf("/w1" to "completed", "/w2" to "in-review"), mapOf("/w1" to 1L, "/w2" to 2L)),
            JsonOrcaWorkspaceStore(file).boardMemory(),
        )
    }

    @Test
    fun `a full sync keeps only the worktrees it names`() {
        val store = JsonOrcaWorkspaceStore(file)
        store.rememberBoard(OrcaBoardMemory(mapOf("/w1" to "todo", "/gone" to "todo"), mapOf("/gone" to 1L)))

        store.rememberBoard(OrcaBoardMemory(lookups = mapOf("/w1" to 3L)), keepOnly = setOf("/w1"))

        assertEquals(OrcaBoardMemory(mapOf("/w1" to "todo"), mapOf("/w1" to 3L)), store.boardMemory())
    }
}
