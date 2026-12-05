package dev.taxilane.domain

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.CustomPoolLeaseStore
import dev.taxilane.domain.model.CustomPool
import dev.taxilane.domain.model.CustomPoolLease
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.parsePoolTemplate
import dev.taxilane.domain.usecase.CustomPoolLedger
import dev.taxilane.domain.usecase.ReleaseCustomPoolUseCase
import dev.taxilane.domain.usecase.WorktreeGitDirectories
import java.time.Duration

val dbPool = CustomPool(
    "db",
    1,
    listOf(parsePoolTemplate("./scripts/db-up.sh"), parsePoolTemplate("\${slot}")),
    listOf(parsePoolTemplate("./scripts/db-down.sh"), parsePoolTemplate("\${slot}")),
)

fun customPoolRelease(
    repositoryPath: String,
    executor: ShellCommandExecutor,
    leases: CustomPoolLeaseStore,
    queue: FakeDeviceWaitQueue = FakeDeviceWaitQueue(),
) = ReleaseCustomPoolUseCase(
    CustomPoolLedger(
        FakeRepositoryProvisioningSource(mapOf(repositoryPath to RepositoryProvisioning(pools = listOf(dbPool)))),
        FakeRepositoryTrust(approvesEverything = true),
        leases,
        FakeEnvironmentStateStore(),
        queue,
        FakeProcessLiveness(),
        { path -> WorktreeGitDirectories("$repositoryPath/.git/worktrees/${path.substringAfterLast('/')}", "$repositoryPath/.git") },
        { repositoryPath },
        executor,
        { true },
        { Duration.ofMinutes(20) },
        sleep = {},
    ),
)

fun dbLease(repositoryPath: String, worktreePath: String, slot: Int = 1) = CustomPoolLease(
    "$repositoryPath/.git",
    repositoryPath,
    "db",
    slot,
    "$repositoryPath/.git/worktrees/${worktreePath.substringAfterLast('/')}",
    worktreePath,
    0L,
    0L,
)
