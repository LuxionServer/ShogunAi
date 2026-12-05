# Proposal

## Why

Homebrew requires tap trust by default since 6.0.0: it refuses to load a cask from a non-official tap unless the user trusts it, and commands that go through every installed cask, such as `brew upgrade`, skip untrusted ones without failing. Taxilane 1.0.0 was published with instructions that don't account for it:

- `brew tap CiroFeliu/taxilane` followed by `brew install --cask taxilane`, in the installation guide, fails with "Refusing to load cask … from untrusted tap".
- A ShogunAi installation from the `shogunai` cask stays on 0.14.0 after `brew update && brew upgrade --cask shogunai`, the command the guide, the update notice and `taxilane migrate` give, and nothing tells the user why.

Checked on a real machine with ShogunAi 0.14.0 from Homebrew: once the user runs `brew trust --cask cirofeliu/taxilane/taxilane`, `brew upgrade --cask shogunai` follows the tap's cask rename, removes `ShogunAi.app`, installs `Taxilane.app` 1.0.0 and links `taxilane` and `shogun` to it.

## What Changes

- The documented Homebrew install is `brew install --cask CiroFeliu/taxilane/taxilane`: a fully qualified name taps the repository and trusts only that cask, so later `brew upgrade --cask taxilane` works too. The installation guide and both READMEs use it, replacing the `brew tap` and whole-tap `brew trust` steps.
- The command that moves a ShogunAi Homebrew installation becomes `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai`, in the update notice, `taxilane migrate`, the desktop app's migration and the guide.
- The 1.0.1 release ships these fixes, so the published documentation and changelog stop showing the commands that fail.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `homebrew-cask-distribution`: the fresh install uses the fully qualified cask name, and moving from ShogunAi trusts the new cask first.
- `update-check`: the command shown to a ShogunAi Homebrew installation includes the trust step.
- `legacy-name-migration`: the migration shows the same command for the old Homebrew package.

## Impact

- `core`: `UpdateCommands.LEGACY_HOMEBREW` and the tests that expect it in `core`, `cli` and `desktopApp`.
- Docs: `docs/guide/installation.md` and `.es.md`, `README.md` and `README.es.md`.
- Release: 1.0.1 notes in both languages. The published 1.0.0 notes were corrected on GitHub by hand.
