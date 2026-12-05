# Design

## Context

The emulator provider starts a worktree's emulator with `emulator -avd <AVD> -port <port> -read-only -no-boot-anim` (`emulatorCommand` in `LocalAndroidSdk.kt`), called from `StartWorktreeEmulatorUseCase`. Every worktree runs the same AVD read-only, which is what lets one AVD run once per worktree, but it also means the worktrees share their starting state and lose whatever they set up. Issue #340 also reports that the emulator's CoreAudio backend deadlocks often on Apple Silicon with macOS 27.

Removing a worktree goes through `WorktreeFolderRemoval`, shared by `CleanUpWorktreesUseCase` (`taxilane clean`, the desktop app's cleanup) and `RemoveWorktreeUseCase` (`taxilane remove`, the desktop app's removal). It already hosts per-worktree teardown steps (headless app, desktop turn, physical devices, custom pools).

## Decisions

### One change, not two

The issue's two parts touch the same command line, the same use case and the same spec requirement ("Start a worktree's emulator"), and the second part keeps the first's default. Splitting them would mean two delta specs editing that requirement in sequence and two pull requests for one issue. One change, one pull request closing #340.

### `-no-audio` by default; `audio` in `.taxilane.json` and `--audio` per start

Audio is off unless asked. The repository opts back in with a boolean `audio` option of the emulator provider, since an app that needs audio needs it for every developer and agent; a single start opts in with `taxilane emulator start --audio` (like `--no-window`). No machine setting: nothing in the issue asks for one and the desktop app's start keeps using the repository's option. Setting `hw.audioInput`/`hw.audioOutput` in `config.ini` was discarded: it would have to be written into every AVD and would hide the choice inside SDK files.

`audio` is parsed with the existing `optionalBoolean` (a string such as `"yes"` is rejected), added to the provider's owned option fields and written back by `emulatorOptions` only when `true`, so saving from the desktop app keeps it and an unset option stays absent.

### Clone the AVD in files, not with `avdmanager`

An AVD is a `<name>.ini` file in the AVD folder (with `path=` to its data folder, `path.rel=` and `target=`) plus that data folder, `<name>.avd`, holding `config.ini` and the disk images. `avdmanager` can create but not clone an AVD, and needs the optional command-line tools; Android Studio's "Duplicate" copies the files. The clone is made by:

