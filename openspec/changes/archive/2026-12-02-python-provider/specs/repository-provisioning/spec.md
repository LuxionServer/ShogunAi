# Spec Delta

## ADDED Requirements

### Requirement: Declare the Python provider
The system SHALL read `providers.python` in `.shogunai.json` as an object with no options; unknown options inside it SHALL be ignored and kept when the file is written. A non-object value SHALL make the file invalid.

#### Scenario: Provider declared
- **WHEN** `.shogunai.json` contains `{ "providers": { "python": {} } }`
- **THEN** the repository declares the Python provider

#### Scenario: Invalid declaration
- **WHEN** `providers.python` is `true`
- **THEN** the file is reported as invalid with an error that names `.shogunai.json`

#### Scenario: Unknown option kept
- **WHEN** `providers.python` is `{ "future": 1 }` and the user saves another provider's change
- **THEN** `providers.python` still contains `"future": 1`
