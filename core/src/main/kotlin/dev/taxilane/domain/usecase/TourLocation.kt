package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.sameDirectory

class TourLocation(home: String) {
    val root: String = joinPath(home, ".taxilane", TOUR_FOLDER)
    val repository: String = joinPath(root, REPOSITORY_FOLDER)
    val remote: String = joinPath(root, REMOTE_FOLDER)
    val worktrees: String = joinPath(root, WORKTREES_FOLDER)

    fun worktree(name: String): String = joinPath(worktrees, name)

    private val legacyRepository: String = joinPath(home, LegacyNames.USER_FOLDER, TOUR_FOLDER, REPOSITORY_FOLDER)

    fun isTour(project: Project): Boolean =
        listOf(repository, legacyRepository).any { sameDirectory(project.config.baseRepositoryPath, it) }

    private companion object {
        const val TOUR_FOLDER = "tour"
        const val REPOSITORY_FOLDER = "sample-repo"
        const val REMOTE_FOLDER = "origin.git"
        const val WORKTREES_FOLDER = "worktrees"
    }
}
