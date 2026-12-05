## MODIFIED Requirements

### Requirement: Build slots from the capacity profile
The number of build slots SHALL follow the machine's capacity profile: Light 1, Balanced 2, One per worktree no limit, Automatic one per 16 GB of physical memory and at most one per 4 cores, between 1 and 4, or 1 when memory can't be read. Custom SHALL use its own stored number of builds at once, a positive number or no limit, and 1 when none is stored. It SHALL never be read from `.taxilane.json`. A change SHALL apply to the next build without stopping any.

#### Scenario: 16 GB laptop
- **WHEN** the profile is Automatic and the machine has 16 GB and 8 cores
- **THEN** the machine has 1 build slot

#### Scenario: 64 GB workstation
- **WHEN** the profile is Automatic and the machine has 64 GB and 16 cores
- **THEN** the machine has 4 build slots

#### Scenario: One per worktree
- **WHEN** the profile is One per worktree and five worktrees run `taxilane build run`
- **THEN** all five builds run at once

#### Scenario: Lowering the limit
- **WHEN** two builds run and the profile changes from Balanced to Light
- **THEN** both keep running and the next build waits until both have ended

#### Scenario: Custom builds at once
- **WHEN** the profile is Custom with 2 builds at once on a machine with 24 GB and 12 cores
- **THEN** the machine has 2 build slots, although Automatic would give 1

#### Scenario: Custom without a build limit
- **WHEN** the profile is Custom with no limit for builds at once and three worktrees run `taxilane build run`
- **THEN** all three builds run at once

#### Scenario: Custom stored before builds at once existed
- **WHEN** the app settings store a Custom profile with emulators, simulators and Gradle daemons but no number of builds at once
- **THEN** the machine has 1 build slot and the other Custom limits are unchanged

## ADDED Requirements

### Requirement: Build slots in the desktop app
The desktop app SHALL show the build turn as a "Builds" Machine resource on every platform, also when no saved project declares a provider. Its figure SHALL be the builds running out of the number of slots, or only the running builds when there is no limit, and its summary SHALL add how many builds wait. While a build runs or waits, the status bar SHALL show its "Builds" item and the sidebar's Machine section its entry. Its labels SHALL be available in English and Spanish.

#### Scenario: Builds running and waiting
- **WHEN** the machine has 2 build slots, two builds run and one waits
- **THEN** the status bar shows "Builds" with `2/2` and 1 waiting

#### Scenario: No build running
- **WHEN** no build runs and none waits
- **THEN** the status bar shows no "Builds" item

#### Scenario: No limit
- **WHEN** the profile is One per worktree and three builds run
- **THEN** the "Builds" figure is `3`

### Requirement: Builds view
The Builds view SHALL explain what build slots are and say how many the capacity profile gives or that there is no limit, list each running build with project, worktree, command and since when, then the waiters in order with since when each waits. It SHALL show changes made from the command line without the user refreshing it.

#### Scenario: Running builds and waiters
- **WHEN** `api` · `TASK-1` and `main-repo` · `TASK-2` run builds and `api` · `TASK-3` waits
- **THEN** the view lists the two running builds with their commands and `TASK-3` first in line

#### Scenario: Go to a running build's worktree
- **WHEN** the user activates `api` · `TASK-1` in the Builds view
- **THEN** "All worktrees" opens with `TASK-1` of `api` selected

#### Scenario: Shown while open
- **WHEN** the Builds view is shown and a build started from the command line ends
- **THEN** the view drops it without the user refreshing it
