package dev.taxilane.infrastructure

import dev.taxilane.domain.io.EnvironmentStateStore
import dev.taxilane.domain.io.PortProbe
import dev.taxilane.domain.io.WorktreeReservations
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.ReleaseRecord
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

class NioEnvironmentStateStore(
    private val machineDirectory: Path,
) : EnvironmentStateStore {

    private val json = Json { prettyPrint = true }

    override fun readPorts(adminDirectory: String): Map<String, Int> {
        val ports = readState(Path.of(adminDirectory))[PORTS_FIELD] as? JsonObject ?: return emptyMap()
        return ports.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.intOrNull?.let { key to it } }.toMap()
    }

    override fun writePorts(adminDirectory: String, ports: Map<String, Int>) =
        writeField(adminDirectory, PORTS_FIELD, ports.mapValues { JsonPrimitive(it.value) })

    override fun readResources(adminDirectory: String): Map<String, String> {
        val resources = readState(Path.of(adminDirectory))[RESOURCES_FIELD] as? JsonObject ?: return emptyMap()
        return resources.mapNotNull { (key, value) ->
            (value as? JsonPrimitive)?.stringOrNull()?.let { key to it }
        }.toMap()
    }

    override fun writeResources(adminDirectory: String, resources: Map<String, String>) =
        writeField(adminDirectory, RESOURCES_FIELD, resources.mapValues { JsonPrimitive(it.value) })

    override fun readLastUsed(adminDirectory: String): Map<String, Long> {
        val times = readState(Path.of(adminDirectory))[LAST_USED_FIELD] as? JsonObject ?: return emptyMap()
        return times.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.longOrNull?.let { key to it } }.toMap()
    }

    override fun writeLastUsed(adminDirectory: String, lastUsed: Map<String, Long>) =
        writeField(adminDirectory, LAST_USED_FIELD, lastUsed.mapValues { JsonPrimitive(it.value) })

    override fun readLeases(adminDirectory: String): Map<String, Long> {
        val times = readState(Path.of(adminDirectory))[LEASES_FIELD] as? JsonObject ?: return emptyMap()
        return times.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.longOrNull?.let { key to it } }.toMap()
    }

    override fun writeLeases(adminDirectory: String, leases: Map<String, Long>) =
        writeField(adminDirectory, LEASES_FIELD, leases.mapValues { JsonPrimitive(it.value) })

    override fun readReleases(adminDirectory: String): Map<String, ReleaseRecord> {
        val records = readState(Path.of(adminDirectory))[RELEASES_FIELD] as? JsonObject ?: return emptyMap()
        return records.mapNotNull { (key, value) ->
            val record = value as? JsonObject ?: return@mapNotNull null
            val releasedAt = (record[RELEASED_AT_FIELD] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val forWorktree = (record[FOR_WORKTREE_FIELD] as? JsonPrimitive)?.stringOrNull() ?: return@mapNotNull null
            val previous = (record[PREVIOUS_FIELD] as? JsonPrimitive)?.stringOrNull()
            key to ReleaseRecord(releasedAt, forWorktree, previous)
        }.toMap()
    }

    override fun writeReleases(adminDirectory: String, releases: Map<String, ReleaseRecord>) =
        writeField(
            adminDirectory,
            RELEASES_FIELD,
            releases.mapValues { (_, record) ->
                JsonObject(
                    buildMap {
                        put(RELEASED_AT_FIELD, JsonPrimitive(record.releasedAt))
                        put(FOR_WORKTREE_FIELD, JsonPrimitive(record.forWorktree))
                        record.previous?.let { put(PREVIOUS_FIELD, JsonPrimitive(it)) }
                    },
                )
            },
        )

    override fun reservationsOnMachine(commonDirectory: String): List<WorktreeReservations> =
        machineAdminDirectories(commonDirectory).map { admin ->
            WorktreeReservations(admin, readPorts(admin), readResources(admin), readLastUsed(admin), readLeases(admin), readReleases(admin))
        }

    override fun reservedPortsOnMachine(commonDirectory: String): Set<Int> =
        machineAdminDirectories(commonDirectory).flatMap { readPorts(it).values }.toSet()

    override fun recordedResourcesOnMachine(commonDirectory: String, key: String): Set<String> =
        machineAdminDirectories(commonDirectory).mapNotNull { readResources(it)[key] }.toSet()

    private fun writeField(adminDirectory: String, field: String, values: Map<String, JsonElement>) {
        val file = stateFile(Path.of(adminDirectory))
        val state = readState(Path.of(adminDirectory))
        val updated = if (values.isEmpty()) JsonObject(state - field) else JsonObject(state + (field to JsonObject(values)))
        if (updated.isEmpty()) Files.deleteIfExists(file) else writeAtomically(file, updated)
        Files.deleteIfExists(legacyStateFile(Path.of(adminDirectory)))
        val indexed = readIndex()
        val normalized = Path.of(adminDirectory).toAbsolutePath().normalize().toString()
        writeIndex(if (file.exists()) indexed + normalized else indexed - normalized)
    }

    private fun machineAdminDirectories(commonDirectory: String): List<String> {
        val indexed = readIndex()
        val live = indexed.filter { stateFile(Path.of(it)).exists() || legacyStateFile(Path.of(it)).exists() }.toSet()
        if (live != indexed) writeIndex(live)
        return (repositoryAdminDirectories(Path.of(commonDirectory)).map { it.toAbsolutePath().normalize().toString() } + live)
            .distinct()
    }

    override fun <T> withLock(block: () -> T): T {
        if (processLock.isHeldByCurrentThread) return block()
        return processLock.withLock {
            Files.createDirectories(machineDirectory)
            FileChannel.open(
                machineDirectory.resolve(LOCK_FILE_NAME),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
            ).use { channel ->
                channel.lock().use { block() }
            }
        }
    }

    private fun repositoryAdminDirectories(common: Path): List<Path> {
        val linked = common.resolve("worktrees")
            .takeIf { it.isDirectory() }
            ?.let { folder -> folder.listDirectoryEntries().filter { it.isDirectory() } }
            .orEmpty()
        return listOf(common) + linked
    }

    private fun stateFile(adminDirectory: Path): Path = adminDirectory.resolve(STATE_FILE_NAME)

    private fun legacyStateFile(adminDirectory: Path): Path = adminDirectory.resolve(LegacyNames.ENVIRONMENT_STATE)

    private fun readState(adminDirectory: Path): JsonObject =
        readObject(stateFile(adminDirectory).takeIf { it.exists() } ?: legacyStateFile(adminDirectory))

    private fun indexFile(): Path = machineDirectory.resolve(INDEX_FILE_NAME)

    private fun readIndex(): Set<String> {
        val entries = readObject(indexFile())[WORKTREES_FIELD] as? JsonArray ?: return emptySet()
        return entries.mapNotNull { (it as? JsonPrimitive)?.stringOrNull() }.toSet()
    }

    private fun writeIndex(entries: Set<String>) {
        if (entries == readIndex()) return
        Files.createDirectories(machineDirectory)
        writeAtomically(indexFile(), JsonObject(mapOf(WORKTREES_FIELD to JsonArray(entries.sorted().map(::JsonPrimitive)))))
    }

    private fun readObject(file: Path): JsonObject {
        if (!file.exists()) return JsonObject(emptyMap())
        return try {
            Json.parseToJsonElement(file.readText()) as? JsonObject ?: JsonObject(emptyMap())
        } catch (error: SerializationException) {
            JsonObject(emptyMap())
        }
    }

    private fun writeAtomically(file: Path, content: JsonObject) {
        val tempFile = Files.createTempFile(file.parent, ".${file.fileName}", ".tmp")
        Files.writeString(tempFile, json.encodeToString(JsonElement.serializer(), content) + "\n")
        Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        const val STATE_FILE_NAME = "taxilane-env.json"
        const val INDEX_FILE_NAME = "reservations.json"
        const val LOCK_FILE_NAME = "reservations.lock"
        private const val PORTS_FIELD = "ports"
        private const val RESOURCES_FIELD = "resources"
        private const val LAST_USED_FIELD = "lastUsed"
        private const val LEASES_FIELD = "leases"
        private const val RELEASES_FIELD = "releases"
        private const val RELEASED_AT_FIELD = "releasedAt"
        private const val FOR_WORKTREE_FIELD = "forWorktree"
        private const val PREVIOUS_FIELD = "previous"
        private const val WORKTREES_FIELD = "worktrees"
        private val processLock = ReentrantLock()
    }
}

class SocketPortProbe : PortProbe {

    override fun isFree(port: Int): Boolean =
        canBind(InetSocketAddress(port)) && canBind(InetSocketAddress(InetAddress.getLoopbackAddress(), port))

    private fun canBind(address: InetSocketAddress): Boolean = try {
        ServerSocket().use { socket ->
            socket.reuseAddress = false
            socket.bind(address)
            true
        }
    } catch (error: IOException) {
        false
    }
}
