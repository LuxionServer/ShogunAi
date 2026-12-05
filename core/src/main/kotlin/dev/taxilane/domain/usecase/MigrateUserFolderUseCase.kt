package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.UserFolderStore
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.joinPath

sealed interface UserFolderMigration {
    data object NothingToMove : UserFolderMigration
    data class Moved(val from: String, val to: String) : UserFolderMigration
}

sealed class UserFolderMigrationError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class LegacyAppRunning(val folder: String) :
        UserFolderMigrationError("${LegacyNames.PRODUCT} is running and still uses $folder. Quit ${LegacyNames.PRODUCT} and try again.")

    class MoveFailed(val from: String, val to: String, cause: Throwable) :
        UserFolderMigrationError("Could not move $from to $to: ${cause.message ?: cause::class.simpleName}", cause)
}

class MigrateUserFolderUseCase(home: String, private val store: UserFolderStore) {
    val folder: String = joinPath(home, CURRENT_FOLDER)
    val legacyFolder: String = joinPath(home, LegacyNames.USER_FOLDER)

    operator fun invoke(): Result<UserFolderMigration> {
        if (store.exists(folder) || !store.exists(legacyFolder)) return Result.success(UserFolderMigration.NothingToMove)
        if (legacyAppRunning()) return movedMeanwhileOr(UserFolderMigrationError.LegacyAppRunning(legacyFolder))
        return try {
            store.move(legacyFolder, folder)
            Result.success(UserFolderMigration.Moved(legacyFolder, folder))
        } catch (error: Exception) {
            movedMeanwhileOr(UserFolderMigrationError.MoveFailed(legacyFolder, folder, error))
        }
    }

    private fun movedMeanwhileOr(error: UserFolderMigrationError): Result<UserFolderMigration> =
        if (store.exists(folder) && !store.exists(legacyFolder)) Result.success(UserFolderMigration.NothingToMove) else Result.failure(error)

    fun legacyAppRunning(): Boolean = store.isLocked(joinPath(legacyFolder, LOCK_FILE))

    private companion object {
        const val CURRENT_FOLDER = ".taxilane"
        const val LOCK_FILE = "app.lock"
    }
}
