package app.luxion.shogunai.ui.i18n

import app.luxion.shogunai.domain.model.AGENT_START_SECONDS
import app.luxion.shogunai.domain.model.ORCA_START_SECONDS
import app.luxion.shogunai.domain.model.ShellQuoting
import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.model.AvdFailure
import app.luxion.shogunai.domain.model.AvdProblem
import app.luxion.shogunai.domain.model.CustomPoolFailure
import app.luxion.shogunai.domain.model.SimulatorRuntimeFailure
import app.luxion.shogunai.domain.model.SimulatorRuntimeProblem
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.domain.model.UnavailableLocalFile
import app.luxion.shogunai.domain.model.LocalFileOrigin
import app.luxion.shogunai.domain.model.toLocalClockTime
import app.luxion.shogunai.domain.usecase.GitFailureCause
import java.time.Instant

internal fun englishErrorTexts(error: Throwable, gitCause: GitFailureCause): ErrorTexts = when (error) {
    is WorktreeError -> englishWorktreeTexts(error, gitCause)
    is CommandExecutionException -> ErrorTexts(
        "Couldn't start ${error.command.first()}.",
        "Install ${error.command.first()} or add it to your PATH, then try again.",
    )
    else -> ErrorTexts("Something unexpected went wrong.", "Check the technical details.")
}

private fun englishGitTexts(cause: GitFailureCause): ErrorTexts = when (cause) {
    is GitFailureCause.LockFileExists -> ErrorTexts(
        "Another Git process seems to be running in the repository.",
        "Wait for it to finish, or remove ${if (cause.path == null) "the lock file" else "the lock file ${cause.path}"} if no Git process is running.",
    )
    is GitFailureCause.PermissionDenied -> ErrorTexts(
        "Git was denied permission${cause.path?.let { " on $it" }.orEmpty()}.",
        "Check the permissions of that folder and try again.",
    )
    GitFailureCause.NotARepository -> ErrorTexts(
        "The folder isn't a Git repository.",
        "Check the repository path in the project's settings.",
    )
    is GitFailureCause.BranchExists -> ErrorTexts(
        "The branch \"${cause.name}\" already exists.",
        "Use another task id, or create the worktree from that existing branch.",
    )
    GitFailureCause.LocalChanges -> ErrorTexts(
        "The worktree has local changes.",
        "Commit or discard them first, or remove the worktree forcing it.",
    )
    GitFailureCause.Unknown -> ErrorTexts("The Git operation failed.", "Check the technical details.")
}

