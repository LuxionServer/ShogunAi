# Proposal

Issue: #340

## Why

The emulator provider launches every worktree's emulator as `emulator -avd <AVD> -port <port> -read-only -no-boot-anim`, which causes two problems.
On Apple Silicon with macOS 27 the emulator crashes often from a deadlock in its CoreAudio backend, and since Taxilane starts every emulator, it is the place for a lasting fix.
And because every worktree runs the same AVD read-only, they all start from the same app state and nothing set up in a worktree (sign-in, permissions, data) survives a restart.

## What Changes

- `taxilane emulator start` (and the desktop app's start) launches the emulator with `-no-audio` by default.
- A repository can keep audio with `"audio": true` in `"providers": { "emulator": { … } }` of `.taxilane.json`, and a single start can ask for it with `taxilane emulator start --audio`.
- Each worktree gets its own AVD, cloned from the chosen base AVD the first time its emulator starts (its `.avd` folder and `.ini` copied, with `path=` and the AVD's own name fixed), and the emulator runs that clone without `-read-only`, so its data survives restarts and is never shared with another worktree.
- The clones are hidden from the AVD choices (the project's AVD setting, the doctor's AVD count and the base AVD choice).
- Removing a worktree (`taxilane clean`, `taxilane remove` and the desktop app's removal and cleanup) stops its emulator if it is running and deletes its cloned AVDs, reporting what it deleted.
- **BREAKING** for users relying on emulators keeping audio or starting from the base AVD's latest state on every start: the first start of a worktree copies the base AVD once, and later changes to the base no longer reach that worktree.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `emulator-provider`: the start requirement launches the worktree's own AVD instead of the shared AVD in read-only mode, and without audio unless asked; new requirements for keeping audio, cloning one AVD per worktree, hiding the clones from AVD choices and deleting them when the worktree is removed.

## Impact

- `core`: `EmulatorProvider` (new `audio` option) and its `.taxilane.json` parsing and writing; `AndroidSdk` port (start with audio, clone, list and delete a worktree's AVDs) and `LocalAndroidSdk` with a new AVD folder helper; `StartWorktreeEmulatorUseCase`; `WorktreeFolderRemoval`, the cleanup and removal reports.
- `cli`: `emulator start --audio`, the `clean` and `remove` output and JSON (`avdsDeleted`), help text.
- `desktopApp`: wiring of the new removal step; the cleanup result counts deleted AVDs.
- Docs: `docs/guide/configuration.md`, `docs/guide/cli.md`, `docs/guide/providers.md` and their Spanish translations; roadmap.
- Disk: a clone takes as much space as the base AVD's data on file systems without copy-on-write (on APFS it is cloned).
