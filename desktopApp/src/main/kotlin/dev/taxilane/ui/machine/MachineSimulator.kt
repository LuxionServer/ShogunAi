package dev.taxilane.ui.machine

import dev.taxilane.domain.model.WorktreeSimulator

data class MachineSimulator(
    val projectId: String,
    val worktreePath: String,
    val simulator: WorktreeSimulator?,
)
