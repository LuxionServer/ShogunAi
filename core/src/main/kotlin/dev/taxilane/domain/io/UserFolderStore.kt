package dev.taxilane.domain.io

interface UserFolderStore {
    fun exists(path: String): Boolean

    fun isLocked(lockFile: String): Boolean

    fun move(from: String, to: String)
}
