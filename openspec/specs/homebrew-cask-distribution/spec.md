# homebrew-cask-distribution Specification

## Purpose
Lets macOS users install and update the app with Homebrew, with the Cask kept in sync with every published release.

## Requirements

### Requirement: Actualización automática del Cask en cada release
The system SHALL automatically update the Cask in the tap every time a new release of `CiroFeliu/Taxilane` is published, without manual intervention, writing the new version and one `sha256` per macOS architecture.

#### Scenario: Release publicada con éxito
- **WHEN** the release workflow publishes a new GitHub Release with its arm64 and x64 `.dmg` files
- **THEN** a CI job reads the `sha256` of both `.dmg` files from the release's `SHA256SUMS`, regenerates `Casks/taxilane.rb` in the tap from the Cask template versioned in `CiroFeliu/Taxilane` with the new version and both checksums, and commits and pushes that change to the tap repository

#### Scenario: A macOS installer is missing
- **WHEN** the update job runs and either the arm64 or the x64 `.dmg` cannot be downloaded from the release
- **THEN** the job fails visibly in GitHub Actions without modifying the tap

#### Scenario: Re-ejecución sin cambios
- **WHEN** the update job runs again for a version already reflected in the Cask
- **THEN** no new commit is created (there are no differences to commit) and the job finishes without error

#### Scenario: Falla la autenticación contra el tap
- **WHEN** the token used to write to `CiroFeliu/homebrew-taxilane` is invalid or has expired
- **THEN** the job fails visibly in GitHub Actions, without affecting the already completed release publication

### Requirement: Install the taxilane command with the Cask
The Cask SHALL link the desktop app's executable as `taxilane` in Homebrew's `bin` folder, and during the transition the `shogun` transition command next to it, so installing the app also installs the command line tool, and uninstalling removes them all.

#### Scenario: Command available after install
- **WHEN** the user runs `brew install --cask taxilane`
- **THEN** `taxilane --version` works from a new terminal and prints the installed version

#### Scenario: Transition command after install
- **WHEN** the user runs `shogun --version` after `brew install --cask taxilane`
- **THEN** it prints the transition notice on standard error and the installed version on standard output

#### Scenario: Uninstall
- **WHEN** the user runs `brew uninstall --cask taxilane`
- **THEN** the `taxilane` and `shogun` links are removed together with the app

### Requirement: The cask uses the published installers
The cask rendered by each release SHALL download the `.dmg` names published by that release and declare the checksums from its `SHA256SUMS`, without recomputing the names with its own rule.

#### Scenario: Release 2.0.0
- **WHEN** version `2.0.0` is released
- **THEN** `brew install --cask taxilane` downloads `Taxilane-2.0.0-<arch>.dmg` and its checksum matches

### Requirement: Install via Homebrew Cask
The system SHALL offer a Homebrew Cask in the `CiroFeliu/homebrew-taxilane` tap that installs the latest published version of the app on macOS from the `.dmg` of the corresponding GitHub Release that matches the user's CPU architecture (arm64 or Intel x86_64), without the user choosing it manually. The documented install SHALL use the fully qualified cask name, so it works with Homebrew's tap trust without trusting the whole tap.

#### Scenario: Fresh install
- **WHEN** a user runs `brew install --cask CiroFeliu/taxilane/taxilane`
- **THEN** Homebrew taps the repository, downloads the `.dmg` of the latest release for the user's architecture and leaves the app installed in `/Applications`

#### Scenario: Installation on an Apple Silicon Mac
- **WHEN** a user with an Apple Silicon Mac runs `brew install --cask CiroFeliu/taxilane/taxilane`
- **THEN** Homebrew downloads the `arm64` `.dmg` and verifies it against the arm64 `sha256`

#### Scenario: Installation on an Intel Mac
- **WHEN** a user with an Intel Mac runs `brew install --cask CiroFeliu/taxilane/taxilane`
- **THEN** Homebrew downloads the `x64` `.dmg` and verifies it against the Intel `sha256`

#### Scenario: Opens without a Gatekeeper warning
- **WHEN** the user installs the Cask and opens the app for the first time
- **THEN** macOS opens it without the "the developer cannot be verified" warning, and the Cask shows no `caveats` about Gatekeeper or the quarantine attribute

### Requirement: Existing Homebrew installations move to the new cask
The tap SHALL declare the `shogunai` cask as renamed to `taxilane`, so a user who installed `shogunai` from the old tap gets Taxilane on their next upgrade once they trust the `taxilane` cask, without tapping again and without keeping ShogunAi installed next to it.

#### Scenario: Upgrade from ShogunAi
- **WHEN** a user who installed `shogunai` with `brew tap CiroFeliu/shogunai` runs `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai` after the release
- **THEN** Homebrew installs the `taxilane` cask, `ShogunAi.app` is removed, `Taxilane.app` is in `/Applications`, and `taxilane` and `shogun` work from a new terminal

#### Scenario: Upgrade without trusting the new cask
- **WHEN** that user runs `brew upgrade` without trusting the `taxilane` cask
- **THEN** Homebrew skips the tap and ShogunAi stays installed, which is why every place that tells the user how to move includes the trust step
