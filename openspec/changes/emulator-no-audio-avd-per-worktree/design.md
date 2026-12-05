# Design

## Context

The emulator provider starts a worktree's emulator with `emulator -avd <AVD> -port <port> -read-only -no-boot-anim` (`emulatorCommand` in `LocalAndroidSdk.kt`), called from `StartWorktreeEmulatorUseCase`. Every worktree runs the same AVD read-only, which is what lets one AVD run once per worktree, but it also means the worktrees share their starting state and lose whatever they set up. Issue #340 also reports that the emulator's CoreAudio backend deadlocks often on Apple Silicon with macOS 27.

Removing a worktree goes through `WorktreeFolderRemoval`, shared by `CleanUpWorktreesUseCase` (`shogun clean`, the desktop app's cleanup) and `RemoveWorktreeUseCase` (`shogun remove`, the desktop app's removal). It already hosts per-worktree teardown steps (headless app, desktop turn, physical devices, custom pools).

## Decisions

### One change, not two

The issue's two parts touch the same command line, the same use case and the same spec requirement ("Start a worktree's emulator"), and the second part keeps the first's default. Splitting them would mean two delta specs editing that requirement in sequence and two pull requests for one issue. One change, one pull request closing #340.

### `-no-audio` by default; `audio` in `.shogunai.json` and `--audio` per start

Audio is off unless asked. The repository opts back in with a boolean `audio` option of the emulator provider, since an app that needs audio needs it for every developer and agent; a single start opts in with `shogun emulator start --audio` (like `--no-window`). No machine setting: nothing in the issue asks for one and the desktop app's start keeps using the repository's option. Setting `hw.audioInput`/`hw.audioOutput` in `config.ini` was discarded: it would have to be written into every AVD and would hide the choice inside SDK files.

`audio` is parsed with the existing `optionalBoolean` (a string such as `"yes"` is rejected), added to the provider's owned option fields and written back by `emulatorOptions` only when `true`, so saving from the desktop app keeps it and an unset option stays absent.

### Clone the AVD in files, not with `avdmanager`

An AVD is a `<name>.ini` file in the AVD folder (with `path=` to its data folder, `path.rel=` and `target=`) plus that data folder, `<name>.avd`, holding `config.ini` and the disk images. `avdmanager` can create but not clone an AVD, and needs the optional command-line tools; Android Studio's "Duplicate" copies the files. The clone is made by:

