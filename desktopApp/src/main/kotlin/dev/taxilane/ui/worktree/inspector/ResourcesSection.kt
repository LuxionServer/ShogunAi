package dev.taxilane.ui.worktree.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.HeadlessAppProcess
import dev.taxilane.domain.model.HeadlessAppState
import dev.taxilane.domain.model.ReleaseRecord
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeState
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.domain.model.toLocalClockTime
import dev.taxilane.ui.components.GhostButton
import dev.taxilane.ui.components.InlineProgress
import dev.taxilane.ui.components.InspectorSection
import dev.taxilane.ui.components.ProgressSize
import dev.taxilane.ui.components.Property
import dev.taxilane.ui.components.PropertyList
import dev.taxilane.ui.components.PropertyRow
import dev.taxilane.ui.components.SectionState
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.StatusChip
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DeviceLoss
import dev.taxilane.domain.model.DeviceLossReason
import dev.taxilane.domain.model.DeviceOverview
import dev.taxilane.domain.model.HeldDevice
import dev.taxilane.ui.machine.ConfirmDeviceDialog
import dev.taxilane.ui.machine.DesktopTurnWatch
import dev.taxilane.ui.machine.DeviceWaitPlace
import dev.taxilane.ui.machine.PendingDeviceAction
import dev.taxilane.ui.machine.PhysicalDevicesWatch
import dev.taxilane.ui.machine.ReleaseDesktopTurnDialog
import dev.taxilane.ui.machine.clockTime
import dev.taxilane.ui.theme.TaxilaneTheme
import dev.taxilane.ui.theme.Status
import dev.taxilane.ui.worktree.ProjectWorktrees
import dev.taxilane.ui.worktree.emulatorStateLabel
import dev.taxilane.ui.worktree.formatSize
import dev.taxilane.ui.worktree.simulatorStateLabel
import dev.taxilane.ui.worktree.status
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
fun ResourcesSection(
    worktree: Worktree,
    viewModel: ProjectWorktrees,
    desktopTurn: DesktopTurnWatch,
    physicalDevices: PhysicalDevicesWatch = PhysicalDevicesWatch.NONE,
) {
    val strings = LocalStrings.current
    val path = worktree.path
    val present = !worktree.isPrunable
    val showEmulator = viewModel.isEmulatorRepository && present
    val showSimulator = viewModel.isSimulatorRepository && present
    val showHeadless = viewModel.isHeadlessAppRepository && present
    val showCompose = viewModel.isComposeRepository && present
    val held = desktopTurn.heldBy(path)
    val waiting = desktopTurn.waitOf(path)
    val size = viewModel.sizes[path]
    val devices = physicalDevices.heldBy(path)
    val deviceWaits = physicalDevices.waitsOf(path)
    val deviceLosses = physicalDevices.lossesOf(path)
    val usesDevices = devices.isNotEmpty() || deviceWaits.isNotEmpty() || deviceLosses.isNotEmpty()
    val applies = showEmulator || showSimulator || showHeadless || showCompose || held != null || waiting != null || usesDevices
    InspectorSection(
        id = InspectorSectionId.RESOURCES,
        title = strings.resourcesTitle,
        state = resourcesSectionState(applies, size, worktree),
        summary = size?.let(::formatSize),
        summaryIsData = true,
    ) {
        if (showEmulator) {
            EmulatorRow(
                emulator = viewModel.emulators[path],
                release = viewModel.emulatorReleases[path],
                isStarting = path in viewModel.startingEmulators,
                isStopping = path in viewModel.stoppingEmulators,
                onStart = { viewModel.startEmulator(worktree) },
                onStop = { viewModel.stopEmulator(worktree) },
            )
        }
        if (showSimulator) {
            SimulatorRow(
                simulator = viewModel.simulators[path],
                release = viewModel.simulatorReleases[path],
                isStarting = path in viewModel.startingSimulators,
                isStopping = path in viewModel.stoppingSimulators,
                onStart = { viewModel.startSimulator(worktree) },
                onStop = { viewModel.stopSimulator(worktree) },
            )
        }
        if (showCompose) {
            ComposeRow(
                state = viewModel.composeStates[path],
                unavailable = viewModel.isComposeUnavailable,
                busy = viewModel.composeActivities[path] != null,
                onStart = { viewModel.startComposeServices(worktree) },
                onBuild = { viewModel.buildComposeServices(worktree) },
                onTakeDown = { viewModel.takeDownComposeServices(worktree) },
            )
        }
        if (showHeadless) {
            HeadlessAppRow(
                app = viewModel.headlessApps[path],
                isStopping = path in viewModel.stoppingHeadlessApps,
                onStop = { viewModel.stopHeadlessApp(worktree) },
            )
        }
        DesktopTurnRow(path, desktopTurn)
        if (usesDevices) PhysicalDeviceRows(physicalDevices, devices, deviceWaits, deviceLosses)
        size?.let { PropertyList(listOf(Property(strings.diskTitle, formatSize(it)))) }
    }
}

