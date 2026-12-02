# Proposal

## Why

With `"cocoaPods": true`, creating a worktree clones the base repository's pods when they match, and says which folders still need `pod install` when they don't. Only `shogun new`, `shogun provision` and the worktree creation hook show that result: the desktop app clones the pods but tells its user nothing, so a worktree that can't build until `pod install` runs looks ready.

## What Changes

- The desktop app's message after creating a worktree (from a task ID or from a branch) names the folders that still need `pod install`, each with its reason, and says when the pods couldn't be prepared.
- The multirepo "New change" dialog shows the same notice next to each repository whose new worktree needs `pod install`.
- The multirepo group creation result in core carries the pods result of each worktree it creates, taken from the same CocoaPods preparation the single creation uses; nothing detects pods twice.
- English and Spanish texts for the notice and its reasons.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `cocoapods-provisioning`: adds a requirement for showing the folders that need `pod install` in the desktop app's creation flows.

## Impact

- `core`: `GroupRepositoryResult` gains the pods result of the worktree it created (`CreateGroupUseCase`).
- `desktopApp`: worktree creation success message (`ProjectWorktrees`, `WorktreeScreen`), multirepo "New change" dialog, new strings in `ui/i18n`. Code moves out of `ProjectWorktrees.kt` and `WorktreeScreen.kt`, which are at their length caps.
- Docs: providers guide and agents page (English and Spanish), roadmap.
