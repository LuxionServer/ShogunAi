package dev.taxilane.infrastructure

import dev.taxilane.domain.io.UserFolderStore
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists

class NioUserFolderStore : UserFolderStore {
    override fun exists(path: String): Boolean = Path.of(path).exists()

    override fun isLocked(lockFile: String): Boolean {
        val path = Path.of(lockFile)
        return path.exists() && FileAppInstanceLock(path).isHeldByAnyInstance()
    }

    override fun move(from: String, to: String) {
        Files.move(Path.of(from), Path.of(to), StandardCopyOption.ATOMIC_MOVE)
    }
}
