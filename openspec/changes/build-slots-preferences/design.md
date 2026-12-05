# Design

## Context

`buildSlotsFor(profile, capacity)` in `core/.../usecase/BuildSlots.kt` maps each profile to a number of slots and sends Custom to the Automatic formula, while every other limit of a profile lives in `ResourceLimits` and is resolved by `ResolveResourceLimitsUseCase.limitsFor`. The Custom limits are stored in `ResourceSettings.custom` (`resources.custom` in the app settings file, written with `encodeDefaults = true` and explicit nulls). The desktop app's Preferences describe each profile with `Strings.resourceLimitsSummary(ResourceLimits, …)` and edit Custom with one `CustomLimitRow` per `ResourceKind`.

The Machine section already shows a machine-wide ledger that isn't a `ResourceKind`: the desktop turn (`MachineResource.DESKTOP_TURN`, `DesktopTurnWatch`, `DesktopTurnView`). The build turn has the same shape (`ReadBuildTurnUseCase` returns limit, running slots and waiters) and the engine already exposes `readBuildTurn`.

Two files are at their length cap: `ui/machine/MachineResources.kt` (980/980) and `AppContainer.kt` (1073/1076).

## Goals / Non-Goals

**Goals:**
- One source for a profile's build slots: the same `ResourceLimits` that holds its pool limits.
- Reuse the desktop turn's pattern for the Builds resource instead of a new UI model.

**Non-Goals:**
- No action on running builds from the app (no "release a slot"): a slot belongs to its process and frees itself when it ends.
- No worktree row or inspector line for builds; the CLI's `build(running …)` status-line segment already covers sessions.
- Moving the build turn's errors under the app's error descriptions stays on the roadmap.

## Decisions

### Build slots become a field of `ResourceLimits`

`ResourceLimits` gains `buildSlots: Int?` (null = no limit). `LIGHT` gets 1, `BALANCED` 2, `UNLIMITED` null, and `ResolveResourceLimitsUseCase.automatic()` computes it with the formula now in `BuildSlots.kt` (one per 16 GB, at most one per 4 cores, 1..4; Light's 1 when memory can't be read, which `automatic()` already returns as a whole). `buildSlots()` becomes `invoke().buildSlots`, and `BuildSlots.kt` is removed. Custom then returns its stored `custom.buildSlots` with no special case.

Alternative: keep `buildSlotsFor` and pass it `settings.custom` for Custom. Rejected: it keeps two parallel profile tables that already drifted once (the bug in #347). `buildSlots` isn't a `ResourceKind` (nothing to release to make room, as `docs/architecture/domain.md` says), so it is a plain field and `forKind` doesn't change.

### A Custom profile saved before this change reads as 1 build at once

The field's default is 1, not null, so a stored `custom` object without `buildSlots` deserializes to 1 while an explicit `"buildSlots": null` keeps meaning no limit; `UNLIMITED` sets null explicitly. 1 is the value a new Custom profile starts from (Light's, since `custom` defaults to `ResourceLimits.LIGHT`), and Preferences shows it so the user can raise it.

Alternative: keep the Automatic number for those profiles. Rejected: it needs a third stored state ("automatic") that the field and its "No limit" checkbox can't show, for an upgrade that only affects Custom users on machines with more than 32 GB and 8 cores. Worth a line in the next release notes.

`ResourceLimits` already has every field defaulted, so the coverage maximum for kotlinx.serialization's generated checks doesn't change.

### Preferences: build slots as one more custom limit, not a `ResourceKind`

`ResourcePreferences` keeps a separate `buildSlotsDraft` with `editBuildSlots(text)` and `setBuildSlotsUnlimited(Boolean)`, sharing the parsing of the kind drafts, and `ResourcesSection` renders it through the same row composable (generalised to take label, draft and callbacks). `resourceLimitsSummary` adds "1 build at once" / "N builds at once" / "builds: no limit" in English and Spanish.

### `MachineResource.BUILD_SLOTS` mirrors the desktop turn

- `BuildTurnWatch` (in `ui/machine`) holds the last `BuildTurnState`, `isActive` when a build runs or waits, `refresh()`.
- `MachineUseCases` gains `readBuildTurn` (default: empty state), wired to `engine.readBuildTurn`; `MachineResources` builds its `BuildTurnWatch` from it, so `AppShell` and the board need no new parameter.
- Overview: always listed, right after Desktop. Status bar and sidebar: listed while `isActive` or while its view is shown. `MachineStatusOrder` puts it second.
- `MachineSummary(count = waiting, poolInUse = running, poolLimit = limit)`; figure `running/limit` (or `running`), summary "`n` of `limit` running · `w` waiting".
- `BuildSlotsView` copies `DesktopTurnView`'s rows: an explanation with the slot count, running builds (owner cell, command, since), then the waiters.

### Making room in the capped files

- `MachineResources.kt`: `poolKindOf`, `machineResourceOf` and the `MachineLoad` helpers at its bottom move to a new `MachineResourceKinds.kt`, which leaves room for the build slots wiring without raising the cap.
- `AppContainer.kt`: `MachineUseCases` (with `SimulatorUseCases` if needed) moves to its own `MachineUseCases.kt` in the same package, so imports elsewhere don't change.

## Risks / Trade-offs

- [Custom users on large machines go from the Automatic number to 1 build at once after upgrading] → Preferences now shows the number next to the other Custom limits, and the next release notes should say so.
- [The Builds view refreshes on the machine view's cadence, so a build shorter than a refresh may never appear] → Acceptable: the view shows the slots' state, not a log; `taxilane build status` stays exact.
- [A new always-listed overview row changes overview tests and screenshots] → Update the overview and status-bar tests in the same task.
