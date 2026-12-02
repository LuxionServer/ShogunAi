# Proposal

## Why

The roadmap's "Reliability on any machine" asks for the desktop app's coverage outside its composables to reach 100%, one package per change. After the worktrees and their inspector, and the shell and the menu bar icon, the next package is the machine views and the multirepos (`ui/machine` and `ui/multirepo`): the machine's overview, its emulators, simulators, physical devices, Gradle and Maven daemons, Compose projects, Xcode derived data and simulator storage, the desktop build turn, the pool notices, and the multirepo's settings, its creation and review, its new change dialog and its unavailable view. Part of their lines and branches run in no test, so a regression in how the machine's resources are shown and freed, or in how a multirepo is created and configured, goes unnoticed.

## What Changes

- Unit tests for the packages' state holders and models (`MachineResources`, `MachineListActions`, `MachineLabels`, `MachineStatusItems`, `MachineSimulatorStorage`, `MachineDerivedData`, `DesktopTurnWatch`, `PhysicalDevicesWatch`, `PoolNotices`, `PoolOverLimit`, `SwiftBuildCleanup`, `AddMultirepoState`, `MultirepoSettingsState`, `MultirepoCatalog`, `MultirepoActions`, `MultirepoReview`, `MultirepoSetup`, `NewChange`) cover the paths no test reaches today.
- Compose UI tests (`runComposeUiTest`, like the existing `*UiTest` classes) cover the lambdas the compiler moves out of the packages' composables, which Kover counts: the machine's views and sections, the multirepo's settings view and its dialogs.
- Branches no input reaches are rewritten in an equivalent form instead of being excluded, and listed with their reason in design.md.
- The desktop floors in `desktopApp/build.gradle.kts` go up to the whole percentages measured after this change.
- The roadmap item names what is left after this change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None: the tests check the behavior the existing machine view and multirepo specs already require. If they find a defect, its fix and the requirement it breaks are added to this change's specs before it is fixed.

## Impact

- Tests: new and extended tests under `desktopApp/src/test/kotlin/app/luxion/shogunai/ui/machine/` and `.../ui/multirepo/`.
- Production code: only in `ui/machine` and `ui/multirepo`: equivalent rewrites of unreachable branches, small seams where a path can't be reached from a test otherwise, and fixes for defects the tests find, if any.
- Build: `desktopApp/build.gradle.kts` (floors).
- Docs: `docs/roadmap.md` and `docs/roadmap.es.md`.
- Parallel work: other changes branching from `develop` may touch the roadmap or move the measured figures, so the floors are re-measured and conflicts resolved when bringing in `develop` before the pull request.
