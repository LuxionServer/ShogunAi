package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.io.OrcaWorkspaceStore
import app.luxion.shogunai.domain.model.OrcaBoardMemory
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists
import kotlin.io.path.readText

class JsonOrcaWorkspaceStore(
    private val storagePath: Path,
) : OrcaWorkspaceStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    override fun workspacesRoot(): String? = read().workspacesRoot

    override fun remember(workspacesRoot: String) {
        LocalFileLock.withLock(storagePath) {
            val current = read()
            if (current.workspacesRoot != workspacesRoot) write(current.copy(workspacesRoot = workspacesRoot))
        }
    }

    override fun boardMemory(): OrcaBoardMemory = read().let { OrcaBoardMemory(it.boardStatuses, it.boardLookups) }

    override fun rememberBoard(changes: OrcaBoardMemory, keepOnly: Set<String>?) {
        LocalFileLock.withLock(storagePath) {
            val current = read()
            val stored = OrcaBoardMemory(current.boardStatuses, current.boardLookups)
            val memory = stored.merged(changes, keepOnly)
            if (memory != stored) write(current.copy(boardStatuses = memory.statuses, boardLookups = memory.lookups))
        }
    }

    private fun read(): Store {
        if (!storagePath.exists()) return Store()
        val text = runCatching { storagePath.readText() }.getOrDefault("")
        if (text.isBlank()) return Store()
        return try {
            json.decodeFromString<Store>(text)
        } catch (_: SerializationException) {
            Store()
        } catch (_: IllegalArgumentException) {
            Store()
        }
    }

    private fun write(store: Store) {
        Files.createDirectories(storagePath.parent)
        val tempFile = Files.createTempFile(storagePath.parent, "orca", ".json.tmp")
        Files.writeString(tempFile, json.encodeToString(Store.serializer(), store))
        Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    @Serializable
    internal data class Store(
        val workspacesRoot: String? = null,
        val boardStatuses: Map<String, String> = emptyMap(),
        val boardLookups: Map<String, Long> = emptyMap(),
    )
}
