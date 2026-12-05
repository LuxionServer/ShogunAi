## MODIFIED Requirements

### Requirement: Update instructions for each way of installing
The notice SHALL detect how the app was installed and remind the user of the matching way to update: the Homebrew command, the Scoop command, the winget command, or the installer to download for the platform. Commands SHALL be shown with a copy action and installers with a download action; the app SHALL NOT run a command or install anything itself. When the way can't be detected, it SHALL offer the release page of `CiroFeliu/Taxilane`.

#### Scenario: Homebrew
- **WHEN** the app was installed with the Homebrew cask
- **THEN** the notice reminds the user to run `brew upgrade --cask taxilane`, with a copy action

#### Scenario: Homebrew installation from ShogunAi
- **WHEN** Homebrew still holds the app as the `shogunai` cask
- **THEN** the notice reminds the user to run `brew update && brew upgrade --cask shogunai`, which moves it to the `taxilane` cask

#### Scenario: Scoop
- **WHEN** the app was installed with Scoop's `taxilane` manifest
- **THEN** the notice reminds the user to run `scoop update taxilane`

#### Scenario: Scoop installation from ShogunAi
- **WHEN** the app runs from Scoop's `shogunai` app folder
- **THEN** the notice reminds the user to run `scoop uninstall shogunai; scoop install taxilane`

#### Scenario: winget
- **WHEN** the app runs on Windows, outside Scoop, and winget lists `CiroFeliu.Taxilane` as installed
- **THEN** the notice reminds the user to run `winget upgrade CiroFeliu.Taxilane`

#### Scenario: winget installation from ShogunAi
- **WHEN** the app runs on Windows, outside Scoop, and winget lists `CiroFeliu.ShogunAi` and not `CiroFeliu.Taxilane`
- **THEN** the notice reminds the user to run `winget install CiroFeliu.Taxilane`

#### Scenario: Windows installer without winget
- **WHEN** the app runs on Windows, outside Scoop, and winget isn't available or doesn't list it
- **THEN** the notice offers to download the new `.msi`

#### Scenario: macOS without Homebrew
- **WHEN** the app was installed from a `.dmg` on an Apple Silicon Mac
- **THEN** the notice offers to download the new `-arm64.dmg`

#### Scenario: Linux package
- **WHEN** the app was installed from the `.deb`
- **THEN** the notice offers to download the new `.deb` and shows the command to install it after downloading

## ADDED Requirements

### Requirement: Move installations made under the old names
The update notice SHALL give an installation made under the ShogunAi names the command that moves it to Taxilane.

#### Scenario: Old cask
- **WHEN** Homebrew still holds the app as the `shogunai` cask and a newer release is found
- **THEN** the notice shows `brew update && brew upgrade --cask shogunai` instead of the `taxilane` command

### Requirement: Releases come from the renamed repository
The update check SHALL ask GitHub for the releases of `CiroFeliu/Taxilane`. Release notes SHALL be read from the Taxilane markers of the release body and, when a release has none, from the ShogunAi markers, without showing either marker.

#### Scenario: Release published as ShogunAi
- **WHEN** the running version is several releases behind and an older release body only has ShogunAi's note markers
- **THEN** the dialog shows that release's notes from those markers
