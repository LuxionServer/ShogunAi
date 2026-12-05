package dev.taxilane

import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.ui.machine.SimulatorStorageActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun simulatorStorageActions(engine: TaxilaneEngine): SimulatorStorageActions = SimulatorStorageActions(
    supported = engine.ports.appleSimulators.isSupported(),
    list = { withContext(Dispatchers.IO) { engine.listSimulatorStorage() } },
    deleteRuntime = { identifier -> withContext(Dispatchers.IO) { engine.deleteSimulatorRuntime(identifier) } },
    deleteUnavailable = { withContext(Dispatchers.IO) { engine.deleteUnavailableSimulators() } },
)
