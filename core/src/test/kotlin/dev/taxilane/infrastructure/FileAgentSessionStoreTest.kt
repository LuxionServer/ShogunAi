package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileAgentSessionStoreTest {

    private val root: Path = Files.createTempDirectory("agent-sessions")
    private val main: Path = root.resolve("main-repo")
    private val linked: Path = root.resolve("TASK-1")
    private val store = FileAgentSessionStore(root.resolve("folder-sessions"))

    init {
        Files.createDirectories(main)
        git(main, "init", "-q", "-b", "main")
        git(main, "-c", "user.name=Dev", "-c", "user.email=dev@example.com", "commit", "-q", "--allow-empty", "-m", "initial")
        git(main, "worktree", "add", "-q", linked.toString(), "-b", "feature/TASK-1")
    }

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    private fun git(directory: Path, vararg args: String): String {
        val process = ProcessBuilder(listOf("git") + args).directory(directory.toFile()).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { "git ${args.joinToString(" ")} failed: $output" }
        return output
    }

    private fun record(id: String, state: AgentState = AgentState.WORKING, pid: Long? = 4242) =
        AgentSessionRecord(id, "claude", state, 1_000L, "/home/dev/.claude/projects/t.jsonl", pid)

    @Test
    fun `writes and lists records of a linked worktree under its own git directory`() {
        store.write(linked.toString(), record("s1", AgentState.BLOCKED))
        store.write(linked.toString(), record("s2"))

        assertEquals(
            setOf(record("s1", AgentState.BLOCKED), record("s2")),
            store.list(linked.toString()).toSet(),
        )
        val gitDirectory = Path.of(git(linked, "rev-parse", "--absolute-git-dir").trim())
        assertTrue(gitDirectory.resolve("taxilane/agent-sessions/s1.json").exists())
    }

    @Test
    fun `writes and lists records of the main worktree`() {
        store.write(main.toString(), record("s1"))

        assertEquals(listOf(record("s1")), store.list(main.toString()))
        assertTrue(main.resolve(".git/taxilane/agent-sessions").isDirectory())
        assertEquals(emptyList(), store.list(linked.toString()))
    }

    @Test
    fun `writing again replaces the record of the session`() {
        store.write(main.toString(), record("s1", AgentState.WORKING))
        store.write(main.toString(), record("s1", AgentState.DONE, pid = null))

        assertEquals(listOf(record("s1", AgentState.DONE, pid = null)), store.list(main.toString()))
    }

    @Test
    fun `removes the record of a session`() {
        store.write(main.toString(), record("s1"))
        store.write(main.toString(), record("s2"))

        store.remove(main.toString(), "s1")
        store.remove(main.toString(), "unknown")

        assertEquals(listOf(record("s2")), store.list(main.toString()))
    }

    @Test
    fun `session records stay out of the working tree`() {
        store.write(linked.toString(), record("s1"))
        store.write(main.toString(), record("s2"))

        assertEquals("", git(linked, "status", "--porcelain"))
        assertEquals("", git(main, "status", "--porcelain"))
    }

    @Test
    fun `ignores unreadable records and directories that are not worktrees`() {
        store.write(main.toString(), record("s1"))
        main.resolve(".git/taxilane/agent-sessions/broken.json").toFile().writeText("{")

        assertEquals(listOf(record("s1")), store.list(main.toString()))
        assertEquals(emptyList(), store.list(root.resolve("elsewhere").toString()))
        store.write(root.resolve("elsewhere").toString(), record("s3"))
    }

    private val folderStore: Path = root.resolve("home/.taxilane/agent-sessions")
    private val folderStoreFor = FileAgentSessionStore(folderStore)

    private fun multirepoFolder(name: String = "product"): Path =
        root.resolve(name).also {
            Files.createDirectories(it)
            Files.writeString(it.resolve(".taxilane-multirepo.json"), "{}")
        }

    @Test
    fun `a multirepo folder that is not a repository keeps its records under the home store`() {
        val folder = multirepoFolder()

        folderStoreFor.write(folder.toString(), record("s1", AgentState.BLOCKED))
        folderStoreFor.write(folder.toString(), record("s2"))

        assertEquals(setOf(record("s1", AgentState.BLOCKED), record("s2")), folderStoreFor.list(folder.toString()).toSet())
        assertTrue(folderStore.isDirectory())
        assertTrue(!folder.resolve(".git").exists())

        folderStoreFor.remove(folder.toString(), "s1")

        assertEquals(listOf(record("s2")), folderStoreFor.list(folder.toString()))
    }

    @Test
    fun `two multirepo folders do not share records`() {
        val first = multirepoFolder("first")
        val second = multirepoFolder("second")

        folderStoreFor.write(first.toString(), record("s1"))

        assertEquals(emptyList(), folderStoreFor.list(second.toString()))
    }

    @Test
    fun `a directory that is neither a repository nor a multirepo folder writes nothing`() {
        val plain = root.resolve("plain").also { Files.createDirectories(it) }

        folderStoreFor.write(plain.toString(), record("s1"))

        assertEquals(emptyList(), folderStoreFor.list(plain.toString()))
        assertTrue(!folderStore.exists())
    }

    @Test
    fun `a multirepo folder that is a repository keeps using its git directory`() {
        val folder = multirepoFolder("versioned")
        git(folder, "init", "-q", "-b", "main")

        folderStoreFor.write(folder.toString(), record("s1"))

        assertTrue(folder.resolve(".git/taxilane/agent-sessions").isDirectory())
        assertTrue(!folderStore.exists())
    }

    @Test
    fun `records missing a field or of the wrong shape are skipped`() {
        store.write(main.toString(), record("s1"))
        val sessions = main.resolve(".git/taxilane/agent-sessions")
        listOf(
            "[1]",
            """{"agent":"claude","state":"working","updatedAt":1}""",
            """{"sessionId":"x","state":"working","updatedAt":1}""",
            """{"sessionId":"x","agent":"claude","state":"sleeping","updatedAt":1}""",
            """{"sessionId":"x","agent":"claude","updatedAt":1}""",
            """{"sessionId":"x","agent":"claude","state":"working","updatedAt":"soon"}""",
            """{"sessionId":"x","agent":"claude","state":"working","updatedAt":{}}""",
        ).forEachIndexed { index, text -> sessions.resolve("bad-$index.json").toFile().writeText(text) }
        sessions.resolve("odd.json").toFile().writeText("""{"sessionId":"odd","agent":"claude","state":"working","updatedAt":2,"pid":"x","transcriptPath":3}""")

        assertEquals(setOf("s1", "odd"), store.list(main.toString()).map { it.sessionId }.toSet())
        assertEquals(null, store.list(main.toString()).single { it.sessionId == "odd" }.pid)
    }

    @Test
    fun `a git file without a gitdir line or pointing nowhere is no worktree`() {
        val odd = root.resolve("odd").also { it.toFile().mkdirs() }
        odd.resolve(".git").toFile().writeText("not a pointer")
        val dangling = root.resolve("dangling").also { it.toFile().mkdirs() }
        dangling.resolve(".git").toFile().writeText("gitdir: ../nowhere")

        assertEquals(emptyList(), store.list(odd.toString()))
        assertEquals(emptyList(), store.list(dangling.toString()))
    }

    @Test
    fun `a folder that is neither a worktree nor a multirepo has no records`() {
        val plain = root.resolve("plain").also { Files.createDirectories(it) }
        val noGitdir = root.resolve("no-gitdir").also { Files.createDirectories(it); Files.writeString(it.resolve(".git"), "nothing\n") }
        val lostGitdir = root.resolve("lost-gitdir").also { Files.createDirectories(it); Files.writeString(it.resolve(".git"), "gitdir: ../gone\n") }

        store.remove(plain.toString(), "s1")

        listOf(plain, noGitdir, lostGitdir).forEach { assertEquals(emptyList(), store.list(it.toString())) }
    }

    @Test
    fun `records of the wrong shape are skipped and a pid that isn't a number is unknown`() {
        store.write(main.toString(), record("s1"))
        val directory = main.resolve(".git/taxilane/agent-sessions")
        val base = """{"sessionId":"s9","agent":"claude","state":"working","updatedAt":5"""
        Files.writeString(directory.resolve("array.json"), "[]")
        Files.writeString(directory.resolve("object-pid.json"), "$base,\"pid\":{}}")
        Files.writeString(directory.resolve("text-pid.json"), "$base,\"pid\":\"x\"}")

        val listed = store.list(main.toString())

        assertEquals(listOf(null, null, 4242L), listed.sortedBy { it.sessionId == "s1" }.map { it.pid })
        assertEquals(3, listed.size)
    }

    @Test
    fun `the background marker survives a write and a read`() {
        store.write(linked.toString(), record("s1", AgentState.BACKGROUND))

        assertEquals(listOf(record("s1", AgentState.BACKGROUND)), store.list(linked.toString()))
    }

    @Test
    fun `records written by ShogunAi are listed and moved to the new folder on write`() {
        val gitDirectory = Path.of(git(linked, "rev-parse", "--absolute-git-dir").trim())
        val legacy = gitDirectory.resolve("shogunai/agent-sessions")
        Files.createDirectories(legacy)
        store.write(linked.toString(), record("s1"))
        Files.move(gitDirectory.resolve("taxilane/agent-sessions/s1.json"), legacy.resolve("s1.json"))

        assertEquals(listOf(record("s1")), store.list(linked.toString()))
        store.write(linked.toString(), record("s1", AgentState.BLOCKED))

        assertEquals(listOf(record("s1", AgentState.BLOCKED)), store.list(linked.toString()))
        assertTrue(!legacy.resolve("s1.json").exists())
        store.remove(linked.toString(), "s1")
        assertEquals(emptyList(), store.list(linked.toString()))
    }

    @Test
    fun `a multirepo folder declared under the ShogunAi name keeps its records`() {
        val folder = root.resolve("legacy-product").also {
            Files.createDirectories(it)
            Files.writeString(it.resolve(".shogunai-multirepo.json"), "{}")
        }

        store.write(folder.toString(), record("s1"))

        assertEquals(listOf(record("s1")), store.list(folder.toString()))
    }
}
