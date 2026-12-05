package dev.taxilane.ui.machine

import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.DerivedDataOwner
import dev.taxilane.domain.usecase.ProjectOwner
import dev.taxilane.domain.usecase.ProjectWorktreeSet
import dev.taxilane.domain.usecase.attributeToProjects

data class MachineDerivedData(val folder: DerivedDataFolder, val owner: MachineDerivedDataOwner)

sealed interface MachineDerivedDataOwner {
    data class Project(val owner: ProjectOwner) : MachineDerivedDataOwner
    data object Orphaned : MachineDerivedDataOwner
    data object UnavailableVolume : MachineDerivedDataOwner
}

internal fun derivedOwnerOf(
    owner: DerivedDataOwner,
    folder: DerivedDataFolder,
    sets: List<ProjectWorktreeSet>,
): MachineDerivedDataOwner = when (owner) {
    DerivedDataOwner.Orphaned -> MachineDerivedDataOwner.Orphaned
    DerivedDataOwner.UnavailableVolume -> MachineDerivedDataOwner.UnavailableVolume
    is DerivedDataOwner.Worktree, DerivedDataOwner.OtherProject ->
        MachineDerivedDataOwner.Project(attributeToProjects(folder.workspacePath, sets) { true })
}
