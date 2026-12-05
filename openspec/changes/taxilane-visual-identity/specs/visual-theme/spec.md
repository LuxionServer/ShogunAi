## MODIFIED Requirements

### Requirement: Use theme color tokens for status and accent colors
UI elements that convey status SHALL use the theme's semantic status colors (success, warning, info, danger, neutral) instead of hardcoded values. Each status color SHALL keep one meaning across the app, and the brand accent SHALL NOT be used to convey a status.

#### Scenario: Error text reflects the active color scheme
- **WHEN** an error message is shown on any screen
- **THEN** its color comes from the theme's danger color, instead of a fixed literal color

#### Scenario: Success feedback reflects the active color scheme
- **WHEN** a success message is shown on any screen
- **THEN** its color comes from the theme's success color, instead of a fixed literal color

#### Scenario: A positive state is not shown in the brand accent
- **WHEN** a worktree is shown as merged, or a device is shown as running
- **THEN** the state uses the success color, not the brand accent

#### Scenario: A warning state is not shown like an error
- **WHEN** a worktree has uncommitted changes
- **THEN** the state uses the warning color, distinct from the danger color used for errors

#### Scenario: A new worktree is not shown in a brand or primary color
- **WHEN** a worktree with no commits of its own is shown
- **THEN** its state uses the neutral status color, not the brand yellow nor the primary ink

### Requirement: Primary is ink, not the brand
The primary color role SHALL be a neutral ink (dark in the light scheme, light in the dark scheme) with neutral containers, and it SHALL mark the single main action of a view. The brand yellow SHALL only be used for brand marks (logo, tray icon, About), never for a control, a link, a focus indicator or a state, and no primary or brand container SHALL share its color with the danger container.

#### Scenario: Main action of a view
- **WHEN** the "New worktree" button is shown in a worktree view's header
- **THEN** it is filled with the ink primary color, not with the brand yellow

#### Scenario: Brand and danger containers are distinct
- **WHEN** the light and dark schemes are compared
- **THEN** the primary container differs from the danger container in both

## ADDED Requirements

### Requirement: Brand yellow is distinct from warning
The brand color SHALL be taxiway yellow in both schemes, and it SHALL differ from every warning color (warning, its container and its on-container color) in both schemes, so a brand mark is never read as a warning and a warning never takes the brand's color. No color role SHALL use the brand yellow.

#### Scenario: Brand compared with warning
- **WHEN** the brand color of each scheme is compared with that scheme's warning colors
- **THEN** none of them is equal to the brand color

#### Scenario: No role in the brand yellow
- **WHEN** every color role of the light and dark schemes is inspected
- **THEN** none uses a brand yellow value
