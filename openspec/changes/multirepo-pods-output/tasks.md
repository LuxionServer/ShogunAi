# Tasks

## 1. Shared pods text

- [ ] 1.1 Move `podsLines`, `podsFolder` and `podsReason` from `ShogunCli.kt` to a top-level `podsLines(pods)` in `cli/src/main/kotlin/app/luxion/shogunai/cli/PodsText.kt`, and call it from the single `shogun new`, `shogun provision` and the creation hook; verify with a `PodsTextTest` covering a cloned subfolder, the root folder (`Pods`), each install reason and the error, and that the existing pods tests in `ShogunCliTest` still pass

## 2. Group text output

- [ ] 2.1 In `newGroup`, print `podsLines(result.pods)` for each created repository on standard error as `shogun: <alias>: <line>`, right after its `created` line; verify with `MultirepoCommandsTest` cases for the scenarios "Text output names the folder that needs pod install" (stdout holds only the paths) and "Text output of cloned pods and of pods that couldn't be prepared"
- [ ] 2.2 Verify with a `MultirepoCommandsTest` case that a repository already in the group prints no pods line (scenario "Repository already in the group", text part)

## 3. Group JSON output

- [ ] 3.1 Add `pods` with `podsJson(result.pods)` to each entry of `repos` in `groupCreationJson`; verify with `MultirepoCommandsTest` cases for the scenarios "JSON output" (a created repository with `installNeeded`, another with the empty object) and "Repository already in the group" (an `existing` entry with the empty object)

## 4. Docs and verification

- [ ] 4.1 Update `docs/guide/cli.md` and `docs/guide/cli.es.md`: the group bullet says each created repository's pods lines are printed, and its `--json` description lists `pods`
- [ ] 4.2 Update `docs/guide/providers.md`, `docs/agents.md` and their Spanish translations to say `shogun new` also names the folders that need `pod install` when it creates a multirepo group
- [ ] 4.3 Run `./gradlew test koverVerify` and confirm `cli` keeps 100% of lines and branches and the architecture tests (file length caps, no comments) pass; `ShogunCli.kt` must stay under its cap, which this change never raises
- [ ] 4.4 Add a case to `MultirepoEndToEndTest` (its sandbox has its own home, so the machine's multirepo registry is never touched): a repository declaring `"cocoaPods": true` that tracks `iosApp/Podfile.lock` and whose base has no pods; `shogun new` prints the `pod install needed (the base has no pods)` line for it and `--json` has its `pods.installNeeded`; the case runs only on macOS, where pods are prepared; verify with `./gradlew :cli:e2eTest`

## Workflow follow-up

- Archive the change (`/opsx:archive`), removing the roadmap bullet from `docs/roadmap.md` and `docs/roadmap.es.md`, and adding, if still wanted, a follow-up bullet for the Flutter, Node and Python preparation reports in a group's output.
- Implementation commit, push, pull request to `develop` assigned to CiroFeliu.
