# Design

## Context

`PrepareCocoaPodsUseCase` returns a `PodsPreparation` (`cloned`, `installNeeded` with folder and reason, `error`). Every creation flow in core runs it through `PrepareWorktreeEnvironmentUseCase`, and the resulting `Worktree.pods` already reaches the desktop app after creating a worktree; the app ignores it. The multirepo flow (`CreateGroupUseCase`) keeps only the path and skipped commands and variables of each worktree in `GroupRepositoryResult`, dropping the pods.

`ProjectWorktrees.kt` (1366 lines) and `WorktreeScreen.kt` (481) are exactly at their length caps.

## Goals / Non-Goals

**Goals:**
- Show the pods result the core already computes, in the single-repo creation message and in the "New change" dialog.

**Non-Goals:**
- Running `pod install` from the app, or offering a button for it.
- Showing the folders whose pods were cloned: that is the expected outcome and would only lengthen the message.
- Showing pods in `shogun group new` (CLI) text output: it is a separate gap, left as a roadmap follow-up. `ShogunCli.kt` is at its cap too, so it deserves its own change.
- Pods when provisioning an existing worktree from the app: the app has no provision action today.

## Decisions

- **Carry the whole `PodsPreparation` in `WorktreeSuccess.Created` and `GroupRepositoryResult`.** The texts decide what to show; the result stays the same object the CLI prints, so there is no second detection and no lossy mapping. Alternative considered: a list of folders only, rejected because it drops the reason and the error.
- **One formatter for both flows.** A non-composable `Strings.podsNotice(pods): String?` in `ui/worktree/PodsNotice.kt` returns `null` when nothing needs attention, otherwise "pod install needed in: iosApp (the base's pods differ from Podfile.lock), …" or "couldn't prepare the pods: <error>". The creation message joins it with " · ", as the cleanup message joins its parts; the dialog joins it to the repository's "created" label the same way. The root folder (`.`) is shown as "the worktree's root" rather than `.`: the user runs `pod install` in the folder, so the CLI's `Pods` path isn't used here.
- **Reasons as one translated function** `podInstallReason(PodsInstallReason)` per language, with the same meaning as the CLI's texts.
- **Make room in capped files by moving code out.** `sealed interface WorktreeSuccess` moves from `ProjectWorktrees.kt` to its own `WorktreeSuccess.kt`, and `successMessage`/`PendingSuccess.action` move from `WorktreeScreen.kt` to `WorktreeSuccessMessage.kt`. Both caps are lowered to the files' new lengths; no cap is raised and no exception is added.
- **The success message keeps its action.** "Created" messages already have the "Copy launch command" action and so the long snackbar duration, which leaves time to read the notice.

## Risks / Trade-offs

- [Many pod folders make a long snackbar] → Projects have one or two `Podfile.lock`s in practice; the text lists folders without the CLI's `Pods` suffix to keep it short.
- [`GroupRepositoryResult` equality in existing tests] → The new field defaults to an empty `PodsPreparation`, so existing assertions stay valid.
