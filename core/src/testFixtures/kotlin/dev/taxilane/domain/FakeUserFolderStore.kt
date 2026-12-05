package dev.taxilane.domain

import dev.taxilane.domain.io.UserFolderStore
import java.io.IOException

class FakeUserFolderStore(
    val folders: MutableSet<String> = mutableSetOf(),
    val lockedFiles: MutableSet<String> = mutableSetOf(),
    var failure: IOException? = null,
) : UserFolderStore {
    val moves = mutableListOf<Pair<String, String>>()

    override fun exists(path: String): Boolean = path in folders

    override fun isLocked(lockFile: String): Boolean = lockFile in lockedFiles

    override fun move(from: String, to: String) {
        failure?.let { throw it }
        folders.remove(from)
        folders.add(to)
        moves += from to to
    }
}
