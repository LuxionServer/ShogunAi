# Tasks

All Gradle runs go through the build turn: `taxilane build run -- ./gradlew …`.

## 1. Build slots in the profile limits (core)

- [ ] 1.1 Add `buildSlots: Int? = 1` to `ResourceLimits` (`LIGHT` 1, `BALANCED` 2, `UNLIMITED` explicitly null) and compute it in `ResolveResourceLimitsUseCase.automatic()` with the formula from `BuildSlots.kt`; make `buildSlots()` return `invoke().buildSlots` and delete `BuildSlots.kt`. Verify: `BuildSlotsTest` rewritten against `ResolveResourceLimitsUseCase` covers Light, Balanced, One per worktree, Automatic (16/8, 32/12, 64/16, 128/8, 256/64, 8/2, unreadable memory), Custom with 2, Custom with no limit, and the "Custom builds at once" scenario on 24 GB / 12 cores; the Custom-with-2 test is written first and seen failing.
- [ ] 1.2 Cover persistence: a settings file whose `resources.custom` lacks `buildSlots` reads as 1 with the other limits kept, and `"buildSlots": null` round-trips as no limit. Verify: new cases in `JsonResourceLimitsRepositoryTest` or `SerializableModelsTest` pass.
- [ ] 1.3 Update `docs/architecture/domain.md`/`.es.md` (profile table and the `buildSlotsFor` paragraph), `docs/guide/cli.md`/`.es.md` (Custom uses its own number) and `docs/guide/providers.md`/`.es.md` (profiles list builds at once). Verify: the core tests pass and `grep -rn buildSlotsFor docs core` finds nothing.

## 2. Preferences

- [ ] 2.1 Add the build slots draft to `ResourcePreferences` (`buildSlotsDraft`, `editBuildSlots`, `setBuildSlotsUnlimited`, restoring the stored number or 2), sharing the parsing with the kind drafts. Verify: `ResourcePreferencesTest` cases for a valid number, 0 rejected without saving, No limit stored as null, unchecking restores.
- [ ] 2.2 Render "Builds at once" with its "No limit" checkbox under the Custom limits in `ResourcesSection` (one generalised row composable), and add build slots to `resourceLimitsSummary` plus the new labels in `Strings`, `EnglishStrings` and `SpanishStrings`. Verify: `PreferencesContentUiTest` or `ResourcesSectionUiTest` show 2 builds at once under Balanced, "builds: no limit" under One per worktree, and typing 2 in Custom's field stores it.

## 3. Builds in the Machine section

- [ ] 3.1 Make room: move `poolKindOf`, `machineResourceOf` and the `MachineLoad` helpers out of `MachineResources.kt` into `MachineResourceKinds.kt`, and `MachineUseCases` out of `AppContainer.kt` into `MachineUseCases.kt`. Verify: the desktop tests and the architecture tests pass with no cap raised.
- [ ] 3.2 Add `BuildTurnWatch`, `MachineUseCases.readBuildTurn` (wired to `engine.readBuildTurn`) and `MachineResource.BUILD_SLOTS` in `MachineResources` (always in the overview, visible while active or shown, refreshed with the summaries and while its view is shown), with its title, icon, summary text, status order (after Desktop), status name and figure. Verify: tests in `MachineResourcesTest`, `MachineLabelsTest` and `MachineStatusItemsTest` for `2/2` with 1 waiting, no limit `3`, hidden when idle, overview row always present, order Desktop → Builds → Gradle.
- [ ] 3.3 Add `BuildSlotsView` (explanation with the slot count or no limit, running builds with owner, command and since, waiters in order) and route it from `MachineView`. Verify: a `BuildSlotsViewUiTest` lists two running builds and one waiter, and activating a running build opens its worktree; `MachineOverviewViewUiTest` shows the Builds row.
- [ ] 3.4 Update `docs/guide/desktop-app.md`/`.es.md` (status bar items and the overview mention Builds). Verify: both pages describe the Builds item.

## 4. Validation

- [ ] 4.1 Run `test koverVerify` for every module and fix anything below a rule; raise a floor if a figure passes a whole percentage. Verify: the command succeeds.
- [ ] 4.2 Check the app with `taxilane headless start`: Preferences > Resources shows build slots in every profile and the Custom field; the Machine overview shows the Builds row while `taxilane build run -- sleep 30` holds a slot. Verify: captures taken through the headless guide show both.

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change and replace the roadmap bullet on showing the build turn in the control tower (`docs/roadmap.md`/`.es.md`) with its remaining follow-up (the build turn's errors under the app's descriptions).
- Implementation commit, push, bring the branch up to date with `develop`, open the PR with `--base develop --assignee CiroFeliu` and `Closes #347`, set the issue to In review.
