## MODIFIED Requirements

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
