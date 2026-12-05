## MODIFIED Requirements

### Requirement: Migrate every leftover
`taxilane migrate` and the desktop app's "Migrate" action SHALL show the planned steps and ask for confirmation, unless `--yes` is given, then clean every leftover they can: move `~/.shogunai` as the startup move does or, when both folders exist, delete it; rename the current repository's legacy files; replace the legacy hooks of the user settings and the current repository, the Herdr plugin, the init scripts and the launcher; and move `ShogunAi.app` to the Trash.

#### Scenario: Full migration
- **WHEN** the user runs `taxilane migrate --yes` with `~/.shogunai`, the current repository's `.shogunai.json` and legacy user hooks
- **THEN** `~/.taxilane` holds the old folder's files, the repository has `.taxilane.json` and no `.shogunai.json`, the user settings have only `taxilane hook` commands, and the command reports each step and says that the renamed file must be committed

#### Scenario: Both folders exist
- **WHEN** `~/.taxilane` and `~/.shogunai` both exist and the user confirms the migration
- **THEN** `~/.shogunai` is deleted and `~/.taxilane` is unchanged

#### Scenario: Old Homebrew package
- **WHEN** Homebrew holds the app as the `shogunai` cask
- **THEN** the migration shows `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai` and runs nothing for it

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is changed

#### Scenario: JSON mode without confirmation
- **WHEN** the user runs `taxilane migrate --json` without `--yes`
- **THEN** it asks nothing, changes nothing and reports the planned steps as JSON
