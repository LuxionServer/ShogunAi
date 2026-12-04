# Proposal

## Why

With `"cocoaPods": true`, creating a worktree clones the base repository's pods when they match its `Podfile.lock`, and reports the folders that still need `pod install` when they don't. The desktop app's multirepo "New change" dialog names those folders, but `shogun new` creating a multirepo group prints nothing about them. An agent creating a group from the command line gets an iOS worktree that can't build and isn't told why. This is the first gap listed under "Provisioning and resources of mobile stacks" in the roadmap.

It's also a sign of a wider problem: the command line and the desktop app each decide on their own what to say about pods, and they have already drifted apart. The desktop app names only the folders that need `pod install` and the preparation error. The command line also lists the folders whose pods were cloned.

## What Changes

- What to tell the user about a worktree's pods is decided once, in core: the folders that need `pod install` with their reason, and the error when the pods couldn't be prepared. The desktop app and the command line both read that notice, and each only words it, in its own language.
- `shogun new` creating a group prints each created worktree's pods notice on standard error, as a single `shogun new` does, prefixed with the repository's alias.
- Its `--json` object gains `pods` in each entry of `repos`: the same `{ cloned, installNeeded, error }` object `shogun new --json` has in a single repository.
- The text output of `shogun new`, `shogun provision` and the worktree creation hook stops listing the folders whose pods were cloned, as the desktop app already doesn't. The JSON keeps `pods.cloned`.
- Nothing new detects pods. The group creation result in core already carries each worktree's pods result, from the CocoaPods preparation every creation runs.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `cocoapods-provisioning`:
  - "Pods in the command results" changes: the text output no longer lists cloned folders.
  - New requirement: one pods notice shared by the command line and the desktop app.
  - New requirement: the pods report of `shogun new` creating a multirepo group, in text and in JSON.

## Impact

- `core`: a pods notice derived from `PodsPreparation`, next to it in the domain model.
- `cli`:
  - The pods text moves out of `ShogunCli.kt` into a file of its own and reads the notice.
  - `newGroup` prints it and `groupCreationJson` adds `pods`.
  - The tests that expected cloned lines change.
- `desktopApp`: `podsNotice` reads the same notice; its texts don't change.
- Docs: the command line guide's group section and JSON table, the providers guide and the agents page (English and Spanish), and the roadmap.
