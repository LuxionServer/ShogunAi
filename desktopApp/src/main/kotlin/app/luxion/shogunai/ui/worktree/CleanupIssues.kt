package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.usecase.CleanupReport

internal fun CleanupReport.hasIssues(): Boolean =
    failures.isNotEmpty() || keptBranches.isNotEmpty() || composeUnavailable != null ||
        composeDown?.failures.orEmpty().isNotEmpty() || composeResources?.failures.orEmpty().isNotEmpty()
