package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.theme.Status

fun EmulatorState.status(): Status = when (this) {
    EmulatorState.RUNNING -> Status.SUCCESS
    EmulatorState.BOOTING -> Status.INFO
    EmulatorState.STOPPED -> Status.NEUTRAL
    EmulatorState.UNRESPONSIVE -> Status.WARNING
}

fun SimulatorState.status(): Status = when (this) {
    SimulatorState.BOOTED -> Status.SUCCESS
    SimulatorState.BOOTING -> Status.INFO
    SimulatorState.SHUTDOWN -> Status.NEUTRAL
}

fun emulatorStateLabel(state: EmulatorState, strings: Strings): String = when (state) {
    EmulatorState.STOPPED -> strings.emulatorStopped
    EmulatorState.BOOTING -> strings.emulatorBooting
    EmulatorState.RUNNING -> strings.emulatorRunning
    EmulatorState.UNRESPONSIVE -> strings.emulatorUnresponsive
}

fun simulatorStateLabel(state: SimulatorState, strings: Strings): String = when (state) {
    SimulatorState.SHUTDOWN -> strings.simulatorShutdown
    SimulatorState.BOOTING -> strings.simulatorBooting
    SimulatorState.BOOTED -> strings.simulatorBooted
}
