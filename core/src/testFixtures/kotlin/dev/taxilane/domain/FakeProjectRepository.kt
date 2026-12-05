package dev.taxilane.domain

import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.Project

class FakeProjectRepository(
    initialProjects: List<Project> = emptyList(),
) : ProjectRepository {

    private val projects = initialProjects.toMutableList()

    override fun list(): List<Project> = projects.toList()

    override fun save(project: Project) {
        projects.removeAll { it.id == project.id }
        projects += project
    }

    override fun delete(id: String) {
        projects.removeAll { it.id == id }
    }
}
