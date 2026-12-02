# Spec Delta

## ADDED Requirements

### Requirement: Pods in the desktop app's creation flows
After the desktop app creates a worktree, from a task ID, from a branch or as part of a multirepo change, it SHALL tell its user which folders of that worktree need `pod install`, with the reason of each, and that the pods couldn't be prepared when that happened. Folders whose pods were cloned SHALL NOT be mentioned, and nothing SHALL be added when the worktree needs no `pod install`.

#### Scenario: New worktree needs pod install
- **WHEN** the user creates a worktree in the desktop app and `iosApp` needs `pod install` because the base's pods differ
- **THEN** the message saying the worktree was created also says `pod install` is needed in `iosApp` because the base's pods differ

#### Scenario: Lock at the root of the repository
- **WHEN** the tracked `Podfile.lock` is at the root of the repository and the base has no pods
- **THEN** the message says `pod install` is needed in the worktree's root because the base has no pods

#### Scenario: Pods cloned
- **WHEN** every pod folder of the new worktree got its pods cloned from the base
- **THEN** the message is the usual one, with no mention of pods

#### Scenario: Pods couldn't be prepared
- **WHEN** preparing the pods of the new worktree failed with an error
- **THEN** the message says the worktree was created and that its pods couldn't be prepared, with the error

#### Scenario: Multirepo change
- **WHEN** the user creates a multirepo change from the "New change" dialog and the `app` repository's new worktree needs `pod install` in `ios`
- **THEN** the dialog shows `app` as created together with the notice that `ios` needs `pod install` and why, and the other repositories without it

#### Scenario: Spanish
- **WHEN** the app's language is Spanish
- **THEN** the notice and its reasons are shown in Spanish
