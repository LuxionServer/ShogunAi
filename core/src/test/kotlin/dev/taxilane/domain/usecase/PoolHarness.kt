package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDeviceWaitQueue
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.ResourceLimits
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorSettings
import java.time.Duration
import java.time.Instant

class PoolHarness(
    val git: ShellCommandExecutor,
    val source: FakeRepositoryProvisioningSource,
    val store: FakeEnvironmentStateStore = FakeEnvironmentStateStore(),
    val sdk: AndroidSdk = FakeAndroidSdk(),
    val simulators: FakeAppleSimulators = FakeAppleSimulators(),
    val files: FakeFileManager = FakeFileManager(),
    val portProbe: FakePortProbe = FakePortProbe(),
    val simulatorSettings: SimulatorSettings = SimulatorSettings(),
    val daemons: FakeGradleDaemonSource = FakeGradleDaemonSource(),
    val waitQueue: FakeDeviceWaitQueue = FakeDeviceWaitQueue(),
    val liveness: FakeProcessLiveness = FakeProcessLiveness(),
) {
    val settings = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE))
    var now: Instant = Instant.parse("2026-01-01T10:00:00Z")

    fun limit(emulators: Int? = null, simulators: Int? = null, gradleDaemons: Int? = null) {
        settings.settings = ResourceSettings(CapacityProfile.CUSTOM, ResourceLimits(emulators, simulators, gradleDaemons))
    }

    val limits get() = ResolveResourceLimitsUseCase(settings, FakeMachineCapacity())

    val trim get() = TrimGradleDaemonsUseCase(ListGradleDaemonsUseCase(daemons, files), StopGradleDaemonsUseCase(daemons, git), limits)

    val contributions = MachineProviderContributions(simulators, { simulatorSettings }, userHome = "/home/dev")

    val resolve get() = ResolveWorktreeEnvironmentUseCase(git, source, store, portProbe, contributions, trust = FakeRepositoryTrust(approvesEverything = true))

    var agentStates: Map<String, AgentState> = emptyMap()

    val readPool get() = ReadResourcePoolUseCase(
        resolve,
        store,
        files,
        sdk,
        simulators,
        limits,
        ListGradleDaemonsUseCase(daemons, files),
        agentActivity = { agentStates[it] },
        clock = { now },
    )

    val acquire get() = AcquireWorktreeResourceUseCase(
        source,
        resolve,
        WriteEnvironmentFileUseCase(git, files, source),
        store,
        portProbe,
        simulators,
        sdk,
        readPool,
        { requested -> contributions.requesting(requested) },
        waitQueue,
        liveness,
        clock = { now },
        sleep = { pause ->
            pauses += pause
            onPause(pause)
            now = now.plus(pause)
        },
    )

    val pauses = mutableListOf<Duration>()

    var onPause: (Duration) -> Unit = {}
}