fun resourcesSectionState(applies: Boolean, size: Long?, worktree: Worktree): SectionState = when {
    applies -> SectionState.Content
    size != null -> SectionState.Content
    worktree.isPrunable -> SectionState.NotApplicable
    else -> SectionState.Loading
}

@Composable
private fun EmulatorRow(
    emulator: WorktreeEmulator?,
    release: ReleaseRecord?,
    isStarting: Boolean,
    isStopping: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val strings = LocalStrings.current
    val state = if (isStarting && emulator?.state != EmulatorState.RUNNING) EmulatorState.BOOTING else emulator?.state ?: EmulatorState.STOPPED
    ResourceRow(strings.emulatorLabel) {
        emulator?.serial?.let { DataValue(it) }
        if (emulator == null && !isStarting) {
            StatusChip(Status.NEUTRAL, strings.notAcquired)
        } else {
            StatusChip(state.status(), emulatorStateLabel(state, strings))
        }
        when {
            isStarting || isStopping -> InlineProgress(size = ProgressSize.Small)
            state == EmulatorState.STOPPED -> GhostButton(onClick = onStart) { Text(strings.startEmulator) }
            else -> GhostButton(onClick = onStop) { Text(strings.stopEmulator) }
        }
    }
    ReleaseNote(emulator == null, release, strings)
}

@Composable
private fun SimulatorRow(
    simulator: WorktreeSimulator?,
    release: ReleaseRecord?,
    isStarting: Boolean,
    isStopping: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val strings = LocalStrings.current
    val state = if (isStarting && simulator?.state != SimulatorState.BOOTED) SimulatorState.BOOTING else simulator?.state ?: SimulatorState.SHUTDOWN
    ResourceRow(strings.simulatorLabel) {
        simulator?.name?.let { DataValue(it) }
        if (simulator == null && !isStarting) {
            StatusChip(Status.NEUTRAL, strings.notAcquired)
        } else {
            StatusChip(state.status(), simulatorStateLabel(state, strings))
        }
        when {
            isStarting || isStopping -> InlineProgress(size = ProgressSize.Small)
            state == SimulatorState.SHUTDOWN -> GhostButton(onClick = onStart) { Text(strings.startSimulator) }
            else -> GhostButton(onClick = onStop) { Text(strings.stopSimulator) }
        }
    }
    ReleaseNote(simulator == null, release, strings)
}

@Composable
private fun ComposeRow(
    state: WorktreeComposeState?,
    unavailable: Boolean,
    busy: Boolean,
    onStart: () -> Unit,
    onBuild: () -> Unit,
    onTakeDown: () -> Unit,
) {
    val strings = LocalStrings.current
    ResourceRow(strings.composeSectionTitle) {
        when {
            unavailable -> MutedValue(strings.composeDockerUnavailable)
            state == null -> InlineProgress(size = ProgressSize.Small)
            else -> {
                val status = state.status
                DataValue(state.project)
                if (status == null) StatusChip(Status.NEUTRAL, strings.composeNotStarted) else StatusChip(composeStatus(status), status)
            }
        }
    }
    if (!unavailable && state != null) {
        ResourceRow("") {
            if (busy) {
                InlineProgress(size = ProgressSize.Small)
            } else {
                GhostButton(onClick = onStart) { Text(strings.startComposeServices) }
                GhostButton(onClick = onBuild) { Text(strings.buildComposeServices) }
                if (state.status != null) GhostButton(onClick = onTakeDown) { Text(strings.takeDownComposeServices) }
            }
        }
    }
}

@Composable
private fun HeadlessAppRow(app: HeadlessAppProcess?, isStopping: Boolean, onStop: () -> Unit) {
    val strings = LocalStrings.current
    val running = app?.state == HeadlessAppState.RUNNING
    ResourceRow(strings.headlessAppDetailTitle) {
        if (running) StatusChip(Status.SUCCESS, strings.headlessAppRunning(app.pid)) else StatusChip(Status.NEUTRAL, strings.headlessAppStopped)
        when {
            isStopping -> InlineProgress(size = ProgressSize.Small)
            running -> GhostButton(onClick = onStop) { Text(strings.stopHeadlessApp) }
        }
    }
    if (running) ResourceRow("") { MutedValue(strings.headlessAppLog(app.logPath)) }
}

