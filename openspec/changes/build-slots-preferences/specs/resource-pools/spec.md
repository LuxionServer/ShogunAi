## MODIFIED Requirements

### Requirement: Capacity profiles
The limits SHALL follow one capacity profile: Automatic (the default), Light (1 emulator, 1 simulator, 2 Gradle daemons, 1 build at once), Balanced (2, 2, 4 and 2), One per worktree (no limit) or Custom (a limit per kind and a number of builds at once, each a positive number or no limit). Changing the profile SHALL apply to the next acquisition without stopping anything already running.

#### Scenario: Default profile
- **WHEN** the app settings have never stored a profile
- **THEN** the Automatic profile is used

#### Scenario: Custom limits
- **WHEN** the user chooses Custom with 3 emulators, no limit for simulators, 2 Gradle daemons and 2 builds at once
- **THEN** those are the limits of each pool and the machine has 2 build slots

#### Scenario: Lowering a limit
- **WHEN** three emulators are running and the user switches to Light
- **THEN** none is stopped, and the next emulator acquisition finds the pool full

## ADDED Requirements

### Requirement: Profiles describe their limits in Preferences
Preferences > Resources SHALL describe every profile other than Custom with the limits it gives on this machine: emulators, iOS simulators when the machine runs them, Gradle daemons and builds at once, each as a number or as no limit. The descriptions SHALL be available in English and Spanish.

#### Scenario: Automatic on a 24 GB machine
- **WHEN** the machine has 24 GB and 12 cores and Preferences > Resources opens
- **THEN** the Automatic profile's description includes 1 build at once

#### Scenario: Balanced and One per worktree
- **WHEN** Preferences > Resources opens
- **THEN** Balanced's description includes 2 builds at once and One per worktree's says builds have no limit

### Requirement: Edit builds at once in Preferences
When the Custom profile is chosen, Preferences > Resources SHALL show a "Builds at once" field with a "No limit" checkbox next to the emulator, simulator and Gradle daemon limits, save a valid change immediately, reject anything but a positive whole number without saving it, and restore the last number when "No limit" is unchecked (2 when none was stored). A new Custom profile SHALL start with 1 build at once.

#### Scenario: Allow two builds
- **WHEN** the user chooses Custom and enters 2 in "Builds at once"
- **THEN** 2 is stored with the other Custom limits, the next build sees 2 slots, and Preferences shows 2 the next time it opens

#### Scenario: No limit for builds
- **WHEN** the user checks "No limit" next to "Builds at once"
- **THEN** the field is disabled, no build limit is stored for Custom and builds no longer wait for a slot

#### Scenario: Invalid number
- **WHEN** the user enters 0 in "Builds at once"
- **THEN** the field shows that it must be a positive number or no limit and the stored number doesn't change
