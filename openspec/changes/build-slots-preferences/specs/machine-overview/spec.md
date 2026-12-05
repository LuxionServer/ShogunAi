## MODIFIED Requirements

### Requirement: Machine overview lists the machine's resources
The Machine overview SHALL list the desktop turn, the build slots and every Machine resource that applies on this machine, in the status bar's order, one row each with its icon, full name, figure and full summary. Activating a row SHALL open that resource's view. The desktop turn SHALL be listed even when nobody holds it, and the build slots even when no build runs.

#### Scenario: Gradle declared
- **WHEN** one saved project declares the Gradle provider, nobody holds the desktop turn and no build runs
- **THEN** the overview lists Desktop, saying it's free, then Builds with `0/1` on a 1-slot machine, followed by Gradle daemons with its figure

#### Scenario: Open a resource from the overview
- **WHEN** the user activates the Gradle daemons row of the overview
- **THEN** the content area shows the Gradle daemons view

#### Scenario: Open the build slots from the overview
- **WHEN** the user activates the Builds row of the overview
- **THEN** the content area shows the Builds view

### Requirement: Overview without providers
When no saved project declares a provider, the Machine overview SHALL say so and explain that declaring a provider in a project's settings adds its daemons, devices and caches to Machine, below the rows of the desktop turn and the build slots.

#### Scenario: Nothing declared
- **WHEN** no saved project declares a provider
- **THEN** the overview lists only Desktop and Builds and explains how a provider adds resources to Machine
