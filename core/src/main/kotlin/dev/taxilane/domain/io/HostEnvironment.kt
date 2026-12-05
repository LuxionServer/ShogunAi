package dev.taxilane.domain.io

import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.HostPathSource

interface HostEnvironment {
    val os: HostOs
    val home: String
    val shell: String?
    val path: HostPath
    val userBinFolders: List<String>
    val applicationFolders: List<String>
    val homebrewCaskrooms: List<String>

    fun variable(name: String): String?
}

data class HostPath(val folders: List<String>, val source: HostPathSource)
