# Design

## Context

See proposal.md, "Why".

How the pods report gets to each output today:

- Every worktree creation prepares its environment in core (`PrepareWorktreeEnvironmentUseCase`, wired in `ShogunEngine` with `PrepareCocoaPodsUseCase`), and the CocoaPods step returns a `PodsPreparation`: the folders whose pods were cloned, the folders that need `pod install` with their reason, and an error when the pods couldn't be prepared.
- The single `shogun new` gets it on the created `Worktree` and prints it with `podsLines` (private to `ShogunCli.kt`) on standard error, and with `podsJson` (`CommandJson.kt`) under `pods` in JSON.
- The archived `desktop-pod-install-notice` change made `CreateGroupUseCase` carry each created worktree's `PodsPreparation` in `GroupRepositoryResult.pods`. The desktop's "New change" dialog reads that field (`GroupRepositoryResult.label` in `NewChangeDialog.kt`, with `podsNotice`). That is the "detection" the dialog uses: there is no separate one.
- `shogun new` creating a group (`newGroup` in `ShogunCli.kt`) receives the same `GroupCreation`, but neither its text loop nor `groupCreationJson` (`MultirepoJson.kt`) reads `pods`.

So the data is already there. This change only prints it.

## Goals / Non-Goals

**Goals:**

- A group's text and JSON output carry each created worktree's pods report, worded and shaped exactly as the single `shogun new` does.
- One formatter for the pods lines, used by the single and the group creation.

**Non-Goals:**

- Changing how pods are detected, cloned or reported in core, or the desktop dialog.
- Reporting the other preparations (Flutter `pub get`, Node dependencies, Python environment) in a group's output. `GroupRepositoryResult` doesn't carry them yet; that is a separate roadmap follow-up if it's wanted.
- Reporting pods for repositories whose worktree already existed: their pods aren't prepared again by `shogun new`, and `shogun provision` reports them.

## Decisions

### Reuse core's result, not a second detection

The CLI reads `GroupRepositoryResult.pods`, already filled by `CreateGroupUseCase` from the same `PodsPreparation` the single creation returns. Detecting again in the CLI, for example by looking for `Podfile.lock` files in each new worktree, would duplicate the rules of `cocoapods-provisioning` (tracked by Git, compared with the base's `Manifest.lock`) and could disagree with what the creation actually did.

### Same lines as the single `shogun new`, with the alias as prefix

A single creation prints `shogun: iosApp/Pods: pod install needed (<reason>)`. A group already prefixes every repository's line with its alias (`app: created … on feature/TASK-12`, `shogun: app: couldn't create its worktree: …`), so a group prints `shogun: app: iosApp/Pods: pod install needed (<reason>)`, right after that repository's `created` line. The cloned folders and the preparation error are printed too, as in a single creation.

Alternative considered: print only the folders that need `pod install`, as the desktop dialog does. Rejected because the command line's contract (`cocoapods-provisioning`, "Pods in the command results") already reports the cloned folders in every other command, and agents reading the output shouldn't have to learn two formats for the same report.

The lines go to standard error, like every other per-repository line of a group, so standard output keeps only the worktree paths that scripts read.

### `pods` in every entry of the group's JSON

Each object in `repos` gets `pods`, built by the existing `podsJson`. Entries that weren't created have the empty object `{ "cloned": [], "installNeeded": [], "error": null }`, which is what `GroupRepositoryResult` holds for them. A key that is always present is easier for a JSON consumer than one that appears only on `created`, and it matches the single `shogun new --json`, whose `pods` is always there.

### Move the pods text out of `ShogunCli.kt`

`podsLines`, `podsFolder` and `podsReason` move from private functions of `ShogunCli.kt` to a top-level `podsLines` in a new `cli/.../PodsText.kt`, next to `PreparationText.kt`, which already holds the other preparation lines. `ShogunCli.kt` is near its length cap (3312 of 3363 lines), and AGENTS.md asks for new text in files of its own. Both the single creation, `shogun provision`, the creation hook and the group call the same function.

## Risks / Trade-offs

- [Consumers of the group's JSON that reject unknown keys] → Adding a key is backward compatible for the usual parsers; the JSON table in the command line guide documents it.
- [A group of several iOS repositories prints many lines] → One line per folder, each prefixed with its alias, and only for worktrees that were created; nothing is printed for a repository without CocoaPods.
