# Proposal

## Why

With `"cocoaPods": true`, creating a worktree clones the base repository's pods when they match its `Podfile.lock`, and reports the folders that still need `pod install` when they don't. `shogun new` in a single repository prints that report, and so does the desktop app's multirepo "New change" dialog. However, `shogun new` creating a multirepo group throws it away. An agent creating a group from the command line gets an iOS worktree that can't build and isn't told why. This is the first gap listed under "Provisioning and resources of mobile stacks" in the roadmap.

## What Changes

- `shogun new <id>` creating a group prints the pods report of each worktree it creates, as the lines `shogun new <id>` prints in a single repository, prefixed with the repository's alias, on standard error.
- Its `--json` object gains `pods` in each created repository: the same `{ cloned, installNeeded, error }` object `shogun new --json` has in a single repository.
- Nothing new detects pods. The group creation result in core already carries each worktree's pods result, taken from the CocoaPods preparation that every creation runs, and the desktop dialog already shows it; the command line now prints it too.
- The text of the pods report moves out of `ShogunCli.kt` into a file of its own, so the single and the group creation share one formatter.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `cocoapods-provisioning`: adds a requirement for the pods report of `shogun new` creating a multirepo group, in text and in JSON, next to the existing "Pods in the command results" for single worktrees.

## Impact

- `cli`: group creation output in `ShogunCli.kt` (`newGroup`), `groupCreationJson` in `MultirepoJson.kt`, and the pods text moved to its own file. Tests in `cli`.
- `core` and `desktopApp`: unchanged.
- Docs: the command line guide's group section and JSON table, the providers guide and the agents page (English and Spanish), and the roadmap.
