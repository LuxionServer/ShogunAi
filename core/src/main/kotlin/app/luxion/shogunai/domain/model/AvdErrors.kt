package app.luxion.shogunai.domain.model

class AvdFailure(val problem: AvdProblem) : WorktreeError(problem.message)

sealed interface AvdProblem {
    val message: String

    data class CloneFailed(val avd: String, val detail: String) : AvdProblem {
        override val message: String get() = "Couldn't copy the AVD $avd for this worktree: $detail"
    }

    data class FolderMissing(val avd: String, val folder: String) : AvdProblem {
        override val message: String
            get() = "The AVD $avd has no files at $folder; check it in Android Studio's Device Manager"
    }

    data class DeleteFailed(val avd: String, val detail: String) : AvdProblem {
        override val message: String get() = "Couldn't delete the worktree's AVD $avd: $detail"
    }

    data class ListFailed(val worktreePath: String, val detail: String) : AvdProblem {
        override val message: String get() = "Couldn't look for the AVDs of $worktreePath, so they were kept: $detail"
    }

    data class EmulatorNotStopped(val serial: String, val detail: String) : AvdProblem {
        override val message: String get() = "Couldn't stop $serial, so its worktree's AVDs were kept: $detail"
    }
}