1. Reading the base's `.ini` for its data folder (`path=`, falling back to `<AVD folder>/<base>.avd`). A missing `.ini` or data folder fails with `AvdProblem.FolderMissing`.
2. Deleting a leftover `<clone>.avd` with no `<clone>.ini` (an interrupted clone).
3. Copying the data folder to `<AVD folder>/<clone>.avd`. On macOS with `cp -c -R`, which clones the files on APFS (no extra space, near instant) and falls back to an ordinary copy on other file systems; elsewhere with a recursive Java copy. A failed copy deletes the partial folder and fails with `AvdProblem.CloneFailed`.
4. Deleting the copied `*.lock` entries (the emulator's `hardware-qemu.ini.lock`, `multiinstance.lock` and the like), which belong to the base's running instances.
5. Setting `AvdId=` and `avd.ini.displayname=` in the clone's `config.ini` to the clone's name, when present.
6. Writing `<clone>.ini` last, as the base's lines with `path=` set to the clone's data folder and `path.rel=` to `avd/<clone>.avd`. Because the `.ini` is written last, `emulator -list-avds` never sees a half-made clone, and "`.ini` exists" means "clone complete".

The emulator then runs `-avd <clone>` without `-read-only`.

### Clone names: `<base>__taxilane_<worktree key>`

The worktree key is the worktree folder's name with every character outside `[A-Za-z0-9._-]` replaced by `_`, cut to 40 characters, followed by `_` and the first 8 hexadecimal digits of the SHA-256 of the worktree's path. The folder name keeps clones recognisable in Android Studio's Device Manager; the hash keeps two projects' `TASK-123` worktrees apart. Including the base's name means a worktree started with another AVD (`--avd`, a changed setting) gets a clone of that one instead of running the wrong system image; removal deletes every clone ending in `__taxilane_<key>`.

`__taxilane_` is the marker that hides clones from the AVD choices: `LocalAndroidSdk.listAvds` filters out names containing it, so the start's choice, the project's AVD setting (`AppContainer`) and `CheckProviderToolsUseCase`'s count only see the user's AVDs.

### Errors in their own file

The three failures are one `AvdFailure` subclass of `WorktreeError` carrying a sealed `AvdProblem` (`CloneFailed`, `FolderMissing`, `DeleteFailed`), in `domain/model/AvdErrors.kt`, the way `CustomPoolFailure` does it: `WorktreeError.kt` is at its length cap. For the same reason the desktop cleanup's "has issues" check moved from `ProjectWorktrees.kt` to `ui/worktree/CleanupIssues.kt` to make room for the deleted AVD count.

### The AVD folder

`ANDROID_AVD_HOME`, then `$ANDROID_EMULATOR_HOME/avd`, then `$ANDROID_USER_HOME/avd`, then `<home>/.android/avd`, the order the emulator itself uses. It is computed in `LocalAndroidSdk` from its `environmentVariable` and `userHome` parameters, so tests pass a temporary folder and never touch the real home.

### Port: `AndroidSdk` grows; a helper file holds the file work

`AndroidSdk` gains `cloneAvd(base, worktreePath): String` (idempotent, returns the clone's name), `worktreeAvds(worktreePath): List<String>` and `deleteAvd(name)`, and `startEmulator` takes `audio`. The file work lives in a new `infrastructure/AvdFolders.kt` (`AvdFolders` class) that `LocalAndroidSdk` delegates to, keeping `LocalAndroidSdk.kt` within its length cap. `SharedDeviceStatesAndroidSdk` delegates the new calls. A new port was considered, but every caller already has the `AndroidSdk` and its fakes; a second port would need wiring through `EnginePorts` for no gain.

### Deleting a worktree's AVDs on removal

A `WorktreeAvdRemoval` use case plugged into `WorktreeFolderRemoval` runs in two steps:

- Before the folder is removed, with no side effect: when the repository declares the emulator provider, list the worktree's clones and, if it has any, resolve its emulator's serial from its port reservation (afterwards the worktree's folder, which that resolution needs, is gone). A worktree whose environment can't be resolved gets no serial; a listing that fails is reported (`AvdProblem.ListFailed`) and nothing is deleted.
- After the folder is removed: stop the emulator on that serial if it is online, wait until it leaves `adb`'s device list (polling every second, at most 30 seconds), since without `-read-only` it writes its quick-boot snapshot into the clone as it exits, then delete each clone, its `.ini` first so a half-deleted clone is never taken for a complete one. An emulator that doesn't stop or doesn't leave in time keeps the clones and is reported (`EmulatorDidNotExit` or `AvdProblem.EmulatorNotStopped`).

Stopping only after Git removed the folder means a removal Git refuses (local changes, a locked worktree) leaves the emulator running. Worktrees whose folder was already missing go through `git worktree prune` instead of the folder removal; after a successful prune their clones are deleted too, with no stop, since their port can no longer be resolved.

If Git can't remove the folder, the second step doesn't run and the clones stay, so a worktree that is still there keeps its device data. The result travels in `HolderClosing` (`deletedAvds`, `avdFailures`) into `CleanupReport` and the removal report; the CLI prints `deleted AVD <name>` and adds `avdsDeleted` to the `clean` and `remove` JSON, and the dry run of `clean` prints `would delete AVD <name>`. Deletion is unconditional (no `--delete-avds` flag, unlike `--delete-simulators`): the issue's criterion is that a cleaned worktree's AVD is deleted, and a clone has no use without its worktree. The desktop app's cleanup result counts deleted AVDs; showing the AVDs it couldn't delete is left as a roadmap follow-up, since the desktop's cleanup issues view would need a new section.

Orphaned clones (of worktrees removed outside Taxilane) are not looked for in this change; it is listed as a follow-up in the roadmap.

## Risks

- The first start of a worktree copies the base AVD; off APFS that is several GB and some seconds to minutes, inside the start's wait. The boot timeout only starts counting after the launch, so a slow copy doesn't time the boot out.
- The copied disk image overlays (`*.qcow2`) reference their backing images. Reading the headers of real AVDs (read only) showed relative names (`userdata-qemu.img`, `cache.img`, `encryptionkey.img`), resolved next to the overlay, so a clone's overlays sit on the clone's own copies. Ciro still validates by hand, after the tests, that two worktrees started at once keep separate data and survive a restart.
- A removal that can't resolve the worktree's serial deletes its clones without stopping an emulator that might still run them; the emulator then keeps its open files until it exits.
- Two concurrent starts of the same worktree could both clone. Starts of one worktree are not serialized today either; the second copy would fail on the existing folder and be reported, and the next start works.
- Existing worktrees running the shared base read-only keep running until stopped; their next start clones the base.

## Coverage and architecture

No new `@Serializable` class, no new exclusion and no entry in `ArchitectureExceptions.kt`. `AvdFolders` takes `osName` and the copy command runs through `ShellCommandExecutor`, so the macOS and other paths are both covered on the macOS job.
