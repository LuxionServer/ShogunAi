package dev.taxilane

import dev.taxilane.ui.multirepo.MultirepoCatalog
import dev.taxilane.ui.shell.ShellViewModel

internal fun shellViewModelOf(appContainer: AppContainer) = ShellViewModel(
    appContainer.projectRepository,
    appContainer.shellPreferenceRepository,
    appContainer::settingsProblem,
    appContainer::acknowledgeSettingsProblem,
    MultirepoCatalog(appContainer::knownMultirepos),
    appContainer::registerWorkspaceProject,
    appContainer::forgetMultirepo,
    appContainer::projectCatalogModifiedAt,
)
