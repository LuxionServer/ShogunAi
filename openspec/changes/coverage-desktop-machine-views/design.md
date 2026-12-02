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

`MachineResources.kt` is at its file length cap (992 lines), which is never raised: a rewrite there must not make the file longer, and code moved out goes to a file of its own.

### What is left

Listed here once measured, with the change of the roadmap that owns each remaining line or branch.

### Floors

Measured on macOS after this change, with the end-to-end tests, and recorded here; the desktop floors in `desktopApp/build.gradle.kts` (96 for lines, 90 for branches) go up to the whole percentages measured, and are measured again after bringing in `develop` before the pull request.

## Risks / Trade-offs

- [UI tests of large composables are slow or flaky] → Each test renders one view, waits with `waitUntil` for asynchronous loads instead of sleeping, and doesn't depend on animations.
- [A test that only executes a lambda without asserting anything] → Every test asserts on the holder's state, on a recorded call or on the text shown.
- [Rewriting code for coverage] → Only equivalent rewrites, with the tests of both sides running, and listed here.
- [`MachineResources.kt` is at its length cap] → Rewrites there keep or reduce its length; if a rewrite needs room, code moves to its own file in the same change.
- [Parallel changes touch the roadmap or move the measured figures] → Roadmap lines are merged and the floors re-measured when bringing in `develop` before the pull request.
