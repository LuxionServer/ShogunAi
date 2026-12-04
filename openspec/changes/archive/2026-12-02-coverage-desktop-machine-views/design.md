# Design

## Context

`ui/machine` holds the machine view: `MachineResources` (the holder that loads, summarizes and frees the machine's Gradle and Maven daemons, emulators, simulators, physical devices, Compose projects, Xcode derived data and the desktop build turn, and records the resource pools' notices), the labels and status items derived from it, the watches of physical devices and the desktop turn, and one view per resource with its sections and list actions. `ui/multirepo` holds the multirepos: the catalog and memberships, the actions a multirepo offers, the state and dialog that add one, its settings state and view, its review, the new change dialog and the view of an unavailable multirepo.

Kover excludes functions annotated `@Composable`, but the lambdas inside them are compiled into separate methods without the annotation, so it counts them. Most of what is uncovered in the views (`ComposeProjectsView`, `XcodeDerivedDataView`, `MultirepoSettingsView`, `NewChangeDialog`, `GradleDaemonsView`, `IosSimulatorsView`, `MavenDaemonsView`) is those lambdas. Most of what is uncovered in the holders (`MachineResources`, `MultirepoSettingsState`, `AddMultirepoState`, `MachineLabels`, `MachineStatusItems`) is branches.

Measured on macOS on `develop` at 7223eacd, with the end-to-end tests:

| File | Lines uncovered | Branches uncovered |
|---|---|---|
| `machine/MachineResources.kt` | 14 of 559 | 131 of 448 |
| `multirepo/MultirepoSettingsState.kt` | 4 of 112 | 60 of 204 |
| `machine/MachineLabels.kt` | 18 of 54 | 35 of 96 |
| `multirepo/NewChangeDialog.kt` | 13 of 104 | 27 of 76 |
| `machine/ComposeProjectsView.kt` | 26 of 44 | 8 of 14 |
| `machine/XcodeDerivedDataView.kt` | 10 of 49 | 19 of 56 |
| `multirepo/MultirepoSettingsView.kt` | 15 of 142 | 11 of 32 |
| `multirepo/AddMultirepoState.kt` | 4 of 100 | 20 of 74 |
| `machine/GradleDaemonsView.kt` | 5 of 70 | 10 of 81 |
| `machine/IosSimulatorsView.kt` | 2 of 51 | 12 of 32 |
| `machine/MachineStatusItems.kt` | 1 of 61 | 9 of 82 |
| `machine/MavenDaemonsView.kt` | 2 of 20 | 8 of 18 |
| `machine/PhysicalDevicesWatch.kt` | 5 of 72 | 5 of 42 |
| `NewChange`, `PhysicalDevicesView`, `MultirepoActions`, `DesktopTurnWatch`, `MachineOverviewView`, `DesktopTurnView`, `MachineDerivedData`, `MachineSimulatorStorage`, `SimulatorStorageSection`, `MachineListActions`, `MachineViewParts`, `MultirepoSetup`, `MultirepoReview`, `AddMultirepoDialog` | 8 | 21 |
| `ui/machine` and `ui/multirepo` | 127 of 1,825 | 376 of 1,483 |
| whole desktop app outside composables | 483 of 13,206 (96.34%) | 742 of 8,074 (90.81%) |

## Goals / Non-Goals

**Goals:**

- 100% of the lines and branches of `ui/machine` and `ui/multirepo`, or as close as the packages' tests can reach, with what is left listed here.
- Raise the desktop floors to the whole percentages measured after this change.

**Non-Goals:**

