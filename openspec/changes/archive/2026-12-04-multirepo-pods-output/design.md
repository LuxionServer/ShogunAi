# Design

## Context

See proposal.md, "Why".

How the pods report gets to each output today:

- Every worktree creation prepares its environment in core (`PrepareWorktreeEnvironmentUseCase`, wired in `ShogunEngine` with `PrepareCocoaPodsUseCase`). The CocoaPods step returns a `PodsPreparation` with three parts:
  - the folders whose pods were cloned;
  - the folders that need `pod install`, with their reason;
  - an error when the pods couldn't be prepared.
- The single `shogun new` gets it on the created `Worktree`. It prints it with `podsLines`, private to `ShogunCli.kt`, on standard error: cloned folders, folders that need `pod install` and the error. In JSON it goes under `pods`, through `podsJson` (`CommandJson.kt`). `shogun provision` and the creation hook use the same two functions.
- The archived `desktop-pod-install-notice` change made `CreateGroupUseCase` carry each created worktree's `PodsPreparation` in `GroupRepositoryResult.pods`.
  - The desktop app words it with `Strings.podsNotice` (`ui/worktree/PodsNotice.kt`): only the folders that need `pod install` and the error. It does so after a single creation and in the "New change" dialog (`GroupRepositoryResult.label`).
  - That is the "detection" the dialog uses: there is no separate one.
- `shogun new` creating a group (`newGroup` in `ShogunCli.kt`) receives the same `GroupCreation`, but neither its text loop nor `groupCreationJson` (`MultirepoJson.kt`) reads `pods`.

So the data is already there, but each side chooses on its own which parts of it to tell, and they already disagree on the cloned folders.

## Goals / Non-Goals

**Goals:**

- One place, in core, decides what a worktree's pods notice holds. The command line and the desktop app only word it.
- A group's text and JSON output carry each created worktree's pods, as the single `shogun new` does.

**Non-Goals:**

- Changing how pods are detected, cloned or prepared.
- Changing the desktop app's texts or translations.
- Sharing the words themselves between both sides. The desktop app is translated and has its own phrasing ("pod install needed in iosApp (…)"); the command line is English-only and prints one line per folder, which agents parse. They share the content, not the sentence.
- Reporting the other preparations (Flutter `pub get`, Node dependencies, Python environment) in a group's output, or changing their lines. `GroupRepositoryResult` doesn't carry them, and the desktop app shows none of them. That is a separate roadmap follow-up if it's wanted.
- Reporting pods for repositories whose worktree already existed. `shogun new` doesn't prepare their pods again, and `shogun provision` reports them.

## Decisions

### The notice is a value in core, derived from `PodsPreparation`

`PodsPreparation` gets a derived `notice: PodsNotice?` in `domain/model/CocoaPods.kt`:

- `PodsNotice` holds `installNeeded: List<PodsInstallNeeded>` and `error: String?`.
- `notice` is `null` when there is nothing to say: no folder needs `pod install` and there was no error.

Both sides read it:

- `Strings.podsNotice` in the desktop app becomes a wording of `pods.notice`.
- The command line's `podsLines` becomes a wording of the same value.

Neither looks at `cloned` any more for text. Which items are a notice, and the order they come in, is fixed by one `core` function covered by one test. A future change to what is reported (a new reason, or a new kind of item) lands in both outputs, or fails to compile in the one that doesn't handle it.

Alternatives considered:

- Keep each side's selection and add a test that compares them. Rejected: `cli` and `desktopApp` don't depend on each other, so the test would have to duplicate both selections, which is the drift it is meant to catch.
- Move the English sentences into core as well. Rejected: the desktop app's texts are translated through `Strings`, and its sentence groups folders into one line while the command line keeps one line per folder.

### The command line's text stops listing cloned folders

With the notice shared, the command line's text says what the desktop app says. The line `iosApp/Pods (cloned from the base)` disappears from `shogun new`, `shogun provision` and the creation hook. The folders that need `pod install` and the error keep their current wording, so scripts or agents that look for `pod install needed` see no change. `pods.cloned` stays in JSON: it's data about the worktree, not a notice, and removing it would break JSON consumers.

### Same lines in a group, with the alias as prefix

A single creation prints `shogun: iosApp/Pods: pod install needed (<reason>)`. A group already prefixes every repository's line with its alias (`app: created … on feature/TASK-12`, `shogun: app: couldn't create its worktree: …`). So a group prints `shogun: app: iosApp/Pods: pod install needed (<reason>)`, right after that repository's `created` line. The lines go to standard error, like every other per-repository line of a group, and standard output keeps only the worktree paths that scripts read.

### `pods` in every entry of the group's JSON

Each object in `repos` gets `pods`, built by the existing `podsJson`. Entries that weren't created have `{ "cloned": [], "installNeeded": [], "error": null }`, which is what `GroupRepositoryResult` holds for them. A key that is always present is easier for a JSON consumer than one that appears only on `created`. It also matches the single `shogun new --json`, whose `pods` is always there.

### Move the pods text out of `ShogunCli.kt`

`podsLines`, `podsFolder` and `podsReason` move out of `ShogunCli.kt`, where they are private functions. They become a top-level `podsLines(notice)` in a new `cli/.../PodsText.kt`, next to `PreparationText.kt`, which already holds the other preparation lines.

`ShogunCli.kt` is near its length cap (3312 of 3363 lines), and AGENTS.md asks for new text in files of its own. The single creation, `shogun provision`, the creation hook and the group all call the same function.

## Risks / Trade-offs

- [Someone relied on the `(cloned from the base)` line in text] → The text output isn't a stable interface: the JSON is, and it keeps `pods.cloned`. The handoff note of this change flags it for the next release's notes, which are written by hand when releasing.
- [Consumers of the group's JSON that reject unknown keys] → Adding a key is backward compatible for the usual parsers; the JSON table in the command line guide documents it.
- [A group of several iOS repositories prints many lines] → One line per folder that needs `pod install`, each prefixed with its alias, and only for worktrees that were created. Nothing is printed for a repository whose pods were cloned or that has no CocoaPods.
