# windows-package-distribution Specification

## Purpose
Lets Windows users install and update the app with winget and Scoop, kept in sync with every published release.

## Requirements

### Requirement: Install with winget
The system SHALL publish Taxilane in winget's community repository as `CiroFeliu.Taxilane`, installing the `.msi` of the corresponding GitHub Release.

#### Scenario: Fresh install
- **WHEN** a Windows user runs `winget install CiroFeliu.Taxilane`
- **THEN** winget downloads the latest release's `.msi`, verifies its `sha256` and installs the app

#### Scenario: Upgrade
- **WHEN** a user with an earlier version installed through winget or the `.msi` runs `winget upgrade CiroFeliu.Taxilane`
- **THEN** the newer version replaces the installed one, leaving a single Taxilane in the installed apps list

#### Scenario: Installed as ShogunAi
- **WHEN** a user with ShogunAi installed through `CiroFeliu.ShogunAi` or its `.msi` runs `winget install CiroFeliu.Taxilane`
- **THEN** Taxilane replaces ShogunAi, leaving a single app in the installed apps list

### Requirement: Update the winget package on every release
The release workflow SHALL open a pull request to `microsoft/winget-pkgs` with the new version's manifest every time a release is published, after the release is public, without blocking the other package managers.

#### Scenario: Release published
- **WHEN** the release workflow publishes a release with its `.msi`
- **THEN** a job opens a pull request to `microsoft/winget-pkgs` updating `CiroFeliu.Taxilane` to that version and that `.msi`

#### Scenario: winget update fails
- **WHEN** the winget job fails, e.g. because its token is invalid or `CiroFeliu.Taxilane` isn't in winget's repository yet
- **THEN** the job fails visibly in GitHub Actions, the release stays published and the Homebrew and Scoop updates still run

### Requirement: Install with Scoop
The system SHALL offer a Scoop bucket `CiroFeliu/scoop-taxilane` with a `taxilane` manifest that installs the app from the release's `.msi` without running the Windows installer, adds a Start menu shortcut, and provides a `taxilane` command and, during the transition, the `shogun` transition command, both running the CLI with the runtime bundled in the app.

#### Scenario: Fresh install
- **WHEN** a Windows user runs `scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane` followed by `scoop install taxilane`
- **THEN** Scoop downloads the latest release's `.msi`, verifies its `sha256`, extracts the app without administrator rights and adds a Taxilane shortcut to the Start menu

#### Scenario: Command without Java
- **WHEN** the user runs `taxilane --version` in a new terminal after `scoop install taxilane`, on a machine without Java
- **THEN** it prints the installed version

#### Scenario: Uninstall
- **WHEN** the user runs `scoop uninstall taxilane`
- **THEN** the app, its shortcut and the `taxilane` and `shogun` commands are removed

### Requirement: Update the Scoop manifest on every release
The release workflow SHALL regenerate `bucket/taxilane.json` in `CiroFeliu/scoop-taxilane` from the manifest template versioned in `CiroFeliu/Taxilane` every time a release is published, with the new version and the `.msi`'s `sha256`, and commit and push it. During the transition it SHALL regenerate `bucket/shogunai.json` from the same template too.

#### Scenario: Release published
- **WHEN** the release workflow publishes a release with its `.msi`
- **THEN** a job computes the `.msi`'s `sha256`, renders the template with the version and the checksum, and pushes the change to the bucket

#### Scenario: Installer missing
- **WHEN** the job runs and the `.msi` can't be downloaded from the release
- **THEN** the job fails visibly without modifying the bucket

#### Scenario: Re-run without changes
- **WHEN** the job runs again for a version already in the manifest
- **THEN** no commit is created and the job finishes without error

#### Scenario: Bucket authentication fails
- **WHEN** the token used to write to the bucket is invalid or expired
- **THEN** the job fails visibly, without affecting the published release or the other package managers

### Requirement: In-place MSI upgrades
Every `.msi` the release builds SHALL declare the same Windows Installer upgrade code as ShogunAi's, so installing a newer one replaces the installed version, ShogunAi included.

#### Scenario: Newer msi over an older one
- **WHEN** a user with Taxilane installed from a release's `.msi` installs a later release's `.msi`
- **THEN** the earlier version is removed and only the later one remains installed

#### Scenario: Taxilane msi over ShogunAi
- **WHEN** a user with ShogunAi installed from a release's `.msi` installs Taxilane's `.msi`
- **THEN** ShogunAi is removed and only Taxilane remains installed

### Requirement: Existing Scoop installations keep upgrading
During the transition, the bucket's `shogunai` manifest SHALL install the latest Taxilane release, so `scoop update shogunai` keeps working. Its notes SHALL tell the user to move to the `taxilane` manifest with `scoop uninstall shogunai` and `scoop install taxilane`.

#### Scenario: Update from ShogunAi
- **WHEN** a user who installed `shogunai` from the renamed bucket runs `scoop update shogunai` after the release
- **THEN** Scoop installs Taxilane, `taxilane` and `shogun` work from a new terminal, and Scoop shows the note about moving to the `taxilane` manifest
