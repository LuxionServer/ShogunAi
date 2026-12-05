## ADDED Requirements

### Requirement: Taxilane mark as the app icon
The app's icon SHALL be Taxilane's mark: a taxiway centerline with branches that curve off to parking stands, in taxiway yellow on an asphalt tile. The same mark SHALL be used in the native packages, the window, the dock or taskbar and the About window, and no ShogunAi artwork (helmet, "S" shield) SHALL remain in any of them.

#### Scenario: Installed app
- **WHEN** the app is installed from its `.dmg`, `.msi` or `.deb`
- **THEN** Finder, the Dock, the Start menu or the launcher show Taxilane's mark

#### Scenario: About window
- **WHEN** the user opens About Taxilane
- **THEN** the icon shown above the name is Taxilane's mark

#### Scenario: Small sizes stay legible
- **WHEN** the icon is shown at 16 or 32 pixels
- **THEN** the centerline and at least one branch with its stand are still distinguishable
