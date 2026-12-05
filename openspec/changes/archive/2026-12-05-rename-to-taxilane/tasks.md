## 1. Mechanical rename of the code

- [x] 1.1 Move `app/luxion/shogunai` to `dev/taxilane` in every source set of `core`, `cli` and `desktopApp` with `git mv`, and rewrite `package`, `import` and fully qualified names.
- [x] 1.2 Rename types, files and constants named after the product (`ShogunTheme`, `ShogunColors`, `ShogunFiles`, `ShogunCommand`, `ShogunEngine`, `ShogunDialog`, `SHOGUN_PLUGIN_ID`, `SHOGUN_PREFIX`, `WorktreeOrigin.SHOGUNAI`…), and the `"shogunai"` origin in `status --json`.
- [x] 1.3 Update the build scripts: `rootProject.name = "Taxilane"`, `mainClass`es, `applicationName = "taxilane"`, the e2e system properties and install folder, the generated-sources package in `core/build.gradle.kts`, `desktopApp`'s e2e package and launcher filter, and the ProGuard rules.
- [x] 1.4 Rewrite the architecture tests, `ArchitectureExceptions.kt` and `FILE_LENGTH_CAPS` keys for the new paths, keeping every entry, reason and cap value.
- [x] 1.5 Run `./gradlew test koverVerify` and confirm it passes with no behavior change.

## 2. Product name in texts and identity

- [x] 2.1 Replace `shogun`/`ShogunAi` with `taxilane`/`Taxilane` in the CLI's help, guide, messages and error prefix (`taxilane:`), the workflow rules and the session-start context.
- [x] 2.2 Replace the name in the desktop app's English and Spanish translation tables, window titles, about window, tray and notifications.
- [x] 2.3 Rename the on-disk names to their Taxilane forms: `~/.taxilane`, `.taxilane.json`, `.taxilane-multirepo.json`, `taxilane-env.json`, `taxilane-provisioning.json`, the `taxilane/` Git-folder subfolder, the init scripts, `.env.taxilane`, `__TAXILANE_PATH__`, the editor source and the headless system properties.
- [x] 2.4 Set the app identity: `packageName = "Taxilane"`, `bundleID = "dev.taxilane"`, the Apple Events usage text, the `.deb` messages, the notifier's `Info.plist` (`dev.taxilane.notifications`, `Taxilane`, `taxilane-notifier`) and its build task. Keep `upgradeUuid`.
- [x] 2.5 Point `GitHubReleaseSource`, the about window and every repository URL in code to `CiroFeliu/Taxilane`, with the `Taxilane/<version>` user agent.
- [x] 2.6 Update `integrations/herdr`: id `taxilane.worktrees`, name, description and `["taxilane", "hook", "herdr"]`; plugin source `CiroFeliu/Taxilane/integrations/herdr`.
- [x] 2.7 Update every test, fixture and smoke fixture to the new names, then run `./gradlew test koverVerify`.

## 3. Legacy names

- [x] 3.1 Add `LegacyNames` to `core`'s domain model with every old name listed in the design, and cover it with tests.

## 4. User folder migration

- [x] 4.1 Add `MigrateUserFolderUseCase` with its port for moving the folder and checking the old app lock: no-op when `~/.taxilane` exists, move when only `~/.shogunai` exists, refuse while the old lock is held, report both paths on failure. Test every case with fakes.
- [x] 4.2 Run it first in the desktop and CLI composition roots, the hooks included, and show its errors in each surface's usual way.

## 5. Repository and worktree files

- [x] 5.1 Make the repository-config and multirepo readers fall back to the legacy file name and report which name was read; make writers write the new name and delete the old file. Tests for new only, old only, both, and save.
- [x] 5.2 Print the one-line rename notice on stderr in the CLI, never in `--json` or hooks. Tests.
- [x] 5.3 Show the rename notice and the "Rename to .taxilane.json" action in the desktop project settings, in both languages. ViewModel tests.
- [x] 5.4 Make the environment state, provisioning record and agent session stores read the legacy names and migrate on write. Tests.

## 6. Agent integrations

- [x] 6.1 Accept both `taxilane hook ` and `shogun hook ` in the hooks matcher; legacy hooks are outdated, replaced in place on install and removed on uninstall. Tests for the delta's scenarios.
- [x] 6.2 Add `MigrateLegacyHooksUseCase` at desktop startup: rewrite the user settings only when they hold legacy hooks, never invalid JSON, reporting a failure in the leftovers notice. Tests.
- [x] 6.3 Replace `shogunai.worktrees` with `taxilane.worktrees` at desktop startup using the existing reinstall steps, reporting a failure in the leftovers notice. Tests with `FakeHerdrClient` only.
- [x] 6.4 Replace the legacy Gradle init scripts when checking or installing them. Tests.

## 7. Command, launcher and devices

