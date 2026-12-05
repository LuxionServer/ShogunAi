package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.EnvironmentStateStore
import dev.taxilane.domain.model.EMULATOR_PORT_KEY
import dev.taxilane.domain.model.IOS_SIMULATOR_KEY
import dev.taxilane.domain.model.ReleaseRecord
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.runSuspendCatching

class ReadReleaseRecordUseCase(
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val stateStore: EnvironmentStateStore,
) {
    suspend operator fun invoke(worktreePath: String, kind: ResourceKind): ReleaseRecord? {
        val key = when (kind) {
            ResourceKind.EMULATOR -> EMULATOR_PORT_KEY
            ResourceKind.IOS_SIMULATOR -> IOS_SIMULATOR_KEY
            ResourceKind.GRADLE_DAEMON -> return null
        }
        val admin = runSuspendCatching { resolveEnvironment.directoriesOf(worktreePath).admin }.getOrNull() ?: return null
        return stateStore.readReleases(admin)[key]
    }
}
