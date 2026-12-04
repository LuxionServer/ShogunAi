# Tasks

## 1. Shared pods notice in core

- [ ] 1.1 Add `PodsNotice(installNeeded, error)` and the derived `PodsPreparation.notice` (`null` when no folder needs `pod install` and there is no error) in `core/.../domain/model/CocoaPods.kt`; verify with a core test for: no notice when empty, none when only cloned, folders in order, the error alone, and folders with the error (scenarios "Same folders and reasons in both" and "No notice in either", core side)

## 2. Desktop app reads the notice

- [ ] 2.1 Make `Strings.podsNotice` word `pods.notice` instead of reading `installNeeded` and `error` itself, with no change to its texts; verify the existing `PodsNoticeTest` passes unchanged

## 3. Command line reads the notice

- [ ] 3.1 Move `podsLines`, `podsFolder` and `podsReason` from `ShogunCli.kt` to a top-level `podsLines(notice)` in `cli/src/main/kotlin/app/luxion/shogunai/cli/PodsText.kt`, wording `PodsPreparation.notice` with no cloned lines, and call it from the single `shogun new`, `shogun provision` and the creation hook; verify with a `PodsTextTest` for the root folder (`Pods`), a subfolder, each install reason, the error and no notice
- [ ] 3.2 Update the `ShogunCliTest` cases that expected `(cloned from the base)`, and the `preparationLines` example in `PythonEnvironmentTextTest`, to the scenarios "Text output names only the folders that need pod install", "Nothing to say about pods" and "Pods that couldn't be prepared"; verify `./gradlew :cli:test` passes

## 4. Group output

- [ ] 4.1 In `newGroup`, print `podsLines(result.pods.notice)` for each created repository on standard error as `shogun: <alias>: <line>`, right after its `created` line; verify with `MultirepoCommandsTest` cases for the group scenarios "Text output names the folder that needs pod install" (stdout holds only the paths), "Text output of cloned pods and of pods that couldn't be prepared" and "Repository already in the group" (no pods line)
- [ ] 4.2 Add `pods` with `podsJson(result.pods)` to each entry of `repos` in `groupCreationJson`; verify with `MultirepoCommandsTest` cases for the group scenarios "JSON output" and "Repository already in the group" (an `existing` entry with the empty object)
- [ ] 4.3 Add a case to `MultirepoEndToEndTest` (its sandbox has its own home, so the machine's multirepo registry is never touched): a repository declaring `"cocoaPods": true` that tracks `iosApp/Podfile.lock` and whose base has no pods; `shogun new` prints the `pod install needed (the base has no pods)` line for it and `--json` has its `pods.installNeeded`; the case runs only on macOS, where pods are prepared; verify with `./gradlew :cli:e2eTest`

## 5. Docs and verification

- [ ] 5.1 Update `docs/guide/cli.md` and `docs/guide/cli.es.md`: the group bullet says each created repository's pods notice is printed, and its `--json` description lists `pods`
- [ ] 5.2 Update `docs/guide/providers.md`, `docs/agents.md` and their Spanish translations: `shogun new` also names the folders that need `pod install` when it creates a multirepo group, and the command line and the desktop app give the same notice, with the cloned folders only in JSON
- [ ] 5.3 Run `./gradlew test koverVerify` and confirm `core` and `cli` keep 100% of lines and branches, no desktop floor drops, and the architecture tests (file length caps, no comments) pass; `ShogunCli.kt` must stay under its cap, which this change never raises

## Workflow follow-up

- Archive the change (`/opsx:archive`), removing the roadmap bullet from `docs/roadmap.md` and `docs/roadmap.es.md`, and adding, if still wanted, a follow-up bullet for the Flutter, Node and Python preparation reports in a group's output.
- In the handoff note, flag for the next release's notes that the text output no longer lists cloned pod folders.
- Implementation commit, push, pull request to `develop` assigned to CiroFeliu.
