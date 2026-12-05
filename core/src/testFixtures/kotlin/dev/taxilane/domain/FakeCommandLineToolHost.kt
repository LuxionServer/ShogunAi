package dev.taxilane.domain

import dev.taxilane.domain.io.LauncherFiles
import dev.taxilane.domain.io.UserPathEntries

class FakeLauncherFiles : LauncherFiles {
    val texts = mutableMapOf<String, String>()
    val links = mutableMapOf<String, String>()
    val others = mutableSetOf<String>()
    val writable = mutableSetOf<String>()
    var failWrites = false

    override fun exists(path: String) = path in texts || path in others
    override fun isWritableFolder(folder: String) = folder in writable
    override fun writeText(path: String, text: String) {
        if (failWrites) throw java.io.IOException("denied")
        texts[path] = text
    }
    override fun readText(path: String) = texts[path]
    override fun linkTarget(link: String) = links[link]
    override fun createLink(target: String, link: String) {
        if (failWrites) throw java.io.IOException("denied")
        links[link] = target
    }
    val executables = mutableSetOf<String>()

    override fun makeExecutable(path: String) {
        executables += path
    }

    override fun delete(path: String) {
        if (failWrites) throw java.io.IOException("denied")
        texts.remove(path)
        links.remove(path)
        others.remove(path)
    }
}

class FakeUserPath(val entries: MutableList<String> = mutableListOf()) : UserPathEntries {
    override suspend fun contains(folder: String) = entries.any { it.equals(folder, ignoreCase = true) }
    override suspend fun add(folder: String) {
        entries += folder
    }
    override suspend fun remove(folder: String) {
        entries.removeAll { it.equals(folder, ignoreCase = true) }
    }
}
