# Proposal

Issue: #347

## Why

The number of build slots (how many `taxilane build run` commands run at once) comes from the capacity profile, but the desktop app never shows it and no profile lets the user choose it: Custom silently uses the Automatic number, and only `taxilane build status` tells why builds queue behind each other. A user can't keep their custom pool limits and allow two builds at once.

## What Changes

- The Custom profile gets a "Builds at once" limit, a positive number or "No limit", stored with its other limits in the app settings, and the build turn uses it instead of the Automatic number.
- Every profile's description in Preferences names its build slots next to its emulators, simulators and Gradle daemons, and Custom shows a "Builds at once" field with a "No limit" checkbox like its other limits.
- The Machine overview lists a "Builds" row (builds running out of the limit, and how many wait), the status bar shows a "Builds" item while a build runs or waits, and its view lists the running builds and the waiters in order.
- A Custom profile saved before this change has no build limit stored; it reads as 1 build at once, the value a new Custom profile starts from (Light's).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `build-turn`: Custom takes its build slots from its own stored limit instead of the Automatic value; the build turn is shown in the desktop app (overview row, status bar item and view).
- `resource-pools`: the capacity profiles include the number of builds at once, and Preferences shows and edits it.
- `machine-overview`: the overview lists the build slots row next to the desktop turn.

## Impact

- `core`: `ResourceLimits` gains the build slots limit; `ResolveResourceLimitsUseCase` resolves it per profile (the Automatic formula moves out of `BuildSlots.kt` into it); the settings file gains `resources.custom.buildSlots`.
- `desktopApp`: `ResourcePreferences` and the Preferences resources section; a new `MachineResource.BUILD_SLOTS` with its watch, view, labels and status bar item; English and Spanish strings.
- Docs: `docs/guide` and the roadmap bullet about showing the build turn in the control tower.
- No CLI output changes: `taxilane build status` already prints the limit.
