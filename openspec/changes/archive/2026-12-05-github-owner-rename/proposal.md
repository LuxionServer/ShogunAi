# Proposal

## Why

On 2026-12-05 the repository moved from `LuxionServer/ShogunAi` to `CiroFeliu/ShogunAi`, together with `homebrew-shogunai`, `scoop-shogunai`, `shogunai-demo` and `shogunai-demo-mobile`. GitHub redirects the old URLs, but the old owner is still written across the code, the workflows, the docs and the living specs. Redirects are not a contract: a new repository named `LuxionServer/ShogunAi` would break them, the release workflow clones the tap and the bucket through them, and every user-facing install command still names the old tap and winget identifier.

The winget package was never accepted under `LuxionServer.ShogunAi`; the new submission (microsoft/winget-pkgs#497403, version 0.14.0) uses `CiroFeliu.ShogunAi`, so nobody has an install to keep under the old identifier.

## What Changes

- Every GitHub URL and `LuxionServer/<repo>` reference to the five moved repositories names `CiroFeliu` instead: code, tests, workflows, README, `mkdocs.yml`, `AGENTS.md` and the docs in both languages.
- The Homebrew tap is `CiroFeliu/shogunai` and the Scoop bucket `CiroFeliu/scoop-shogunai`.
- The release workflow clones the tap and the bucket from `CiroFeliu`, and publishes winget updates for `CiroFeliu.ShogunAi`.
- The app checks for updates against `CiroFeliu/ShogunAi`'s releases, links its About window and release page there, and detects a winget install and suggests its upgrade command with `CiroFeliu.ShogunAi`.
- The Herdr plugin is installed and reinstalled from `CiroFeliu/ShogunAi/integrations/herdr`.
- The `.msi` manufacturer becomes `CiroFeliu`; its upgrade code doesn't change, so a newer `.msi` still replaces an older one.
- The release guide describes the bucket, winget and token setup under `CiroFeliu`.
- Historical text keeps the old name: published release notes and changelogs, and archived OpenSpec changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `homebrew-cask-distribution`: the tap and the source repository are under `CiroFeliu`.
- `windows-package-distribution`: the winget identifier is `CiroFeliu.ShogunAi` and the Scoop bucket is `CiroFeliu/scoop-shogunai`.
- `update-check`: winget detection and the upgrade reminder use `CiroFeliu.ShogunAi`.
- `herdr-integration` and `herdr-plugin-health`: the plugin is installed from `CiroFeliu/ShogunAi/integrations/herdr`.
- `release-integrity`: attestations are verified with `--repo CiroFeliu/ShogunAi`.

## Impact

- `core`: `HerdrPlugin.SHOGUN_PLUGIN_SOURCE`, `UpdateCommands.WINGET_ID`, `GitHubReleaseSource`'s endpoint and default release page, and their tests and fixtures.
- `cli`: tests and end-to-end tests that expect the plugin source.
- `desktopApp`: the About window's repository URL, the `.msi` vendor, and UI tests.
- `.github`: the Cask and Scoop templates and `release.yml`.
- Docs, README, `mkdocs.yml`, `AGENTS.md` and the Herdr integration README.
