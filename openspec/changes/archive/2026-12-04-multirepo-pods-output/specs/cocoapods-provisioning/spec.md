## MODIFIED Requirements

### Requirement: Pods in the command results
`shogun new`, `shogun provision` and the worktree creation hook SHALL report, as lines in text, the folders that need `pod install` with their reason, and that the pods couldn't be prepared when that happened: the same notice the desktop app shows. Folders whose pods were cloned SHALL NOT be mentioned in text. In JSON they SHALL report `pods.cloned`, `pods.installNeeded` and `pods.error`.

#### Scenario: JSON output
- **WHEN** `shogun provision --json` cloned `iosApp/Pods` and `macApp` needs `pod install`
- **THEN** the JSON has `pods.cloned` `["iosApp"]` and `pods.installNeeded` with `macApp` and its reason

#### Scenario: Text output names only the folders that need pod install
- **WHEN** `shogun provision` cloned `iosApp/Pods` and `macApp` needs `pod install` because the base has no pods
- **THEN** the output has the line `macApp/Pods: pod install needed (the base has no pods)` and no line about `iosApp`

#### Scenario: Nothing to say about pods
- **WHEN** `shogun new TASK-12` cloned every pod folder of the new worktree
- **THEN** standard error has no line about pods

#### Scenario: Pods that couldn't be prepared
- **WHEN** `shogun new TASK-12` couldn't prepare the pods with the error `git failed`
- **THEN** standard error has the line `shogun: couldn't prepare the pods: git failed`

## ADDED Requirements

### Requirement: One pods notice for the command line and the desktop app
The command line and the desktop app SHALL take what they tell their user about a worktree's pods from one shared rule: the folders that need `pod install`, each with its reason, and the error when the pods couldn't be prepared, in that order. Each SHALL say it in its own words and language, and neither SHALL add or leave out an item of that notice.

#### Scenario: Same folders and reasons in both
- **WHEN** a worktree's pods were cloned in `iosApp`, `macApp` needs `pod install` because the base's pods differ, and the root folder needs it because the base has no pods
- **THEN** the command line's text and the desktop app's message both name `macApp` and the root folder, each with its reason, and neither names `iosApp`

#### Scenario: No notice in either
- **WHEN** a worktree's pods were all cloned, or it has no pod folders
- **THEN** neither the command line's text nor the desktop app's message says anything about pods

### Requirement: Pods in the results of a multirepo group
When `shogun new` creates a multirepo group, it SHALL report the pods of each worktree it creates as a single `shogun new` does in that repository: in text, the same lines on standard error, each prefixed with the repository's alias; in JSON, a `pods` object with `cloned`, `installNeeded` and `error` in that repository's entry of `repos`. Repositories whose worktree already existed, failed or was skipped SHALL report no pods.

#### Scenario: Text output names the folder that needs pod install
- **WHEN** the user runs `shogun new TASK-12 --repos app,api` in a multirepo, `app` declares `"cocoaPods": true`, its new worktree's `iosApp/Podfile.lock` differs from the base's `iosApp/Pods/Manifest.lock`, and `api` declares no Xcode provider
- **THEN** standard error has the line `shogun: app: iosApp/Pods: pod install needed (the base's pods differ from Podfile.lock)`, no pods line for `api`, and standard output has only the two worktree paths

#### Scenario: Text output of cloned pods and of pods that couldn't be prepared
- **WHEN** `app`'s new worktree got `iosApp/Pods` cloned from the base, and `mac`'s pods couldn't be prepared with the error `git failed`
- **THEN** standard error has `shogun: mac: couldn't prepare the pods: git failed` and no pods line for `app`

#### Scenario: JSON output
- **WHEN** the user runs `shogun new TASK-12 --repos app,api --json` and `app`'s new worktree needs `pod install` in `iosApp` because the base has no pods
- **THEN** `app`'s entry in `repos` has `pods` `{ "cloned": [], "installNeeded": [{ "folder": "iosApp", "reason": "base-has-no-pods" }], "error": null }`, and `api`'s entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`

#### Scenario: Repository already in the group
- **WHEN** `app` already has a worktree on `feature/TASK-12` and the user runs `shogun new TASK-12 --repos app --json`
- **THEN** `app` is reported as `existing`, no pods line is printed in text, and its JSON entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`, since its pods weren't prepared again
