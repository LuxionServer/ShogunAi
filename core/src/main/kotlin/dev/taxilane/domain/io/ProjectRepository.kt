package dev.taxilane.domain.io

import dev.taxilane.domain.model.Project

interface ProjectRepository {
    fun list(): List<Project>
    fun save(project: Project)
    fun delete(id: String)
}
