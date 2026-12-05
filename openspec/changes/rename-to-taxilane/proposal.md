# Proposal

## Why

The product is renamed from ShogunAi to Taxilane. Every visible and internal name changes with it: the command, the app, its identifiers, the code's packages, the repositories and the package managers. People who already have ShogunAi installed must keep working through the switch without redoing their setup.

## What Changes

- **BREAKING** The command is `taxilane` instead of `shogun`, in the CLI, the desktop app's launcher, the help, the guide, the hooks and every message. A transition `shogun` command keeps working until January 10, 2027. It prints a notice on standard error every time, also in hooks and JSON mode, and runs `taxilane`.
- **BREAKING** The app is Taxilane: `Taxilane.app`, `Taxilane-<version>-<arch>.dmg`, `Taxilane-<version>.msi`, the `.deb`'s `/opt/taxilane`, the notifications helper, the window titles, the about window and the tray. The macOS bundle id becomes `dev.taxilane`, with `dev.taxilane.notifications` for the helper. The Windows upgrade code stays, so the new `.msi` replaces an installed ShogunAi.
- **BREAKING** The code's packages move from `app.luxion.shogunai` to `dev.taxilane`, and every class, constant and resource named after the product is renamed (`ShogunTheme`, `ShogunFiles`, `SHOGUN_PLUGIN_ID`…). The Gradle root project is `Taxilane`.
- **BREAKING** The names on disk change: `~/.taxilane/`, `.taxilane.json`, `.taxilane-multirepo.json`, the worktree state files in the Git folder, the Gradle init scripts, the `TAXILANE_` reserved prefix and the `TAXILANE_ANDROID_DEVICE_SERIAL` and `TAXILANE_IOS_DEVICE_UDID` variables. The Herdr plugin is `taxilane.worktrees`, and the hooks call `taxilane hook`.
- Migration from ShogunAi, with a transition until January 10, 2027:
  - The user's folder is moved from `~/.shogunai` at startup.
  - The Claude Code hooks, the Herdr plugin, the Gradle init scripts and the launcher the app installed are replaced with the new names.
  - A repository's `.shogunai.json` and `.shogunai-multirepo.json` are still read when the new file is missing, with a notice and an action to rename them.
  - The old device variables are exported together with the new ones during the transition.
  - While any legacy leftover remains, the CLI warns about it on every command, including hooks and JSON mode, and the desktop app on every start. The session-start hook asks the agent to tell the user. A new `taxilane migrate` command, also an action in the desktop app, cleans every leftover.
- The release carrying the rename is 1.0.0.
- **BREAKING** Distribution moves to the new names: the repository `CiroFeliu/Taxilane`, the `taxilane` cask in `CiroFeliu/homebrew-taxilane`, the `taxilane` manifest in `CiroFeliu/scoop-taxilane`, and the winget identifier `CiroFeliu.Taxilane`. Existing Homebrew and Scoop installations move to the new package on their next upgrade. The CLI zip is `taxilane-<version>.zip`.
- The update check reads the releases of `CiroFeliu/Taxilane`. It recognizes installations made under the old names, so it shows the right command to move to Taxilane.
- Documentation, README, roadmap, release guide and AGENTS.md in English and Spanish use the new name. The repository states that the product is renamed, without giving reasons. Archived changes and the historical decisions log are left untouched.

## Capabilities

### New Capabilities
- `legacy-name-migration`: How an installation, a repository or an agent setup made under the ShogunAi name keeps working and moves to the Taxilane names. It covers the transition period, detecting and warning about leftovers, the `migrate` command, the user's folder, repository configuration files, worktree state files, the hooks, the Herdr plugin, the Gradle init scripts, the launcher, the device variables, the transition `shogun` command and the detection of old installations.

### Modified Capabilities
- `homebrew-cask-distribution`: the cask, its tap and its command take the new names, and the tap renames the old cask for existing installations.
- `windows-package-distribution`: the Scoop bucket and manifest take the new names, the old manifest keeps upgrading existing installations, and winget publishes `CiroFeliu.Taxilane`.
- `command-line-tool`: the command is installed as `taxilane` on every platform, plus the transition `shogun` command.
- `update-check`: the update instructions use the new package names and the repository `CiroFeliu/Taxilane`, including for installations made under the old names.
- `claude-code-hooks`: the hooks are recognized by the `taxilane hook ` prefix, and the old `shogun hook ` ones are treated as outdated hooks to replace.
- `machine-data-files`: the covered files live in the user's Taxilane folder.

The other living specs only change the product's name in their text, with no change in behavior. That rename is applied to `openspec/specs/` as a direct edit after the deltas above are synced (see design).

## Impact

- Every module (`core`, `cli`, `desktopApp`): packages, identifiers, texts, translation tables, tests and architecture tests (package names in their rules).
- Build and packaging: `settings.gradle.kts`, `desktopApp/build.gradle.kts`, `cli/build.gradle.kts`, the notifier's `Info.plist`, the icons' names if they carry the name.
- `.github/`: workflows (release, package, macOS installer, smoke test, tests), the Homebrew and Scoop templates, release notes and title files, the smoke fixtures.
- `integrations/herdr`: plugin id, name and command.
- `docs/` and `mkdocs.yml` (site name and URL), both READMEs, `AGENTS.md`, the roadmap, the release guide.
- Outside this repository, on the day of the release (done by the owner): renaming `CiroFeliu/ShogunAi`, `CiroFeliu/homebrew-shogunai` and `CiroFeliu/scoop-shogunai` on GitHub, and requesting `CiroFeliu.Taxilane` on winget once the pending `CiroFeliu.ShogunAi` submission is resolved. The Actions secrets keep their names.
- Users: macOS asks again for the Apple Events and notifications permissions, because the bundle id changes. A `.dmg` installation leaves `ShogunAi.app` next to `Taxilane.app` until the user deletes it.
