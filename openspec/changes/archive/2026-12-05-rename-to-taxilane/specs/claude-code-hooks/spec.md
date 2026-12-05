## MODIFIED Requirements

### Requirement: Installing is idempotent and updates old hooks
A hook SHALL be recognized as Taxilane's when its command starts with `taxilane hook `, or with `shogun hook ` for hooks installed under the ShogunAi name. Installing again SHALL NOT duplicate them, and SHALL replace Taxilane hooks that differ from the current version's, in their command, their tool matcher or their filter, ShogunAi hooks included, and add the ones missing.

#### Scenario: Installed twice
- **WHEN** the user runs `taxilane hooks install --yes` twice
- **THEN** each Taxilane hook appears once

#### Scenario: Older installation
- **WHEN** the settings have Taxilane's `SessionStart` hook from an older version but no `Stop` hook
- **THEN** installing adds the `Stop` hook and leaves a single `SessionStart` hook

#### Scenario: Installation without the desktop turn hook
- **WHEN** the settings have every Taxilane hook of the previous version and no `PreToolUse` hook
- **THEN** `taxilane hooks status` says they are outdated naming `PreToolUse`, and installing adds it

#### Scenario: Filter changed by hand
- **WHEN** Taxilane's `PreToolUse` hook has no filter
- **THEN** the hooks read as outdated and installing restores the filter, keeping a single `PreToolUse` hook from Taxilane

#### Scenario: Hooks installed under ShogunAi
- **WHEN** the settings have every hook with commands starting with `shogun hook `
- **THEN** `taxilane hooks status` says they are outdated, and installing replaces each with its `taxilane hook` command, leaving no `shogun hook` command and no duplicate

#### Scenario: Uninstalling hooks from ShogunAi
- **WHEN** the settings have hooks with commands starting with `shogun hook ` and the user runs `taxilane hooks uninstall --yes`
- **THEN** those hooks are removed too
