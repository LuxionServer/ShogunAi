# Tasks

## 1. State holders and models

- [x] 1.1 Cover the uncovered lines and branches of `MachineResources` with unit tests; verify with `./gradlew :desktopApp:koverXmlReport` that the file has no missed lines or branches
- [x] 1.2 Cover `MachineLabels`, `MachineStatusItems`, `MachineListActions`, `MachineDerivedData`, `MachineSimulatorStorage`, `PhysicalDevicesWatch` and `DesktopTurnWatch` with unit tests; verify the same way
- [x] 1.3 Cover `AddMultirepoState`, `MultirepoSettingsState`, `NewChange`, `MultirepoActions`, `MultirepoReview` and `MultirepoSetup` with unit tests; verify the same way
- [x] 1.4 Rewrite any branch no input reaches in an equivalent form and record it in design.md, keeping `MachineResources.kt` within its length cap; verify the existing tests still pass

## 2. Composables' lambdas

- [x] 2.1 Add or extend UI tests for the machine's views (`ComposeProjectsView`, `XcodeDerivedDataView`, `GradleDaemonsView`, `IosSimulatorsView`, `MavenDaemonsView`, `PhysicalDevicesView`, `DesktopTurnView`, `MachineOverviewView`, `SimulatorStorageSection`, `MachineViewParts`); verify they have no missed lines or branches, or only what design.md lists as left
- [x] 2.2 Add or extend UI tests for `MultirepoSettingsView`, `NewChangeDialog` and `AddMultirepoDialog`; verify the same way

## 3. Floors and docs

- [x] 3.1 Measure `ui/machine` and `ui/multirepo` (100% of lines and branches), raise the desktop floors in `desktopApp/build.gradle.kts` to the measured whole percentages and record the figures and what is left in design.md
- [x] 3.2 Update the roadmap item in `docs/roadmap.md` and `docs/roadmap.es.md` with the desktop figures after this change and the packages left
- [x] 3.3 Run `./gradlew test koverVerify` and verify it passes

## Workflow follow-up

- Archive the change, bring in `origin/develop`, re-measure the floors and open the pull request against `develop`, assigned to CiroFeliu.
