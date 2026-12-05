# cocoapods-provisioning Specification

## Purpose
Gives a new or provisioned worktree of a CocoaPods project the pods it needs to build, cloned from the base repository when they match its lock, and says where `pod install` is still needed.

## Requirements

### Requirement: Pods only when declared on macOS
The system SHALL clone pods only when the repository declares the Xcode provider with `"cocoaPods": true` and Taxilane runs on macOS. Otherwise creating and provisioning a worktree SHALL NOT read, clone or report pods.

#### Scenario: Option not declared
- **WHEN** the repository declares `{ "xcode": {} }` and a worktree is created
- **THEN** no `Pods/` folder is cloned and the result reports no pods

#### Scenario: Other operating system
- **WHEN** the repository declares `{ "xcode": { "cocoaPods": true } }` and Taxilane runs on Linux
- **THEN** the option is ignored without an error

### Requirement: Find the pod folders of a worktree
The pod folders SHALL be the folders of the new worktree that contain a `Podfile.lock` tracked by Git, at any depth. A `Podfile.lock` that isn't tracked SHALL be ignored.

#### Scenario: Lock in a subfolder
- **WHEN** the repository tracks `iosApp/Podfile.lock`
- **THEN** `iosApp` is a pod folder of the worktree

#### Scenario: Untracked lock
- **WHEN** `Podfile.lock` is ignored by Git
- **THEN** no pod folder is found and nothing is cloned or reported

### Requirement: Clone matching pods from the base repository
For each pod folder whose `Pods` doesn't exist in the worktree, the system SHALL clone the base repository's `Pods` into it with copy-on-write when the base's `Pods/Manifest.lock` has the same content as the worktree's `Podfile.lock`. It SHALL never fall back to a full copy.

#### Scenario: Lock matches
- **WHEN** the worktree's `iosApp/Podfile.lock` equals the base's `iosApp/Pods/Manifest.lock`
- **THEN** the worktree gets `iosApp/Pods` cloned from the base and the result reports it as cloned

#### Scenario: Pods already present
- **WHEN** the worktree already has `iosApp/Pods`, for example on a second provisioning
- **THEN** it is left unchanged and not reported

### Requirement: Report where pod install is needed
When a pod folder has no `Pods` and they can't be cloned, because the base has no `Pods/Manifest.lock`, it differs from the worktree's `Podfile.lock`, or the clone fails, the system SHALL leave no partial `Pods` and SHALL report the folder as needing `pod install`, with the reason.

#### Scenario: Base out of date
- **WHEN** the worktree's branch changed `Podfile.lock` and the base's `Pods/Manifest.lock` is older
- **THEN** nothing is cloned and the result says `iosApp` needs `pod install` because the base's pods differ

#### Scenario: Base without pods
- **WHEN** the base repository never ran `pod install`
- **THEN** the result says the folder needs `pod install` because the base has no pods

#### Scenario: Clone not possible
- **WHEN** the base is on a volume without copy-on-write and the clone fails
- **THEN** the partial `Pods` is removed and the result says the folder needs `pod install` because the clone failed

### Requirement: Pods never fail the worktree
Cloning pods SHALL happen in every creation flow and when provisioning an existing worktree, after the files are copied and before the post-creation commands run. A failure to clone or report pods SHALL NOT fail or roll back the worktree.

#### Scenario: Post-creation command after the clone
- **WHEN** the repository declares `pod install` as a post-creation command and the pods were cloned
- **THEN** `pod install` runs with the cloned `Pods` already in place

#### Scenario: Unexpected error
- **WHEN** listing the tracked locks fails
- **THEN** the worktree is created and the result reports that the pods couldn't be prepared

### Requirement: Pods in the command results
`taxilane new`, `taxilane provision` and the worktree creation hook SHALL report, as lines in text, the folders that need `pod install` with their reason, and that the pods couldn't be prepared when that happened: the same notice the desktop app shows. Folders whose pods were cloned SHALL NOT be mentioned in text. In JSON they SHALL report `pods.cloned`, `pods.installNeeded` and `pods.error`.

