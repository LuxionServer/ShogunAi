## ADDED Requirements

### Requirement: Pods in the results of a multirepo group
When `shogun new` creates a multirepo group, it SHALL report the pods of each worktree it creates as a single `shogun new` does in that repository: in text, the same lines on standard error, each prefixed with the repository's alias; in JSON, a `pods` object with `cloned`, `installNeeded` and `error` in that repository's entry of `repos`. Repositories whose worktree already existed, failed or was skipped SHALL report no pods.

#### Scenario: Text output names the folder that needs pod install
- **WHEN** the user runs `shogun new TASK-12 --repos app,api` in a multirepo, `app` declares `"cocoaPods": true`, its new worktree's `iosApp/Podfile.lock` differs from the base's `iosApp/Pods/Manifest.lock`, and `api` declares no Xcode provider
- **THEN** standard error has the line `shogun: app: iosApp/Pods: pod install needed (the base's pods differ from Podfile.lock)`, no pods line for `api`, and standard output has only the two worktree paths

#### Scenario: Text output of cloned pods and of pods that couldn't be prepared
- **WHEN** `app`'s new worktree got `iosApp/Pods` cloned from the base, and `mac`'s pods couldn't be prepared with the error `git failed`
- **THEN** standard error has `shogun: app: iosApp/Pods (cloned from the base)` and `shogun: mac: couldn't prepare the pods: git failed`

#### Scenario: JSON output
- **WHEN** the user runs `shogun new TASK-12 --repos app,api --json` and `app`'s new worktree needs `pod install` in `iosApp` because the base has no pods
- **THEN** `app`'s entry in `repos` has `pods` `{ "cloned": [], "installNeeded": [{ "folder": "iosApp", "reason": "base-has-no-pods" }], "error": null }`, and `api`'s entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`

#### Scenario: Repository already in the group
- **WHEN** `app` already has a worktree on `feature/TASK-12` and the user runs `shogun new TASK-12 --repos app --json`
- **THEN** `app` is reported as `existing`, no pods line is printed in text, and its JSON entry has `pods` `{ "cloned": [], "installNeeded": [], "error": null }`, since its pods weren't prepared again
