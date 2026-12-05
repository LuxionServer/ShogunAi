package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.WorkspaceSetting
import dev.taxilane.domain.model.WorktreeError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.junit.Assume.assumeTrue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonMultirepoSourceTest {

    private val home = createTempDirectory("json-multirepo-source-test")
    private val folder = home.resolve("product").also { Files.createDirectories(it) }
    private val registry = home.resolve(".taxilane/multirepos.json")
    private val source = JsonMultirepoSource(registry)

    @AfterTest
    fun tearDown() {
        home.toFile().deleteRecursively()
    }

    @Test
    fun `writes and reads a declaration with relative and absolute paths and an agent`() {
        val declaration = MultirepoDeclaration(
            repos = mapOf("app" to "product-app", "backend" to "/src/backend"),
            worktreesRoot = "../product-worktrees",
            defaultRepos = listOf("app"),
            agent = AgentLaunchConfig(agentCommand = "claude"),
        )

        source.write(folder.toString(), declaration)

        assertEquals(declaration, source.read(folder.toString()))
        assertTrue(folder.resolve(".taxilane-multirepo.json").readText().contains("\"worktreesRoot\": \"../product-worktrees\""))
    }

    @Test
    fun `shared variables round trip unchanged`() {
        folder.resolve(".taxilane-multirepo.json").writeText(
            """{"repos": {"app": "product-app", "api": "product-api"}, "worktreesRoot": "../w",
               "env": {"app": {"API_URL": "http://localhost:${'$'}{port:api.http}"}}}""",
        )
        val declaration = source.read(folder.toString())!!

        source.write(folder.toString(), declaration.copy(defaultRepos = listOf("app")))

        assertEquals(declaration.env, source.read(folder.toString())?.env)
        assertEquals(mapOf("app" to mapOf("API_URL" to "http://localhost:${'$'}{port:api.http}")), declaration.env?.byAlias)
        assertTrue(folder.resolve(".taxilane-multirepo.json").readText().contains("\"API_URL\": \"http://localhost:${'$'}{port:api.http}\""))
    }

    @Test
    fun `shared variables of the wrong type are read as problems naming them`() {
        folder.resolve(".taxilane-multirepo.json").writeText(
            """{"repos": {"app": "product-app"}, "worktreesRoot": "../w", "env": {"app": {"PORT": 3000}, "api": "x"}}""",
        )

        assertEquals(listOf("env.app.PORT must be a string", "env.api must be an object"), source.read(folder.toString())?.env?.problems)
    }

    @Test
    fun `the workspace field round trips as absent, false or an object and keeps the other fields`() {
        val base = MultirepoDeclaration(repos = mapOf("app" to "product-app"), worktreesRoot = "../product-worktrees")
        listOf(null, WorkspaceSetting(enabled = false), WorkspaceSetting(), WorkspaceSetting(alias = "docs-root", default = true)).forEach { setting ->
            val declaration = base.copy(workspace = setting)

            source.write(folder.toString(), declaration)

            assertEquals(declaration, source.read(folder.toString()))
        }
        source.write(folder.toString(), base.copy(workspace = WorkspaceSetting(enabled = false)))
        assertTrue(folder.resolve(".taxilane-multirepo.json").readText().contains("\"workspace\": false"))
        source.write(folder.toString(), base.copy(workspace = WorkspaceSetting(default = true)))
        assertTrue(folder.resolve(".taxilane-multirepo.json").readText().contains("\"default\": true"))
    }

    @Test
    fun `an invalid workspace field names the file`() {
        folder.resolve(".taxilane-multirepo.json").writeText("""{"worktreesRoot": "../w", "workspace": "yes"}""")

        assertFailsWith<WorktreeError.InvalidMultirepo> { source.read(folder.toString()) }
    }

    @Test
    fun `a folder without a declaration has none`() {
        assertNull(source.read(folder.toString()))
    }

    @Test
    fun `invalid JSON names the file`() {
        folder.resolve(".taxilane-multirepo.json").writeText("{ not json")

        val error = assertFailsWith<WorktreeError.InvalidMultirepo> { source.read(folder.toString()) }

        assertTrue(error.path.endsWith(".taxilane-multirepo.json"))
    }

    @Test
    fun `unknown keys are ignored`() {
        folder.resolve(".taxilane-multirepo.json").writeText("""{ "repos": { "app": "product-app" }, "worktreesRoot": "../w", "future": 1 }""")

        assertEquals(mapOf("app" to "product-app"), source.read(folder.toString())?.repos)
    }

    @Test
    fun `remembers and forgets folders in a file of its own`() {
        source.remember(folder.toString())
        source.remember(folder.toString())

        assertEquals(listOf(folder.toString()), source.knownFolders())
        assertTrue(registry.readText().contains("multirepos"))

        source.forget(folder.toString())

        assertEquals(emptyList(), source.knownFolders())
    }

    @Test
    fun `delete removes only the declaration`() {
        source.write(folder.toString(), MultirepoDeclaration(worktreesRoot = "../w"))

        source.delete(folder.toString())

        assertFalse(folder.resolve(".taxilane-multirepo.json").exists())
        assertTrue(folder.exists())
    }

    @Test
    fun `an unreadable registry reads as empty`() {
        Files.createDirectories(registry.parent)
        registry.writeText("garbage")

        assertEquals(emptyList(), source.knownFolders())
    }

    @Test
    fun `a declared name round trips and an absent one isn't written`() {
        val declaration = MultirepoDeclaration(repos = mapOf("app" to "product-app"), worktreesRoot = "../product-worktrees", name = "Product")

        source.write(folder.toString(), declaration)
        assertEquals(declaration, source.read(folder.toString()))
        assertTrue(folder.resolve(".taxilane-multirepo.json").readText().contains("\"name\": \"Product\""))

        source.write(folder.toString(), declaration.copy(name = null))
        assertFalse(folder.resolve(".taxilane-multirepo.json").readText().contains("\"name\""))
    }

    @Test
    fun `approves a subject for one folder only`() {
        val other = home.resolve("other").also { Files.createDirectories(it) }
        source.remember(folder.toString())

        source.approve(folder.toString(), "subject-a")

        assertTrue(source.isApproved(folder.toString(), "subject-a"))
        assertFalse(source.isApproved(folder.toString(), "subject-b"))
        assertFalse(source.isApproved(other.toString(), "subject-a"))
        assertFalse(registry.readText().contains("subject-a"))
    }

    @Test
    fun `keeps the multirepo agent locally`() {
        val agent = AgentLaunchConfig(name = "Codex", agentCommand = "codex --full-auto", useHeadroom = false)

        source.setAgent(folder.toString(), agent)

        assertEquals(agent, source.agent(folder.toString()))
        assertNull(source.read(folder.toString()))
    }

    @Test
    fun `writes the local agent's headroom option even when it is the default`() {
        source.setAgent(folder.toString(), AgentLaunchConfig(agentCommand = "codex"))

        val local = Json.parseToJsonElement(registry.readText()).jsonObject["local"]!!.jsonObject.values.single().jsonObject
        assertEquals(JsonPrimitive(false), local["agent"]!!.jsonObject["useHeadroom"])
        assertEquals(AgentLaunchConfig(agentCommand = "codex", useHeadroom = false), source.agent(folder.toString()))
    }

    @Test
    fun `forgetting drops the approval and the agent`() {
        source.remember(folder.toString())
        source.approve(folder.toString(), "subject")
        source.setAgent(folder.toString(), AgentLaunchConfig(agentCommand = "codex"))

        source.forget(folder.toString())
        source.remember(folder.toString())

        assertFalse(source.isApproved(folder.toString(), "subject"))
        assertNull(source.agent(folder.toString()))
    }

    @Test
    fun `a registry from an earlier version keeps its folders and has nothing approved`() {
        Files.createDirectories(registry.parent)
        registry.writeText("""{"multirepos": [${jsonString(folder.resolve(".taxilane-multirepo.json").toString())}]}""")

        assertEquals(listOf(folder.toString()), source.knownFolders())
        assertFalse(source.isApproved(folder.toString(), "subject"))

        source.approve(folder.toString(), "subject")

        assertEquals(listOf(folder.toString()), source.knownFolders())
        assertTrue(source.isApproved(folder.toString(), "subject"))
    }

    @Test
    fun `a malformed local entry doesn't hide the known folders`() {
        Files.createDirectories(registry.parent)
        val key = jsonString(folder.resolve(".taxilane-multirepo.json").toString())
        registry.writeText("""{"multirepos": [$key], "local": {$key: "garbage"}}""")

        assertEquals(listOf(folder.toString()), source.knownFolders())
        assertNull(source.agent(folder.toString()))
    }

    @Test
    fun `the registry is readable only by the user`() {
        source.remember(folder.toString())

        val permissions = runCatching { Files.getPosixFilePermissions(registry) }.getOrNull() ?: return
        assertEquals(PosixFilePermissions.fromString("rw-------"), permissions)
    }

    private fun jsonString(value: String) = JsonPrimitive(value).toString()

    @Test
    fun `a declaration that can't be read is invalid`() {
        assumeTrue(home.fileSystem.supportedFileAttributeViews().contains("posix"))
        source.write(folder.toString(), MultirepoDeclaration(worktreesRoot = "../product-worktrees"))
        val file = folder.resolve(".taxilane-multirepo.json")
        Files.setPosixFilePermissions(file, emptySet())
        try {
            assertFailsWith<WorktreeError.InvalidMultirepo> { source.read(folder.toString()) }
        } finally {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"))
        }
    }

    @Test
    fun `blank or relative folders have no declaration`() {
        assertNull(source.read(" "))
        assertNull(source.read("product"))
    }

    @Test
    fun `registered entries at the root are kept as they are`() {
        Files.createDirectories(registry.parent)
        registry.writeText("""{"multirepos":["root.json"]}""")

        assertEquals(listOf("root.json"), source.knownFolders())
    }

    @Test
    fun `a blank or unreadable registry reads as empty`() {
        Files.createDirectories(registry.parent)
        registry.writeText(" ")
        assertEquals(emptyList(), source.knownFolders())

        Files.delete(registry)
        Files.createDirectories(registry)
        assertEquals(emptyList(), source.knownFolders())
    }

    @Test
    fun `an unreadable registry is kept before the next write replaces it`() {
        Files.createDirectories(registry.parent)
        registry.writeText("garbage")

        source.remember(folder.toString())

        val kept = Files.list(registry.parent).use { entries -> entries.toList() }.single { it.fileName.toString().startsWith("multirepos.json.unreadable-") }
        assertEquals("garbage", kept.readText())
        assertEquals(listOf(folder.toString()), source.knownFolders())
    }

    @Test
    fun `a registry from a newer version can't be changed`() {
        Files.createDirectories(registry.parent)
        registry.writeText("""{"schemaVersion": 2, "multirepos": []}""")

        assertFailsWith<WorktreeError.LocalFileFromNewerVersion> { source.remember(folder.toString()) }
        assertEquals(emptyList(), source.knownFolders())
    }

    private val legacyDeclaration = folder.resolve(".shogunai-multirepo.json")

    @Test
    fun `a declaration under the ShogunAi name is read until it's written again`() {
        legacyDeclaration.writeText("""{"repos": {"app": "product-app"}, "worktreesRoot": "../w"}""")

        assertTrue(source.readsLegacyName(folder.toString()))
        val declaration = source.read(folder.toString())!!
        assertEquals(mapOf("app" to "product-app"), declaration.repos)

        source.write(folder.toString(), declaration)

        assertFalse(legacyDeclaration.exists())
        assertTrue(folder.resolve(".taxilane-multirepo.json").exists())
        assertFalse(source.readsLegacyName(folder.toString()))
    }

    @Test
    fun `deleting removes the declaration under either name`() {
        legacyDeclaration.writeText("{}")
        folder.resolve(".taxilane-multirepo.json").writeText("{}")

        source.delete(folder.toString())

        assertFalse(legacyDeclaration.exists())
        assertNull(source.read(folder.toString()))
    }

    @Test
    fun `a registry written by ShogunAi keeps its folders and approvals`() {
        Files.createDirectories(registry.parent)
        val key = jsonString(legacyDeclaration.toString())
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest("subject".toByteArray()).joinToString("") { "%02x".format(it) }
        registry.writeText("""{"multirepos": [$key], "local": {$key: {"approved": "$digest"}}}""")

        assertEquals(listOf(folder.toString()), source.knownFolders())
        assertTrue(source.isApproved(folder.toString(), "subject"))
        source.forget(folder.toString())
        assertEquals(emptyList(), source.knownFolders())
    }
}
