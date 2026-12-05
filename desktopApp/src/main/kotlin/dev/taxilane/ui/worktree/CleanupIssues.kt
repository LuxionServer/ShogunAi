package dev.taxilane.ui.worktree

import dev.taxilane.domain.usecase.CleanupReport

internal fun CleanupReport.hasIssues(): Boolean =
    failures.isNotEmpty() || keptBranches.isNotEmpty() || composeUnavailable != null ||
        composeDown?.failures.orEmpty().isNotEmpty() || composeResources?.failures.orEmpty().isNotEmpty()
