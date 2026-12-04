package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.UnresolvedReason

internal fun unresolvedReason(reason: UnresolvedReason): String = when (reason) {
    is UnresolvedReason.RepositoryNotApproved ->
        "the environment of '${reason.alias}' isn't approved on this machine; run 'shogun trust' in ${reason.repositoryPath} to review it"
    is UnresolvedReason.PortNotDeclared -> "'${reason.alias}' doesn't declare the port '${reason.key}' (\${port:${reason.key}} in its .shogunai.json)"
    is UnresolvedReason.PortNotReserved -> "'${reason.alias}' hasn't reserved the port '${reason.key}' yet"
    is UnresolvedReason.WorktreeUnreadable -> "the worktree of '${reason.alias}' can't be read: ${reason.detail}"
    is UnresolvedReason.InvalidDeclaration -> "${reason.declarationPath}: ${reason.detail}"
}
