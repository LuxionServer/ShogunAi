# Tasks

## 1. Core

- [x] 1.1 Add `pods: PodsPreparation` (default empty) to `GroupRepositoryResult` and fill it from the created worktree in `CreateGroupUseCase`; verify with a `CreateGroupUseCaseTest` case whose environment preparer reports a folder needing `pod install`

## 2. Desktop texts

- [x] 2.1 Add `podInstallNeeded`, `podInstallRoot`, `podInstallReason` and `podsPreparationFailed` to `Strings` with English and Spanish texts; verify the localization tests pass
- [x] 2.2 Add `Strings.podsNotice(pods)` in `ui/worktree/PodsNotice.kt`; verify with unit tests for no notice (empty and cloned only), a subfolder, the root folder, several folders, the error and Spanish

## 3. Single-repo creation

- [x] 3.1 Move `WorktreeSuccess` to `WorktreeSuccess.kt` and `successMessage`/`action` to `WorktreeSuccessMessage.kt`, lowering both caps in `ArchitectureExceptions.kt`; verify the architecture tests pass
- [x] 3.2 Carry `worktree.pods` in `WorktreeSuccess.Created` and append the notice to its message; through `WorktreeSuccess.Created.of(worktree)`, used by both creation from a task ID and from a branch; verify with tests of `Created.of` and `successMessage`

## 4. Multirepo New change

- [x] 4.1 Append the notice to a created repository's label in the "New change" dialog; verify with a test of the label

## 5. Docs and verification

- [x] 5.1 Update `docs/guide/providers.md`, `docs/agents.md` and their Spanish translations to say the desktop app also names the folders that need `pod install`
- [x] 5.2 Run `./gradlew test koverVerify`, raising any desktop floor that passes a whole percentage
- [x] 5.3 Check in the real app with `shogun headless start` that creating a worktree of a CocoaPods project whose base has no pods shows the notice

## Workflow follow-up

- Archive the change, updating `docs/roadmap.md` and `docs/roadmap.es.md`: remove the desktop notice bullet and add a follow-up bullet for `shogun group new` text output.
- Implementation commit, push, pull request to `develop` assigned to CiroFeliu.
