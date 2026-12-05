package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.EMULATOR_PORT_KEY
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.emulatorSerial
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.delay

data class PendingAvdDeletion(val names: List<String> = emptyList(), val serial: String? = null, val failure: WorktreeError? = null)

data class AvdDeletion(val deleted: List<String> = emptyList(), val failures: List<WorktreeError> = emptyList())

class WorktreeAvdRemoval(
    private val provisioningSource: RepositoryProvisioningSource,
    private val sdk: AndroidSdk,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val stopEmulator: StopWorktreeEmulatorUseCase,
    private val pause: suspend (Long) -> Unit = { delay(it) },
    private val pollIntervalMs: Long = POLL_INTERVAL_MS,
    private val exitTimeoutMs: Long = EXIT_TIMEOUT_MS,
) {

    fun avdsOf(config: ProjectConfig, worktreePath: String): List<String> =
        if (provisioningSource.read(config.baseRepositoryPath).providers.emulator == null) emptyList() else sdk.worktreeAvds(worktreePath)

    suspend fun beforeRemoving(config: ProjectConfig, worktreePath: String): PendingAvdDeletion =
        runSuspendCatching { avdsOf(config, worktreePath) }.fold(
            onSuccess = { names -> PendingAvdDeletion(names, names.takeIf { it.isNotEmpty() }?.let { serialOf(config, worktreePath) }) },
            onFailure = { error ->
                PendingAvdDeletion(failure = error as? WorktreeError ?: AvdFailure(AvdProblem.ListFailed(worktreePath, error.toString())))
            },
        )

    suspend fun delete(config: ProjectConfig, pending: PendingAvdDeletion): AvdDeletion {
        pending.failure?.let { return AvdDeletion(failures = listOf(it)) }
        if (pending.names.isEmpty()) return AvdDeletion()
        pending.serial?.let { serial -> stopAndWait(config, serial)?.let { return AvdDeletion(failures = listOf(it)) } }
        val deleted = mutableListOf<String>()
        val failures = mutableListOf<WorktreeError>()
        pending.names.forEach { name ->
            try {
                sdk.deleteAvd(name)
                deleted += name
            } catch (error: WorktreeError) {
                failures += error
            }
        }
        return AvdDeletion(deleted, failures)
    }

    private suspend fun serialOf(config: ProjectConfig, worktreePath: String): String? {
        val environment = resolveEnvironment(config.baseRepositoryPath, worktreePath, reserve = false).getOrNull() ?: return null
        return environment.ports[EMULATOR_PORT_KEY]?.let(::emulatorSerial)
    }

    private suspend fun stopAndWait(config: ProjectConfig, serial: String): WorktreeError? =
        runSuspendCatching {
            stopEmulator.stopSerials(config, listOf(serial))
            val location = sdk.locate(config.baseRepositoryPath)
            var waited = 0L
            while (serial in sdk.deviceStates(location, setOf(serial))) {
                if (waited >= exitTimeoutMs) throw WorktreeError.EmulatorDidNotExit(serial, serial.removePrefix("emulator-").toInt())
                pause(pollIntervalMs)
                waited += pollIntervalMs
            }
        }.exceptionOrNull()?.let { it as? WorktreeError ?: AvdFailure(AvdProblem.EmulatorNotStopped(serial, it.toString())) }

    companion object {
        const val POLL_INTERVAL_MS = 1_000L
        const val EXIT_TIMEOUT_MS = 30_000L
    }
}