@Composable
private fun DesktopTurnRow(path: String, watch: DesktopTurnWatch) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val held = watch.heldBy(path)
    val waiting = watch.waitOf(path)
    if (held != null) {
        ResourceRow(strings.desktopTurnDetailTitle) {
            StatusChip(Status.INFO, strings.desktopHeldLabel)
            DataValue(strings.desktopTurnHeld(clockTime(held.acquiredAt), clockTime(held.expiresAt)))
            if (watch.isReleasing) {
                InlineProgress(size = ProgressSize.Small)
            } else {
                GhostButton(onClick = watch::requestRelease) { Text(strings.releaseDesktopTurn) }
            }
        }
        watch.pendingRelease?.let { pending ->
            ReleaseDesktopTurnDialog(
                holder = pending.displayName,
                onConfirm = { scope.launch { watch.confirmRelease() } },
                onDismiss = watch::cancelRelease,
            )
        }
    }
    if (waiting != null) {
        ResourceRow(strings.desktopTurnDetailTitle) {
            MutedValue(strings.desktopTurnDetailWaiting(waiting.position, clockTime(waiting.ticket.since), waiting.holder?.displayName))
        }
    }
}

@Composable
private fun PhysicalDeviceRows(
    watch: PhysicalDevicesWatch,
    devices: List<HeldDevice>,
    waits: List<DeviceWaitPlace>,
    losses: List<DeviceLoss>,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    devices.forEach { held ->
        ResourceRow(strings.physicalDeviceDetailTitle(held.lease.platform.label)) {
            DataValue(held.device.displayName)
            val connected = held.connected
            if (connected == null) {
                StatusChip(Status.WARNING, strings.deviceDisconnected)
            } else {
                StatusChip(Status.SUCCESS, strings.deviceConnection(connected.connection == DeviceConnection.NETWORK))
            }
            MutedValue(strings.deviceHeldUntil(held.expiresAt.toLocalClockTime()))
            if (watch.busyDevice == held.device.id) {
                InlineProgress(size = ProgressSize.Small)
            } else {
                GhostButton(onClick = { watch.request(PendingDeviceAction.Release(DeviceOverview(held.device, connected, held))) }) { Text(strings.releaseDevice) }
            }
        }
    }
    waits.forEach { place ->
        ResourceRow(strings.physicalDeviceDetailTitle(place.platform.label)) {
            MutedValue(strings.deviceDetailWaiting(place.position, clockTime(place.ticket.since)))
        }
    }
    losses.forEach { loss ->
        ResourceRow(strings.physicalDeviceDetailTitle(loss.platform.label)) {
            val at = clockTime(loss.at)
            MutedValue(if (loss.reason == DeviceLossReason.TAKEN) strings.deviceTakenFor(loss.deviceName, loss.forWorktree.orEmpty(), at) else strings.deviceWithdrawnAt(loss.deviceName, at))
        }
    }
    (watch.pending as? PendingDeviceAction.Release)?.takeIf { pending -> devices.any { it.device.id == pending.device.device.id } }?.let { pending ->
        ConfirmDeviceDialog(
            title = strings.confirmReleaseDeviceTitle,
            message = strings.confirmReleaseDeviceMessage(pending.device.device.displayName, pending.device.holder?.holderName.orEmpty()),
            action = strings.releaseDevice,
            onConfirm = { scope.launch { watch.confirm() } },
            onDismiss = watch::cancel,
        )
    }
}

@Composable
private fun ReleaseNote(notAcquired: Boolean, release: ReleaseRecord?, strings: Strings) {
    if (!notAcquired || release == null) return
    ResourceRow("") { MutedValue(strings.releasedFor(release.forWorktree, Instant.ofEpochMilli(release.releasedAt).toLocalClockTime())) }
}

@Composable
private fun ResourceRow(key: String, content: @Composable RowScope.() -> Unit) {
    PropertyRow(key) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun DataValue(text: String) {
    Text(text, style = TaxilaneTheme.typography.dataSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun MutedValue(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

fun composeStatus(status: String): Status = when {
    status.startsWith("running") && !status.contains("exited") -> Status.SUCCESS
    status.startsWith("running") -> Status.WARNING
    else -> Status.NEUTRAL
}
