package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.EnvironmentVariable
import dev.taxilane.domain.model.InvalidSharedEnvironment
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.UnresolvedReason
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.repositoryPorts
import dev.taxilane.domain.model.sameDirectory

sealed interface SharedTarget {
    data class Located(val repositoryPath: String, val worktreePath: String) : SharedTarget
    data class Unreadable(val detail: String) : SharedTarget
}

data class SharedEnvironment(
    val variables: List<EnvironmentVariable> = emptyList(),
    val targets: Map<String, SharedTarget> = emptyMap(),
    val invalid: UnresolvedReason.InvalidDeclaration? = null,
    val invalidNames: List<String> = emptyList(),
)

fun interface SharedEnvironmentSource {
    suspend fun forWorktree(repositoryPath: String, worktreePath: String): SharedEnvironment?

    companion object {
        val NONE = SharedEnvironmentSource { _, _ -> null }
    }
}

class MultirepoSharedEnvironment(
    private val resolveMultirepo: ResolveMultirepoUseCase,
    private val executor: ShellCommandExecutor,
) : SharedEnvironmentSource {

    override suspend fun forWorktree(repositoryPath: String, worktreePath: String): SharedEnvironment? {
        val multirepo = resolveMultirepo.declaring(repositoryPath) ?: return null
        val alias = multirepo.repositories.first { sameDirectory(it.path, repositoryPath) }.alias
        val variables = try {
            multirepo.sharedVariables()[alias].orEmpty()
        } catch (error: InvalidSharedEnvironment) {
            return invalid(multirepo, alias, error)
        }
        if (variables.isEmpty()) return null
        val referenced = variables.flatMap { it.repositoryPorts }.map { it.alias }.distinct()
        if (referenced.isEmpty()) return SharedEnvironment(variables)
        val branch = linkedBranchOf(repositoryPath, worktreePath)
        val targets = referenced.associateWith { target -> locate(multirepo.repositories.first { it.alias == target }.path, branch) }
        return SharedEnvironment(variables, targets)
    }

    private fun invalid(multirepo: Multirepo, alias: String, error: InvalidSharedEnvironment): SharedEnvironment? {
        val names = multirepo.declaration.env!!.byAlias[alias]?.keys.orEmpty().sorted()
        if (names.isEmpty()) return null
        return SharedEnvironment(
            invalid = UnresolvedReason.InvalidDeclaration(multirepo.declarationPath, error.message),
            invalidNames = names,
        )
    }

    private suspend fun linkedBranchOf(repositoryPath: String, worktreePath: String): String? =
        worktreesOf(repositoryPath).getOrNull()
            ?.firstOrNull { sameDirectory(it.path, worktreePath) }
            ?.takeUnless { it.isMain }
            ?.branch

    private suspend fun locate(repositoryPath: String, branch: String?): SharedTarget =
        worktreesOf(repositoryPath).fold(
            onSuccess = { worktrees ->
                val partner = branch?.let { wanted -> worktrees.firstOrNull { !it.isMain && it.branch == wanted } }
                SharedTarget.Located(repositoryPath, if (partner != null) partner.path else repositoryPath)
            },
            onFailure = { SharedTarget.Unreadable(it.message.orEmpty()) },
        )

    private suspend fun worktreesOf(repositoryPath: String): Result<List<Worktree>> =
        ListWorktreesUseCase(ProjectConfig(baseRepositoryPath = repositoryPath, worktreesRoot = "", secretFiles = emptyList()), executor)()
}
