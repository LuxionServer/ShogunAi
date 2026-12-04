## MODIFIED Requirements

### Requirement: Update instructions for each way of installing
The notice SHALL detect how the app was installed and remind the user of the matching way to update: the Homebrew command, the Scoop command, the winget command, or the installer to download for the platform. Commands SHALL be shown with a copy action and installers with a download action; the app SHALL NOT run a command or install anything itself. When the way can't be detected, it SHALL offer the release page.

#### Scenario: Homebrew
- **WHEN** the app was installed with the Homebrew cask
- **THEN** the notice reminds the user to run `brew upgrade --cask shogunai`, with a copy action

#### Scenario: Scoop
- **WHEN** the app was installed with Scoop
- **THEN** the notice reminds the user to run `scoop update shogunai`

#### Scenario: winget
- **WHEN** the app runs on Windows, outside Scoop, and winget lists `CiroFeliu.ShogunAi` as installed
- **THEN** the notice reminds the user to run `winget upgrade CiroFeliu.ShogunAi`

#### Scenario: Windows installer without winget
- **WHEN** the app runs on Windows, outside Scoop, and winget isn't available or doesn't list it
- **THEN** the notice offers to download the new `.msi`

#### Scenario: macOS without Homebrew
- **WHEN** the app was installed from a `.dmg` on an Apple Silicon Mac
- **THEN** the notice offers to download the new `-arm64.dmg`

#### Scenario: Linux package
- **WHEN** the app was installed from the `.deb`
- **THEN** the notice offers to download the new `.deb` and shows the command to install it after downloading