1. Reading the base's `.ini` for its data folder (`path=`, falling back to `<AVD folder>/<base>.avd`). A missing data folder fails with `AvdFolderMissing`.
2. Deleting a leftover `<clone>.avd` with no `<clone>.ini` (an interrupted clone).
3. Copying the data folder to `<AVD folder>/<clone>.avd`. On macOS with `cp -c -R`, which clones the files on APFS (no extra space, near instant) and falls back to an ordinary copy on other file systems; elsewhere with a recursive Java copy. A failed copy deletes the partial folder and fails with `AvdCloneFailed`.
4. Deleting the copied `*.lock` entries (the emulator's `hardware-qemu.ini.lock`, `multiinstance.lock` and the like), which belong to the base's running instances.
5. Setting `AvdId=` and `avd.ini.displayname=` in the clone's `config.ini` to the clone's name, when present.
6. Writing `<clone>.ini` last, as the base's lines with `path=` set to the clone's data folder and `path.rel=` to `avd/<clone>.avd`. Because the `.ini` is written last, `emulator -list-avds` never sees a half-made clone, and "`.ini` exists" means "clone complete".

The emulator then runs `-avd <clone>` without `-read-only`.

### Clone names: `<base>__shogun_<worktree key>`

The worktree key is the worktree folder's name with every character outside `[A-Za-z0-9._-]` replaced by `_`, cut to 40 characters, followed by `_` and the first 8 hexadecimal digits of the SHA-256 of the worktree's path. The folder name keeps clones recognisable in Android Studio's Device Manager; the hash keeps two projects' `TASK-123` worktrees apart. Including the base's name means a worktree started with another AVD (`--avd`, a changed setting) gets a clone of that one instead of running the wrong system image; removal deletes every clone ending in `__shogun_<key>`.

`__shogun_` is the marker that hides clones from the AVD choices: `LocalAndroidSdk.listAvds` filters out names containing it, so the start's choice, the project's AVD setting (`AppContainer`) and `CheckProviderToolsUseCase`'s count only see the user's AVDs.

### The AVD folder

`ANDROID_AVD_HOME`, then `$ANDROID_EMULATOR_HOME/avd`, then `$ANDROID_USER_HOME/avd`, then `<home>/.android/avd`, the order the emulator itself uses. It is computed in `LocalAndroidSdk` from its `environmentVariable` and `userHome` parameters, so tests pass a temporary folder and never touch the real home.

### Port: `AndroidSdk` grows; a helper file holds the file work

`AndroidSdk` gains `cloneAvd(base, worktreePath): String` (idempotent, returns the clone's name), `worktreeAvds(worktreePath): List<String>` and `deleteAvd(name)`, and `startEmulator` takes `audio`. The file work lives in a new `infrastructure/AvdFolders.kt` (`AvdFolders` class) that `LocalAndroidSdk` delegates to, keeping `LocalAndroidSdk.kt` within its length cap. `SharedDeviceStatesAndroidSdk` delegates the new calls. A new port was considered, but every caller already has the `AndroidSdk` and its fakes; a second port would need wiring through `EnginePorts` for no gain.

### Deleting a worktree's AVDs on removal

A `WorktreeAvdRemoval` use case plugged into `WorktreeFolderRemoval` runs in two steps:

- Before the folder is removed: when the repository declares the emulator provider and the worktree has clones, stop its emulator if its reserved console port is online (it would otherwise keep writing to files about to be deleted). Errors here are reported as AVD failures and the clones are kept.
- After the folder is removed: delete each clone's `.ini` and data folder, collecting the deleted names and the failures.

If Git can't remove the folder, the second step doesn't run and the clones stay, so a worktree that is still there keeps its device data. The result travels in `HolderClosing` (`deletedAvds`, `avdFailures`) into `CleanupReport` and the removal report; the CLI prints `deleted AVD <name>` and adds `avdsDeleted` to the `clean` and `remove` JSON, and the dry run of `clean` prints `would delete AVD <name>`. Deletion is unconditional (no `--delete-avds` flag, unlike `--delete-simulators`): the issue's criterion is that a cleaned worktree's AVD is deleted, and a clone has no use without its worktree. The desktop app's cleanup result counts deleted AVDs.

Orphaned clones (of worktrees removed outside ShogunAi) are not looked for in this change; it is listed as a follow-up in the roadmap.

## Risks

- The first start of a worktree copies the base AVD; off APFS that is several GB and some seconds to minutes, inside the start's wait. The boot timeout only starts counting after the launch, so a slow copy doesn't time the boot out.
- The copied disk image overlays (`*.qcow2`) reference their backing images by path. Overlays on the system image point into the SDK and stay valid; if an overlay pointed to a file inside the base's own folder, the clone would read the base's data under its own writes. Android Studio's Duplicate copies the folder the same way. Ciro validates by hand, after the tests, that two worktrees started at once keep separate data and survive a restart.
- Two concurrent starts of the same worktree could both clone. Starts of one worktree are not serialized today either; the second copy would fail on the existing folder and be reported, and the next start works.
- Existing worktrees running the shared base read-only keep running until stopped; their next start clones the base.

## Coverage and architecture

No new `@Serializable` class, no new exclusion and no entry in `ArchitectureExceptions.kt`. `AvdFolders` takes `osName` and the copy command runs through `ShellCommandExecutor`, so the macOS and other paths are both covered on the macOS job.
