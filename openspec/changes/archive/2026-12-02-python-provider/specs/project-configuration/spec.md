# Spec Delta

## ADDED Requirements

### Requirement: Turn on the Python provider
The "Repository configuration" section SHALL offer a switch for the Python provider on every operating system, with no options, and the Python stack's suggestion SHALL turn it on as an unsaved change.

#### Scenario: Turn Python on
- **WHEN** the user turns on Python and saves
- **THEN** `.shogunai.json` declares `"providers": { "python": {} }` and its other providers are kept

#### Scenario: Accept the suggestion
- **WHEN** the repository's main folder has `pyproject.toml` and the user uses the Python suggestion
- **THEN** the Python switch is on, the change counts as unsaved and `.shogunai.json` is unchanged until the user saves

#### Scenario: Turn Python off
- **WHEN** the repository declares Python, the user turns it off and saves
- **THEN** `.shogunai.json` no longer contains `providers.python` and its other providers are kept