#### Scenario: JSON output
- **WHEN** `taxilane provision --json` cloned `iosApp/Pods` and `macApp` needs `pod install`
- **THEN** the JSON has `pods.cloned` `["iosApp"]` and `pods.installNeeded` with `macApp` and its reason

#### Scenario: Text output names only the folders that need pod install
- **WHEN** `taxilane provision` cloned `iosApp/Pods` and `macApp` needs `pod install` because the base has no pods
- **THEN** the output has the line `macApp/Pods: pod install needed (the base has no pods)` and no line about `iosApp`

#### Scenario: Nothing to say about pods
- **WHEN** `taxilane new TASK-12` cloned every pod folder of the new worktree
- **THEN** standard error has no line about pods

#### Scenario: Pods that couldn't be prepared
- **WHEN** `taxilane new TASK-12` couldn't prepare the pods with the error `git failed`
- **THEN** standard error has the line `taxilane: couldn't prepare the pods: git failed`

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

### Requirement: One pods notice for the command line and the desktop app
The command line and the desktop app SHALL take what they tell their user about a worktree's pods from one shared rule: the folders that need `pod install`, each with its reason, and the error when the pods couldn't be prepared, in that order. Each SHALL say it in its own words and language, and neither SHALL add or leave out an item of that notice.

#### Scenario: Same folders and reasons in both
- **WHEN** a worktree's pods were cloned in `iosApp`, `macApp` needs `pod install` because the base's pods differ, and the root folder needs it because the base has no pods
- **THEN** the command line's text and the desktop app's message both name `macApp` and the root folder, each with its reason, and neither names `iosApp`

#### Scenario: No notice in either
- **WHEN** a worktree's pods were all cloned, or it has no pod folders
- **THEN** neither the command line's text nor the desktop app's message says anything about pods

### Requirement: Pods in the results of a multirepo group
When `taxilane new` creates a multirepo group, it SHALL report the pods of each worktree it creates as a single `taxilane new` does in that repository: in text, the same lines on standard error, each prefixed with the repository's alias; in JSON, a `pods` object with `cloned`, `installNeeded` and `error` in that repository's entry of `repos`. Repositories whose worktree already existed, failed or was skipped SHALL report no pods.

#### Scenario: Text output names the folder that needs pod install
- **WHEN** the user runs `taxilane new TASK-12 --repos app,api` in a multirepo, `app` declares `"cocoaPods": true`, its new worktree's `iosApp/Podfile.lock` differs from the base's `iosApp/Pods/Manifest.lock`, and `api` declares no Xcode provider
- **THEN** standard error has the line `taxilane: app: iosApp/Pods: pod install needed (the base's pods differ from Podfile.lock)`, no pods line for `api`, and standard output has only the two worktree paths

#### Scenario: Text output of cloned pods and of pods that couldn't be prepared
- **WHEN** `app`'s new worktree got `iosApp/Pods` cloned from the base, and `mac`'s pods couldn't be prepared with the error `git failed`
- **THEN** standard error has `taxilane: mac: couldn't prepare the pods: git failed` and no pods line for `app`

#### Scenario: JSON output
- **WHEN** the user runs `taxilane new TASK-12 --repos app,api --json` and `app`'s new worktree needs `pod install` in `iosApp` because the base has no pods
- **THEN** `app`'s entry in `repos` has `pods` `{ "cloned": [], "installNeeded": [{ "folder": "iosApp", "reason": "base-has-no-pods" }], "error": null }`, and `api`'s entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`

#### Scenario: Repository already in the group
- **WHEN** `app` already has a worktree on `feature/TASK-12` and the user runs `taxilane new TASK-12 --repos app --json`
- **THEN** `app` is reported as `existing`, no pods line is printed in text, and its JSON entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`, since its pods weren't prepared again