- [x] 7.1 Write the transition `shogun` (Unix) and `shogun.cmd` (Windows) launchers: the notice with the January 10, 2027 date on stderr every time, `--json` and hooks included, then set `TAXILANE_INVOKED_AS=shogun` and run `taxilane` with the same arguments, stdin and exit code.
- [x] 7.2 Ship them in the CLI zip's `bin/` and the app resources (macOS, `.deb`). Add CLI end-to-end tests for the notice in plain, `--json` and hook runs, unchanged stdout, and the exit code.
- [x] 7.3 Make `command-line-tool-setup` install `taxilane`, detect its own `shogun` launcher and old `PATH` entry, and replace them with the transition command and the new folder. Tests for macOS, Linux and Windows through `osName`.
- [x] 7.4 Export `TAXILANE_*` device variables plus the legacy `SHOGUN_*` ones with the same value everywhere they're exported, and reserve both prefixes. Tests.

## 7b. Leftovers and `taxilane migrate`

- [x] 7b.1 Add `DetectLegacyLeftoversUseCase` with its quick depth (filesystem only) and full depth (Herdr plugin, `ShogunAi.app`, install channel). Tests for each leftover kind and for an empty result.
- [x] 7b.2 Print the quick leftovers notice on stderr from the CLI dispatcher for every command, `--json` and hooks included, naming the leftovers, `taxilane migrate` and the end date. Tests.
- [x] 7b.3 Make `taxilane hook session-start` add the agent line when leftovers exist or `TAXILANE_INVOKED_AS=shogun`. Tests.
- [x] 7b.4 Add `MigrateLegacyLeftoversUseCase` running each step independently (folder move or old-folder deletion, current repository's files, user and repository hooks, Herdr plugin, init scripts, launcher, `ShogunAi.app` to the Trash, package-manager commands shown), reporting cleaned, failed and remaining. Tests per step and for partial failure.
- [x] 7b.5 Add `taxilane migrate [--check] [--yes] [--json]` with help, confirmation, exit codes and JSON result, and list it in the CLI help and guide. Tests.
- [x] 7b.6 Show the desktop leftovers notice on every start while the full list isn't empty, with the "Migrate" action, its confirmation and its result, in both languages. ViewModel tests.

## 8. Updates and distribution

- [x] 8.1 Detect Homebrew (`taxilane` or `shogunai` cask), Scoop (`taxilane` or `shogunai` folder) and winget (`CiroFeliu.Taxilane` or `CiroFeliu.ShogunAi`), and show the update command for each, the moving commands included. Tests per scenario.
- [x] 8.2 Parse `taxilane:notes` markers, fall back to `shogunai:notes`, and strip nested legacy markers. Tests.
- [x] 8.3 Rename the Homebrew template to `.github/homebrew/taxilane.rb` with both binaries, and the Scoop template to `.github/scoop/taxilane.json` with both commands; update `render-cask.sh` and `render-manifest.sh`.
- [x] 8.4 Update `release.yml`: asset names, CLI zip name, nested notes markers, tap `homebrew-taxilane` with `Casks/taxilane.rb`, `cask_renames.json` and removal of `Casks/shogunai.rb`, bucket `scoop-taxilane` with `taxilane.json` and `shogunai.json` plus notes, winget `CiroFeliu.Taxilane`.
- [x] 8.5 Update `package.yml`, `macos-installer.yml`, `release-candidate.yml`, `smoke-test.yml`, `tests.yml`, `test-suite.yml`, `docs.yml` and `.github/smoke`, `.github/release-notes`, `.github/release-title` to the new names.

## 9. Docs and validation

- [x] 9.1 Rewrite `docs/` in English and Spanish, `mkdocs.yml` (site name, repo, `site_url`), both READMEs and `AGENTS.md` with the new names, including one sentence saying that ShogunAi is now Taxilane. Leave `docs/decisions/` untouched.
- [x] 9.2 Add the release-day runbook to `docs/process/release.md` and `release.es.md`, and the 1.0.0 release notes in both languages: the rename, `taxilane migrate`, the transition until January 10, 2027, the permissions prompt, the rollback and the `status --json` origin.
- [x] 9.3 Run `./gradlew test koverVerify` and `./gradlew :cli:e2eTest`, and check that `grep -ri shogun` outside `openspec/changes/archive/`, `docs/decisions/`, past release notes and the legacy-name code and tests finds nothing.
- [x] 9.4 Build the app locally and check it on macOS: an upgrade from a ShogunAi data folder, hooks and launcher, with the app run headless and isolated in a temporary home, never against the user's real Herdr or settings.
- [x] 9.5 Archive the change, then replace the product's names in `openspec/specs/` mechanically, except the old names `legacy-name-migration` describes. Update the roadmap in both languages: remove what this change completes and add a new section for the follow-up that ends the transition, to be released after January 10, 2027, removing every legacy name.