- Other packages (shared components, the app's wiring in `main.kt`); they are the next changes of the roadmap's plan.
- Changing how the machine views or the multirepos look or behave, beyond fixing a defect the tests find.
- Production changes outside `ui/machine` and `ui/multirepo`.
- A per-package Kover rule: Kover 0.9's `verify` rules apply to the whole module.

## Decisions

### State holders first, UI tests for the lambdas

The branches of `MachineResources`, the labels and status items, the watches, `AddMultirepoState`, `MultirepoSettingsState`, `NewChange` and the catalog are covered with plain unit tests next to the existing ones (`MachineResourcesTest`, `MachineStatusItemsTest`, `MultirepoSetupTest`…), using their fakes (`FakeMultirepoSetup` and `core`'s test fixtures). They are faster and say more than a UI test.

What only runs from a composable's lambdas is covered with Compose UI tests that render the view with a real holder in the state under test, act on it and assert on the holder's state, on a recorded call or on the text shown, like `GradleDaemonsViewUiTest` and `MultirepoViewUiTest`.

Alternative considered: driving the views through the end-to-end tests with the whole app. They need real machine resources (daemons, emulators, simulators) and are an order of magnitude slower; they stay for the journeys they already cover.

### Branches no input reaches

As in the earlier coverage changes, a branch the compiler generates but no input reaches is not excluded: the code is rewritten in an equivalent form whose branches all run, with the tests of both sides running. Each rewrite is listed here as it is made.

`MachineResources.kt` was at its file length cap (992 lines), which is never raised. The rewrites there made it shorter (980 lines), and its cap in `ArchitectureExceptions.kt` goes down to match. The rewrites made:

- `MachineResources` read Compose projects into a separate `composeFailure` field that a failed read always set, so the summary's fallback for no projects and no failure was never reached. `readComposeProjects` returns a `Result` and the field is gone.
- `MachineResources`' Compose, emulator and simulator loads filtered projects on `worktrees != null` and then read `worktrees.orEmpty()`; a `withWorktrees(resource)` helper returns them non-null. The emulator summary only runs for a project that declares emulators, where the running emulators' result is never `null`, so `record` takes a non-null `Result`; `loadEmulators` checks `isFailure` and uses `getOrThrow`.
- `MachineResources.recordTrim` checked that the Gradle notice is a trim notice, but Gradle notices are only trim notices, so it looks the notice up by resource only.
- `(load as? Loaded)?.value?…` chains on values never `null` once loaded (derived data orphans, usage, summary and quota; Compose projects; owned emulators) became a private `MachineLoad.loaded` extension.
- `MachineResources.projectName` and `runDeviceAction`, `MachineLabels`' emulator and simulator labels, `MachineStatusItems`' measured summary and `PhysicalDevicesWatch.waiting` chained safe calls or elvis operators on values that are never `null` (a project's name and config, a serial, a simulator's name, a summary's text, the waiting map); they became one safe call or an `if`.
- `PhysicalDevicesWatch.NONE` never read: its `shouldRead` is now `{ true }`, which gives the same result, since its read always fails and its state starts `null`, and lets a test run its read.
- The Gradle, Maven, iOS simulators, Xcode derived data and Compose views did a `when` over `MachineLoad` inside their frame's slot lambda; it moved to a small composable, `MachineLoadContent`, as `coverage-desktop-worktrees` did, so the compiler's default branch isn't counted.
- `XcodeDerivedDataView`'s owner cell had an `Orphaned -> Unit` branch, but owned rows never include orphans, so it is an `if`. Its Swift builds dialog re-read the state with `as? Loaded`, which is always loaded once the dialog is open; the button now hands the dialog the `.build` folders to delete. A chained safe call on a released entry's path and a `sumOf { it ?: 0L }` after returning on any unknown size became one safe call and `filterNotNull().sum()`.
- `holdingBuildText` chained `client?.tasks?.takeIf` on non-null tasks, and `runtimeStatus` did a `when` over a nullable enum whose default branch was counted; they became one safe call and an early return for `null`.
- `AddMultirepoState.aliasProblems` read `counts[alias] ?: 0`, but every included alias is counted, so it reads `counts.getValue(alias)`; `detectGroups` read `project?.config ?: …` on a config never `null`, now an `if`.
- `MultirepoSettingsState`'s `canReturnWorkspaceToDetection`, `sharedVariablesProblem` and `reload` chained safe calls on a multirepo's declaration, defaults, workspace, name and agent, which are never `null` once a multirepo is read; they read them through one `let` or an `if`, and the shown workspace alias through `shownWorkspaceAlias()`.
- `MultirepoSettingsState.workspaceChanged` compared the alias with `workspaceRepository?.alias`; inside the workspace section the workspace repository, when declared, is always the folder itself, so it compares `MultirepoRepository(workspaceAlias, folder)` with it.
- `MultirepoSettingsView`'s workspace section and add repository row read `state.multirepo?.…` where the multirepo can't be `null`; they take the non-null multirepo.
- `NewChangeDialog`'s runner label read `this?.displayName ?: dontOpen` on a name never `null`; it is an `if`.

The tests found no defect, so no requirement changes.

### What is left

Nothing: every line and branch of `ui/machine` and `ui/multirepo` runs in a test.

### Floors

Measured on macOS after this change, with the end-to-end tests:

| Scope | Lines | Branches |
|---|---|---|
| `ui/machine` and `ui/multirepo` | 100% (0 uncovered of 1,805) | 100% (0 uncovered of 1,321) |
| whole desktop app outside composables | 97.30% (356 uncovered of 13,186) | 95.37% (366 uncovered of 7,912) |

The floors go from 96 to 97 (lines) and from 90 to 95 (branches). Measured again after bringing in `develop` at db11195d: 97.30% of lines (356 uncovered of 13,203) and 95.38% of branches (366 uncovered of 7,924), so the floors stay at 97 and 95.

## Risks / Trade-offs

- [UI tests of large composables are slow or flaky] → Each test renders one view, waits with `waitUntil` for asynchronous loads instead of sleeping, and doesn't depend on animations.
- [A test that only executes a lambda without asserting anything] → Every test asserts on the holder's state, on a recorded call or on the text shown.
- [Rewriting code for coverage] → Only equivalent rewrites, with the tests of both sides running, and listed here.
- [`MachineResources.kt` is at its length cap] → Rewrites there keep or reduce its length; if a rewrite needs room, code moves to its own file in the same change.
- [Parallel changes touch the roadmap or move the measured figures] → Roadmap lines are merged and the floors re-measured when bringing in `develop` before the pull request.
