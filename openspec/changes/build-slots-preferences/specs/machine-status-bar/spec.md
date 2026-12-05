## MODIFIED Requirements

### Requirement: Status bar at the bottom of the main window
The main window SHALL show a single-line status bar along its bottom edge, below the sidebar and the content area, starting with a "Machine" item followed by one item per Machine resource that applies on this machine, in this order: Desktop, Builds, Gradle daemons, Android emulators, iOS simulators, Xcode DerivedData, Maven daemons, Compose projects. The bar SHALL be shown even when no resource applies, with only its "Machine" item.

#### Scenario: Gradle and emulators declared
- **WHEN** one saved project declares the Gradle provider and another the emulator provider, and no build runs or waits
- **THEN** the status bar shows the "Machine" item, a Gradle daemons item and an Android emulators item, and nothing else

#### Scenario: Nothing applies
- **WHEN** no saved project declares a provider, nobody holds or waits for the desktop turn and no build runs or waits
- **THEN** the status bar shows only its "Machine" item

#### Scenario: Visible from every view
- **WHEN** the status bar has items and the user moves from "Active" to a project's view and to Project settings
- **THEN** the status bar stays in place with the same items

#### Scenario: Builds after Desktop
- **WHEN** a worktree holds the desktop turn, a build runs and a saved project declares the Gradle provider
- **THEN** the items after "Machine" are Desktop, Builds and Gradle daemons, in that order