private fun englishWorktreeTexts(error: WorktreeError, gitCause: GitFailureCause): ErrorTexts = when (error) {
    is WorktreeError.BaseRepositoryNotFound -> ErrorTexts(
        "The project's repository wasn't found at ${error.path}.",
        "Update the repository path in the project's settings.",
    )
    WorktreeError.AppNotAvailable -> ErrorTexts(
        "The ShogunAi desktop app isn't available from this install.",
        "Install the desktop app to use 'shogun app'.",
    )
    is WorktreeError.ProjectNotRegistered -> ErrorTexts(
        "No project is registered for ${error.path}.",
        "Add the repository as a project first.",
    )
    is WorktreeError.RepositoryNotFound -> ErrorTexts(
        "No Git repository was found at ${error.path}.",
        "Update the repository path in the project's settings.",
    )
    is WorktreeError.BareRepositoryNotSupported -> ErrorTexts(
        "${error.path} is a bare repository, which isn't supported yet.",
        "Use a repository with a working tree.",
    )
    WorktreeError.RepositoryHasNoCommits -> ErrorTexts(
        "The repository has no commits yet.",
        "Make a first commit and try again.",
    )
    is WorktreeError.InvalidClaudeSettings -> ErrorTexts(
        "Claude Code's settings file ${error.path} isn't valid JSON, so it was left unchanged.",
        "Fix the file (${error.detail}) and try again.",
    )
     is WorktreeError.LocalFileUnreadable ->
        if (error.path.endsWith("settings.json")) {
            ErrorTexts(
                "The settings file ${error.path} couldn't be read, so the default settings are in use.",
                "The unreadable file is kept next to it. Fix it or delete it to dismiss this.",
            )
        } else {
            ErrorTexts(
                "The projects file ${error.path} couldn't be read, so no projects are shown.",
                "Fix the file. If you add or remove a project, the unreadable file is first kept next to it.",
            )
        }
    is WorktreeError.LocalFileFromNewerVersion -> ErrorTexts(
        "The file ${error.path} was written by a newer version of ShogunAi, so this version leaves it unchanged.",
        "Update ShogunAi to make this change.",
    )
    is WorktreeError.WorktreeAlreadyExists -> ErrorTexts(
        "The folder ${error.path} already exists.",
        "Use another task id, or remove the existing folder.",
    )
    is WorktreeError.InvalidTaskId -> ErrorTexts(
        "\"${error.rawInput}\" isn't a valid task id.",
        "Use only letters, digits, \"-\", \"_\" and \"/\".",
    )
    is WorktreeError.LocalFilesUnavailable -> ErrorTexts(
        "These local files can't be copied or linked from ${error.basePath}: ${error.files.joinToString { it.path }}. Nothing was changed.",
        englishLocalFilesFix(error.files),
    )
    is WorktreeError.InvalidRepositoryConfig -> ErrorTexts(
        "Couldn't read ${error.path}.",
        if (error.detail.isNullOrBlank()) "Check that the file is valid JSON." else "Fix the file following the technical details.",
    )
    is WorktreeError.RepositoryConfigChanged -> ErrorTexts(
        "${error.path} changed on disk since the settings were opened.",
        "Reload the settings and apply your changes again.",
    )
    is WorktreeError.UpdateCheckFailed -> ErrorTexts(
        "Couldn't check for updates" + (if (error.reason.isNullOrBlank()) "." else ": ${error.reason}"),
        "Check your connection and try again later.",
    )
    is WorktreeError.NotAWorktree -> ErrorTexts(
        "${error.path} isn't a worktree of this repository.",
        "Reload the list; the folder may have been removed.",
    )
    is WorktreeError.SecretCopyFailed -> ErrorTexts(
        "Couldn't copy the local files into the worktree.",
        "Check that the worktree folder is writable.",
    )
    is WorktreeError.LinkedFolderOccupied -> ErrorTexts(
        "Couldn't link ${error.entry}: the worktree already has a ${error.entry} folder with files ShogunAi didn't copy.",
        "Switch ${error.entry} to copy in the project's local files, or move those files out of the worktree's folder.",
    )
    is WorktreeError.PostCreateCommandFailed -> ErrorTexts(
        "The worktree was created, but one of the repository's post-creation commands failed.",
        "Read the technical details, fix the command or its cause, and run it inside the worktree.",
    )
    is WorktreeError.ClipboardWriteFailed -> ErrorTexts(
        "Couldn't copy the launch command to the clipboard.",
        "Try again; another app may be holding the clipboard.",
    )
    WorktreeError.GitLfsNotFound -> ErrorTexts(
        "The repository uses Git LFS, but git-lfs isn't installed.",
        "Install Git LFS from https://git-lfs.com and run \"git lfs install\".",
    )
    is WorktreeError.BranchNotFound -> ErrorTexts(
        "The branch \"${error.branch}\" wasn't found.",
        "Reload the branch list; the branch may have been deleted.",
    )
    is WorktreeError.StartPointNotFound -> ErrorTexts(
        "\"${error.ref}\" doesn't name a commit.",
        "Choose an existing branch or commit as the start point.",
    )
    is WorktreeError.NotABranch -> ErrorTexts(
        "\"${error.ref}\" isn't a local branch or a branch of a remote.",
        "Choose an existing branch as the base.",
    )
    is WorktreeError.BranchAlreadyCheckedOut -> ErrorTexts(
        "The branch \"${error.branch}\" is already checked out${error.path?.let { " at $it" }.orEmpty()}.",
        "Open the existing worktree for that branch, or pick another branch.",
    )
    is WorktreeError.ProcessListingFailed -> ErrorTexts(
        "Couldn't list the running processes.",
        "Agent detection is unavailable; make sure lsof is installed.",
    )
    is WorktreeError.DockerUnavailable -> ErrorTexts(
        "Docker isn't available" + if (error.reason.isNullOrBlank()) "." else ": ${error.reason}",
        "Start Docker and try again.",
    )
    is WorktreeError.ComposeCommandFailed -> ErrorTexts(
        "Docker Compose failed for ${error.project}: ${error.detail}",
        "Check the Compose file and the output of docker compose in the worktree.",
    )
    is WorktreeError.NoFreePort -> ErrorTexts(
        "No free port is left between ${error.from} and ${error.to}.",
        "Free ports in that range, or remove unused worktrees.",
    )
    is WorktreeError.NoEmulatorPort -> ErrorTexts(
        "No emulator port is left between ${error.from} and ${error.to}.",
        "Stop emulators of other worktrees, or remove unused worktrees.",
    )
    is WorktreeError.ResourcePoolFull -> ErrorTexts(
        "The limit of ${error.limit} ${englishKindName(error.kind)} is reached and none is free to release: " +
            error.holders.joinToString("; ") { "${it.displayName} (${englishHolderState(it.state)}${englishProtection(it)})" } +
            englishWaiting(error.waiting) + ".",
        "Wait for a lease to expire, stop one of them, or raise the limit in Preferences.",
    )
    is WorktreeError.DeviceWaitTimedOut -> ErrorTexts(
        "No ${englishKindName(error.kind).removeSuffix("s")} was freed within ${error.waited.toMinutes()} min: " +
            error.holders.joinToString("; ") { "${it.displayName} (${englishHolderState(it.state)}${englishProtection(it)})" } + ".",
        "Stop one of them, or raise the limit of ${error.limit} in Preferences.",
    )
    is WorktreeError.DesktopTurnTaken -> ErrorTexts(
        error.holder.let {
            if (it == null) "Other worktrees are waiting for the desktop first."
            else "The desktop is taken by ${it.displayName} until ${Instant.ofEpochMilli(it.expiresAt).toLocalClockTime()}."
        },
        "Wait for it with shogun desktop acquire --wait, or release it from the Desktop view.",
    )
    is WorktreeError.DesktopTurnWaitTimedOut -> ErrorTexts(
        "The desktop wasn't freed within ${error.waited.toMinutes()} min.",
        "Release it from the Desktop view, or try again later.",
    )
    is WorktreeError.DesktopTurnHeldByOther -> ErrorTexts(
        "The desktop turn belongs to ${error.holder.displayName}.",
        "Only that worktree, or you from the Desktop view, can release it.",
    )
    is WorktreeError.PhysicalDeviceNotFound -> ErrorTexts(
        "No recorded device is called \"${error.query}\".",
        "Check its id, alias or name in the Devices view.",
    )
    is WorktreeError.AmbiguousPhysicalDevice -> ErrorTexts(
        "\"${error.query}\" matches several recorded devices: ${error.candidates.joinToString { it.id }}.",
        "Use the device's id instead.",
    )
    is WorktreeError.DuplicateDeviceAlias -> ErrorTexts(
        "${error.owner.displayName} already uses the alias \"${error.alias}\".",
        "Choose another alias.",
    )
    is WorktreeError.NoRecordedDeviceMatches -> ErrorTexts(
        "No recorded device matches ${error.request.describe()}.",
        "Connect the device once so it's recorded, or check the Devices view.",
    )
    WorktreeError.PhysicalDevicePlatformRequired -> ErrorTexts(
        "Both Android and iOS devices could be acquired.",
        "Choose the platform, a name or a model.",
    )
    is WorktreeError.PhysicalDeviceAlreadyHeld -> ErrorTexts(
        "${error.held.holderName} already holds ${error.held.device.displayName}.",
        "Release it first.",
    )
    is WorktreeError.PhysicalDeviceUnavailable -> ErrorTexts(
        "${error.summary}.",
        "Connect or release a device, or wait for one with --wait.",
    )
    is SimulatorRuntimeFailure -> when (error.problem) {
        is SimulatorRuntimeProblem.Refused -> ErrorTexts("The simulator runtime is in use and wasn't deleted.", "Its users are listed in the simulator storage; free it and try again.")
        is SimulatorRuntimeProblem.NotFound -> ErrorTexts("The simulator runtime isn't installed anymore.", "The list of runtimes has been read again.")
        is SimulatorRuntimeProblem.Ambiguous -> ErrorTexts("Several simulator runtimes match.", "Delete it by its identifier.")
    }
    is CustomPoolFailure -> englishCustomPoolTexts(error.problem)
    is AvdFailure -> when (val problem = error.problem) {
        is AvdProblem.CloneFailed -> ErrorTexts("The emulator's AVD couldn't be copied for this worktree.", "Free some disk space and start it again.")
        is AvdProblem.FolderMissing -> ErrorTexts("The AVD ${problem.avd} has no files.", "Check it in Android Studio's Device Manager.")
        is AvdProblem.DeleteFailed -> ErrorTexts("The worktree's AVD ${problem.avd} couldn't be deleted.", "Delete it in Android Studio's Device Manager.")
        is AvdProblem.ListFailed -> ErrorTexts("The worktree's AVDs couldn't be looked up, so they were kept.", "Delete them in Android Studio's Device Manager.")
        is AvdProblem.EmulatorNotStopped -> ErrorTexts("${problem.serial} didn't stop, so its worktree's AVDs were kept.", "Close that emulator and delete them in Android Studio's Device Manager.")
    }
    is WorktreeError.PhysicalDeviceWaitTimedOut -> ErrorTexts(
        "No device was free within ${error.waited.toMinutes()} min.",
        "Release one from the Devices view, or try again later.",
    )
    is WorktreeError.AndroidSdkNotFound -> ErrorTexts(
        "The Android SDK wasn't found.",
        "Install the Android SDK or set ANDROID_HOME.",
    )
    WorktreeError.NoAvdAvailable -> ErrorTexts(
        "No Android emulator is available.",
        "Create one in Android Studio's Device Manager.",
    )
    is WorktreeError.EmulatorBootTimeout -> ErrorTexts(
        "${error.serial} didn't finish booting within ${error.seconds} s.",
        "Try again; the first boot can be slow.",
    )
    is WorktreeError.EmulatorUnresponsive -> ErrorTexts(
        "${error.serial} is running but hasn't answered adb for ${error.seconds} s.",
        "Wait and start it again, or stop it and start it again.",
    )
    is WorktreeError.EmulatorDidNotExit -> ErrorTexts(
        "${error.serial} didn't answer the request to exit.",
        "End its emulator process, the one started on port ${error.consolePort}, and start it again.",
    )
    is WorktreeError.EmulatorExitedEarly -> ErrorTexts(
        "The emulator of ${error.serial} stopped before it finished booting.",
        "Check the emulator's log in the technical details; the AVD may be broken.",
    )
    is WorktreeError.AndroidToolFailed -> ErrorTexts(
        "An Android tool failed.",
        "Check the technical details.",
    )
    WorktreeError.NoIosRuntime -> ErrorTexts(
        "No iOS simulator runtime is installed.",
        "Install one in Xcode's Settings > Components.",
    )
    is WorktreeError.SimulatorBootTimeout -> ErrorTexts(
        "The simulator \"${error.name}\" didn't finish booting within ${error.seconds} s.",
        "Try again; the first boot can be slow.",
    )
    WorktreeError.IosSimulatorProviderNotDeclared -> ErrorTexts(
        "This repository doesn't use the iOS simulator provider.",
        "Turn the provider on in the project's settings.",
    )
    WorktreeError.EmulatorProviderNotDeclared -> ErrorTexts(
        "This repository doesn't use the emulator provider.",
        "Turn the provider on in the project's settings.",
    )
    WorktreeError.DesktopAppProviderNotDeclared -> ErrorTexts(
        "This repository doesn't use the desktop app provider.",
        "Declare \"desktop-app\" with the app's Gradle module in .shogunai.json.",
    )
    WorktreeError.HeadlessAppsNotSupported -> ErrorTexts(
        "Running a desktop app in the background isn't available on this computer.",
        "It needs macOS.",
    )
    is WorktreeError.HeadlessAppLaunchFailed -> ErrorTexts(
        "Launching the desktop app failed.",
        "Check the launch log in the technical details.",
    )
    is WorktreeError.HeadlessAppExitedEarly -> ErrorTexts(
        "The desktop app stopped before showing its window.",
        "Check the app's log in the technical details.",
    )
    is WorktreeError.HeadlessAppWindowTimeout -> ErrorTexts(
        "The desktop app showed no window within ${error.seconds} s.",
        "It's still running; stop it with shogun headless stop.",
    )
    WorktreeError.HeadlessAppNotRunning -> ErrorTexts(
        "The worktree's desktop app isn't running.",
        "Start it with shogun headless start.",
    )
    WorktreeError.HeadlessAppHasNoWindow -> ErrorTexts(
        "The worktree's desktop app has no window right now.",
        "Try again once it shows one.",
    )
    is WorktreeError.MacWindowToolFailed -> ErrorTexts(
        "A macOS window tool failed.",
        "Check the technical details.",
    )
    is WorktreeError.HeadlessAppStopFailed -> ErrorTexts(
        "The worktree's desktop app couldn't be stopped.",
        if (error.reason.isNullOrBlank()) "Try again with shogun headless stop." else "Check the technical details.",
    )
    is WorktreeError.MacPermissionMissing -> ErrorTexts(
        "macOS hasn't granted ${error.permission.displayName} to the application that runs shogun.",
        "Grant it in System Settings › ${error.permission.settingsPane}.",
    )
    WorktreeError.IosSimulatorsNotSupported -> ErrorTexts(
        "iOS simulators aren't available on this computer.",
        "They need macOS with Xcode installed.",
    )
    is WorktreeError.AppleToolFailed -> ErrorTexts(
        "An Xcode tool failed.",
        "Check the technical details.",
    )
    is WorktreeError.EnvironmentFileTracked -> ErrorTexts(
        "The environment file \"${error.path}\" is tracked by Git, so it wasn't overwritten.",
        "Choose an environment file that Git doesn't track.",
    )
    is WorktreeError.EnvironmentFileOutsideWorktree -> ErrorTexts(
        "The environment file \"${error.path}\" resolves outside the worktree, so it wasn't written.",
        "Choose an environment file whose folders are real folders inside the worktree.",
    )
    is WorktreeError.WorktreeTargetNotFound -> ErrorTexts(
        "No worktree matches \"${error.target}\".",
        "Check the task id, path or branch.",
    )
    is WorktreeError.AmbiguousWorktreeTarget -> ErrorTexts(
        "\"${error.target}\" matches more than one worktree.",
        "Use the path of the one you mean: ${error.candidates.joinToString()}.",
    )
    is WorktreeError.CannotRemoveMainWorktree -> ErrorTexts(
        "${error.path} is the main worktree.",
        "The main worktree can't be removed.",
    )
    is WorktreeError.WorktreeFolderInUse -> ErrorTexts(
        "A program is using the folder of ${error.path}.",
        "Close any terminal, editor or sync client using it and remove the worktree again.${if (error.unregistered) " Git already unregistered it, so removing it again finishes the job." else ""}",
    )
    is WorktreeError.WorktreeLocked -> ErrorTexts(
        "${error.path} is locked${error.reason?.let { " ($it)" }.orEmpty()}.",
        "Remove it forcing it to override the lock, or unlock it with git worktree unlock.",
    )
    is WorktreeError.AgentRunningInWorktree -> ErrorTexts(
        "${error.agents.joinToString()} is running in ${error.path}.",
        "Stop it first, or remove the worktree forcing it.",
    )
    is WorktreeError.InvalidMultirepo -> ErrorTexts(
        "The multirepo ${error.path} can't be used: ${error.detail}.",
        "Fix it with the shogun multirepo commands or the multirepo's settings.",
    )
    is WorktreeError.MultirepoNotFound -> ErrorTexts(
        "No multirepo was found at ${error.path}.",
        "Add the folder as a multirepo first.",
    )
    is WorktreeError.MultirepoNeedsReview -> ErrorTexts(
        "The multirepo ${error.path} isn't approved on this machine.",
        "Review its repositories and paths and trust it from the multirepo's view, or with shogun multirepo trust.",
    )
    is WorktreeError.BaseBranchNotFound -> ErrorTexts(
        "The base branch of ${error.repository} couldn't be resolved.",
        "Set the project's main branch in its settings.",
    )
    is WorktreeError.TourCreationFailed -> ErrorTexts(
        "Couldn't create the tour's sample repository: ${error.command.joinToString(" ")} failed${error.detail.asSuffix()}.",
        "Check that Git is installed and works in a terminal, then start the tour again. Nothing was left behind.",
    )
    is WorktreeError.TourAlreadyExists -> ErrorTexts(
        "The tour's folder ${error.path} already exists.",
        "Restart the tour to replace it, or delete the folder.",
    )
    is WorktreeError.InvalidRef -> ErrorTexts(
        "\"${error.ref}\" isn't a valid branch or start point.",
        "Branch names and start points can't start with \"-\".",
    )
    is WorktreeError.EnvironmentFileWriteFailed -> ErrorTexts(
        "Couldn't write the environment file \"${error.path}\".",
        "Check that the folder is writable.",
    )
    WorktreeError.HerdrNotInstalled -> ErrorTexts(
        "Herdr isn't installed.",
        "Install it from https://herdr.dev and try again.",
    )
    is WorktreeError.HerdrCommandFailed -> ErrorTexts(
        "Herdr couldn't open the worktree.",
        "Check the technical details.",
    )
    is WorktreeError.HerdrAgentNotStarted -> error.lostFolder?.let { folder ->
        ErrorTexts(
            "The agent didn't start in Herdr: its pane's shell lost the worktree's folder.",
            "The folder was deleted or its disk was mounted again. Run cd ${ShellQuoting.posix(folder)} in that pane and start the agent, or close the pane and open it in Herdr again.",
        )
    } ?: ErrorTexts(
        "The agent didn't start in Herdr within $AGENT_START_SECONDS seconds.",
        "Its pane is left open in Herdr: check it and run the agent there, or open it in Herdr again.",
    )
    WorktreeError.OrcaNotInstalled -> ErrorTexts(
        "Orca isn't installed.",
        "Install it from https://onorca.dev and try again.",
    )
    WorktreeError.OrcaNotStarted -> ErrorTexts(
        "Orca didn't start within $ORCA_START_SECONDS seconds.",
        "Open Orca yourself and try again.",
    )
    is WorktreeError.OrcaCommandFailed -> ErrorTexts(
        "The worktree couldn't be opened in Orca.",
        "Check the technical details.",
    )
    is WorktreeError.OrcaAgentNotStarted -> ErrorTexts(
        "The agent didn't start in Orca within $AGENT_START_SECONDS seconds.",
        "Its terminal is left open in Orca: check it and run the agent there, or open it in Orca again.",
    )
    is WorktreeError.OrcaMultirepoFolderNotOpen -> ErrorTexts(
        "Orca has no workspace for ${error.folder}.",
        "Only Orca's app can add a folder that isn't a Git repository. In Orca, add the folder as a project and import its repositories as a group, then add a folder workspace to that group; or add it and choose \"Open as Folder\". Then try again.",
    )
    is WorktreeError.TerminalLaunchFailed -> ErrorTexts(
        "${error.terminal.displayName} couldn't open the worktree.",
        "Check the technical details.",
    )
    is WorktreeError.TerminalAutomationRefused -> ErrorTexts(
        "macOS didn't allow ShogunAi to control ${error.terminal.displayName}.",
        "Allow it in System Settings > Privacy & Security > Automation, then try again.",
    )
    is WorktreeError.TerminalUnsupported -> ErrorTexts(
        "${error.terminal.displayName} can't be used: ${error.reason}.",
        "Choose another terminal in Preferences.",
    )
    is WorktreeError.EditorLaunchFailed -> ErrorTexts(
        "${error.editor.displayName} couldn't open the worktree.",
        "Check the technical details.",
    )
    is WorktreeError.ClaudeDesktopLaunchFailed -> ErrorTexts(
        "Claude Desktop couldn't open the worktree.",
        "Check the technical details.",
    )
    is WorktreeError.FolderOpenFailed -> ErrorTexts(
        "Couldn't show \"${error.path}\".",
        "Check the technical details.",
    )
    is WorktreeError.GitCommandFailed -> englishGitTexts(gitCause)
}

internal fun englishLocalFilesFix(files: List<UnavailableLocalFile>): String {
    val reasons = files.map { it.reason }
    val fixes = listOfNotNull(
        "create the missing ones there".takeIf { reasons.any { it is UnavailableReason.Missing } },
        "restore the targets of the broken links".takeIf { reasons.any { it is UnavailableReason.BrokenLink } },
        "make the unreadable ones readable for your user".takeIf { reasons.any { it is UnavailableReason.Unreadable } },
    )
    val removals = listOfNotNull(
        "the project's local files".takeIf { files.any { it.origin == LocalFileOrigin.PROJECT } },
        ".shogunai.json or .worktreeinclude".takeIf { files.any { it.origin == LocalFileOrigin.REPOSITORY } },
    )
    return fixes.joinToString(", ").replaceFirstChar { it.uppercase() } + ", or remove them from " + removals.joinToString(" and ") + "."
}
