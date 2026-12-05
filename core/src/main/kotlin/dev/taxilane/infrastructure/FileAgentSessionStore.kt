package dev.taxilane.infrastructure

import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.MULTIREPO_FILE_NAME
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

class FileAgentSessionStore(
    private val folderStore: Path,
) : AgentSessionStore {

    override fun write(worktreePath: String, record: AgentSessionRecord) {
        val directory = sessionsDirectory(worktreePath) ?: return
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".${record.sessionId}", ".tmp")
        Files.writeString(temporary, encode(record))
        Files.move(temporary, directory.resolve(fileName(record.sessionId)), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        legacySessionsDirectory(worktreePath)?.let { Files.deleteIfExists(it.resolve(fileName(record.sessionId))) }
    }

    override fun remove(worktreePath: String, sessionId: String) {
        val directory = sessionsDirectory(worktreePath) ?: return
        Files.deleteIfExists(directory.resolve(fileName(sessionId)))
        legacySessionsDirectory(worktreePath)?.let { Files.deleteIfExists(it.resolve(fileName(sessionId))) }
    }

    override fun list(worktreePath: String): List<AgentSessionRecord> {
        val current = recordsIn(sessionsDirectory(worktreePath))
        val legacy = recordsIn(legacySessionsDirectory(worktreePath)).filter { old -> current.none { it.sessionId == old.sessionId } }
        return current + legacy
    }

    private fun recordsIn(directory: Path?): List<AgentSessionRecord> {
        if (directory == null || !directory.isDirectory()) return emptyList()
        return directory.listDirectoryEntries("*$EXTENSION").mapNotNull { file -> runCatching { decode(file.readText()) }.getOrNull() }
    }

    private fun legacySessionsDirectory(worktreePath: String): Path? =
        gitDirectory(Path.of(worktreePath))?.let { it.resolve(LegacyNames.GIT_FOLDER).resolve(SESSIONS) }

    private fun sessionsDirectory(worktreePath: String): Path? {
        val worktree = Path.of(worktreePath)
        gitDirectory(worktree)?.let { return it.resolve(FOLDER).resolve(SESSIONS) }
        if (listOf(MULTIREPO_FILE_NAME, LegacyNames.MULTIREPO_DECLARATION).none { worktree.resolve(it).isRegularFile() }) return null
        return folderStore.resolve(folderKey(worktree))
    }

    private fun folderKey(folder: Path): String {
        val canonical = folder.toRealPath().toString()
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray()).joinToString("") { "%02x".format(it) }.take(KEY_LENGTH)
    }

    private fun gitDirectory(worktree: Path): Path? {
        val dotGit = worktree.resolve(".git")
        return when {
            dotGit.isDirectory() -> dotGit
            dotGit.isRegularFile() -> dotGit.readText().lineSequence()
                .firstOrNull { it.startsWith(GITDIR_PREFIX) }
                ?.let { line -> worktree.resolve(line.removePrefix(GITDIR_PREFIX).trim()).normalize().takeIf { it.exists() } }
            else -> null
        }
    }

    private fun fileName(sessionId: String) = sessionId.replace(UNSAFE, "_") + EXTENSION

    private fun encode(record: AgentSessionRecord): String = buildJsonObject {
        put("sessionId", record.sessionId)
        put("agent", record.agent)
        put("state", record.state.name.lowercase())
        put("updatedAt", record.updatedAt)
        put("transcriptPath", record.transcriptPath)
        put("pid", record.pid)
    }.toString()

    private fun decode(text: String): AgentSessionRecord? {
        val json = Json.parseToJsonElement(text) as? JsonObject ?: return null
        val state = json.string("state")?.let { name -> AgentState.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }
        return AgentSessionRecord(
            sessionId = json.string("sessionId") ?: return null,
            agent = json.string("agent") ?: return null,
            state = state ?: return null,
            updatedAt = (json["updatedAt"] as? JsonPrimitive)?.longOrNull ?: return null,
            transcriptPath = json.string("transcriptPath"),
            pid = (json["pid"] as? JsonPrimitive)?.longOrNull,
        )
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.stringOrNull()

    private companion object {
        const val KEY_LENGTH = 24
        const val FOLDER = "taxilane"
        const val SESSIONS = "agent-sessions"
        const val EXTENSION = ".json"
        const val GITDIR_PREFIX = "gitdir:"
        private val UNSAFE = Regex("[^A-Za-z0-9_.-]")
    }
}
