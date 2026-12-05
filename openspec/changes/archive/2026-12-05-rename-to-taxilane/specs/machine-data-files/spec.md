## MODIFIED Requirements

### Requirement: Machine files covered
The rules of this capability SHALL apply to `projects.json`, `settings.json`, `trust.json` and `multirepos.json` in the user's Taxilane folder (`~/.taxilane`), after the move from the ShogunAi folder specified in `legacy-name-migration`.

#### Scenario: Covered file
- **WHEN** the desktop app or the CLI writes `trust.json`
- **THEN** the write follows the schema version, compatibility, concurrency and unreadable-file rules of this capability

#### Scenario: Files moved from ShogunAi
- **WHEN** `projects.json` was moved from `~/.shogunai` with an older schema version
- **THEN** it is read and migrated with the same rules as any older file
