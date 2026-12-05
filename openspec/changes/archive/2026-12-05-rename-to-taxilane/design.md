# Design

## Context

The product is renamed from ShogunAi to Taxilane, and everything named after it changes: command, app, identifiers, packages, repositories and package managers. The repository stays under the `CiroFeliu` account, renamed to `CiroFeliu/Taxilane`. The domain `taxilane.dev` belongs to the project.

Inventory of what carries the name (excluding `openspec/changes/archive/`, which is history):

- Code: about 2,100 files. Most of it is the `app.luxion.shogunai` package, plus types named after the product (`ShogunTheme`, `ShogunColors`, `ShogunFiles`, `ShogunCommand`, `ShogunEngine`…) and constants (`SHOGUN_PLUGIN_ID`, `SHOGUN_PREFIX`…).
- Identity of the app: `packageName = "ShogunAi"`, `bundleID = "app.luxion.shogunai"`, the helper `ShogunAi Notifications.app` (`app.luxion.shogunai.notifications`, executable `shogunai-notifier`), the MSI `upgradeUuid`, the `.deb`'s `/opt/shogunai`, the `NSAppleEventsUsageDescription` and the `.deb` maintainer messages.
- On the user's disk: `~/.shogunai/` (projects, settings, trust, multirepos, logs, app lock, agent sessions, headless, notifications, tour), `.shogunai.json` and `.shogunai-multirepo.json` versioned in other repositories, `shogunai-env.json`, `shogunai-provisioning.json` and the `shogunai/` folder inside each worktree's Git folder, the Gradle init scripts `shogunai-ios-simulator.init.gradle.kts` and `shogunai-headless.init.gradle.kts`, the `.env.shogunai` placeholder, `SHOGUN_ANDROID_DEVICE_SERIAL`/`SHOGUN_IOS_DEVICE_UDID`, the reserved `SHOGUNAI_` prefix, the `__SHOGUNAI_PATH__` marker, the `shogun hook …` hooks in Claude Code's settings, the Herdr plugin `shogunai.worktrees` installed from `CiroFeliu/ShogunAi/integrations/herdr`, the launcher and `PATH` entry the app installs, and the editor-launch source `shogunai`.
- Distribution: release workflow (asset names, Homebrew tap `homebrew-shogunai` and cask `shogunai`, Scoop bucket `scoop-shogunai` and manifest `shogunai`, winget `CiroFeliu.ShogunAi`), the CLI zip `shogun-<version>.zip`, the release-notes markers `<!-- shogunai:notes:en -->`, the macOS installer and smoke-test workflows.
- Update check: `GitHubReleaseSource` reads `CiroFeliu/ShogunAi`. It picks assets by suffix (`-arm64.dmg`, `.msi`, `.deb`), so renaming the assets doesn't break installed versions. Install channels are detected by `Caskroom/shogunai`, `scoop\apps\shogunai` and winget's `CiroFeliu.ShogunAi`.
- Docs: `docs/` (English and Spanish), `mkdocs.yml` (site name, repo URL), both READMEs, `AGENTS.md`, roadmap, release guide, `docs/assets/control-tower.png`.
- Specs: 79 living specs mention the name (about 1,900 times).

## Goals / Non-Goals

**Goals:**
- Every name a user, a package manager or the code sees is Taxilane.
- Anyone with ShogunAi installed keeps working after upgrading, without redoing the setup: projects, settings, trust, hooks, Herdr plugin, repository configurations and the `shogun` muscle memory.
- The first rename sets the pattern for later migrations: legacy names are read in one place, written never, and removed in a planned follow-up.

**Non-Goals:**
- Explaining why the product is renamed. The repository only says it is renamed.
- Rewriting history: archived changes, the decisions log (`docs/decisions/`), past release notes and Git history keep the old name.
- Touching the pending winget submission for `CiroFeliu.ShogunAi`.
- Renaming the repositories on GitHub. The owner does it on release day, following the runbook below.
- Moving anything to the `taxilane` GitHub organization.

## Decisions

### 1. One package root: `dev.taxilane`

Packages move from `app.luxion.shogunai` to `dev.taxilane` (`dev.taxilane.domain…`, `dev.taxilane.infrastructure`, `dev.taxilane.cli`, `dev.taxilane.ui…`). The bundle id is `dev.taxilane` and the helper's `dev.taxilane.notifications`. It is the reverse of the domain the project owns, and a two-part root is valid for both Java packages and bundle ids.

The rename is mechanical (move folders with `git mv`, rewrite `package`/`import` lines and fully qualified names in build scripts, ProGuard rules and architecture tests) and lands in the same change. Alternative considered: keep the packages. Rejected by the owner: from now on everything is Taxilane.

Types and constants named after the product are renamed: `ShogunTheme`→`TaxilaneTheme`, `ShogunFiles`→`TaxilaneFiles`, `SHOGUN_PLUGIN_ID`→`TAXILANE_PLUGIN_ID`, `WorktreeOrigin.SHOGUNAI`→`TAXILANE`, and so on. In `status --json`, the worktree origin `"shogunai"` becomes `"taxilane"`. That is a breaking change for scripts reading the JSON, and it is listed in the release notes.

### 2. Legacy names live in one place

A single `LegacyNames` object in `core`'s domain model holds every old name (`.shogunai`, `.shogunai.json`, `.shogunai-multirepo.json`, `shogunai-env.json`, `shogunai-provisioning.json`, `shogunai/`, the init scripts, `shogun hook `, `shogunai.worktrees`, the cask, Scoop app and winget ids, `SHOGUN_*` and `SHOGUNAI_`). Every compatibility read goes through it. The follow-up that ends the transition deletes this object and fixes what stops compiling. That is how later migrations should be done too.

### 3. The user's folder is moved, not merged

`TaxilaneFiles` resolves `~/.taxilane`. A `MigrateUserFolderUseCase` runs first in both composition roots (desktop `main` and CLI `Main`), before any machine file is read:
- `~/.taxilane` exists: do nothing.
- Only `~/.shogunai` exists: if its `app.lock` is held, a running ShogunAi would keep writing there, so fail with a message asking to quit ShogunAi. Otherwise `Files.move` (atomic rename, same volume).
- A failure leaves both as they were and reports both paths.

Moving instead of copying keeps a single source of truth: a ShogunAi still installed next to Taxilane (`.dmg` case) can't silently diverge. Alternative considered: read both folders with fallbacks forever. Rejected: every machine file would need two paths and the concurrency lock would split.

The CLI hooks (`taxilane hook …`) run the migration too, because they may be the first thing to run after an upgrade. It is a cheap `exists` check when there is nothing to do.

### 4. Repository files: read the old name, write the new one

`.shogunai.json` and `.shogunai-multirepo.json` are versioned in other people's repositories, so they can't be migrated for them. The repository-config readers look for the new name first, then the legacy one, and return which name they read. Writers always write the new name and delete the old one, so the user sees a rename in `git status`. The CLI prints a one-line notice on stderr (never in `--json` and never in hooks, where stderr reaches the agent); the desktop app shows a notice in the project settings with a "Rename to .taxilane.json" action.

Worktree state files inside the Git folder (`shogunai-env.json`, `shogunai-provisioning.json`, `shogunai/sessions`) are private to the machine, so they migrate lazily: read new, else old; write new, then delete old.

### 5. Agent integrations are replaced at startup

- Claude Code hooks: the hook matcher accepts both prefixes (`taxilane hook `, `shogun hook `). Legacy hooks count as outdated, so `hooks status` reports them and `hooks install` replaces them in place, keeping their position. At desktop startup, a `MigrateLegacyHooksUseCase` rewrites the user settings only when they contain legacy hooks. Repository `.claude/settings.json` files aren't touched at startup, because they are versioned. They count as leftovers (decision 6), `hooks status --project` flags them, `taxilane migrate` replaces them in the current repository, and they keep working through the transition command meanwhile.
- Herdr plugin: at desktop startup, if Herdr lists `shogunai.worktrees`, run the existing reinstall steps with the old id to unlink or uninstall and the new source `CiroFeliu/Taxilane/integrations/herdr` to install. The owner agreed to automatic replacement. These steps only run against a real Herdr in the shipped app; tests use `FakeHerdrClient`, as the project's AGENTS.md requires.
- Gradle init scripts: the check-or-install paths look for the legacy file name too, install the new one and delete the old one.
- Launcher: `command-line-tool-setup` already knows what it installed. When it finds its own `shogun` launcher (a link to the old app, or the `.cmd` it wrote on Windows), it installs `taxilane` and turns `shogun` into the transition command. A `PATH` entry pointing to the old install folder is replaced.

### 6. Transition `shogun` command

`shogun` is a thin shell launcher (`shogun` for Unix, `shogun.cmd` for Windows), shipped next to `taxilane` in every channel:
- macOS: inside `Taxilane.app/Contents/app/resources/`, linked by the cask as a second `binary` and installed by the app's launcher setup.
- Linux `.deb`: in `/opt/taxilane/lib/app/resources/`, installed by the app's launcher setup.
- Scoop: a second `pre_install` script and `bin` entry.
- CLI zip: in `bin/` next to `taxilane`.

Every time it runs it prints `shogun is now taxilane and stops working after January 10, 2027. Run taxilane migrate.` on stderr, for hooks and `--json` too. Then it sets `TAXILANE_INVOKED_AS=shogun` and `exec`s `taxilane` with the same arguments, so standard output, standard input and the exit code are untouched. The owner wants agents to see the notice and pass it on, so it isn't silenced for hooks or JSON. Stderr never corrupts JSON on stdout, and Claude Code ignores a hook's stderr when it exits with 0, so hooks keep working. Because hook stderr doesn't reach the model, `taxilane hook session-start` reads `TAXILANE_INVOKED_AS` and adds a line to the context it prints (stdout, which Claude Code gives the agent) asking it to tell the user to migrate. A JVM can't tell which name started it, which is why a script sets the variable; a script is also the simplest launcher that works everywhere. Its behavior is tested by CLI end-to-end tests against the installed distribution.

### 6b. Leftovers are warned about until they're gone

Notices are never shown "once": the goal is that every installation ends up clean. A `DetectLegacyLeftoversUseCase` returns the leftovers listed in the `legacy-name-migration` spec. It comes in two depths:
- Quick (CLI, hooks): only `exists` checks and reading files already read anyway (user folder, current repository's `.shogunai.json`/`.shogunai-multirepo.json` and `.claude/settings.json`, the user settings, the init scripts, the launcher). Hooks run on every prompt, so the quick depth never runs another program.
- Full (desktop app, `taxilane migrate`): adds the Herdr plugin (`herdr plugin list --json`), `ShogunAi.app` on macOS and the install channel (Homebrew cask, Scoop folder, winget id).

Every CLI command prints the quick list's notice on stderr when it isn't empty, through one place in the CLI's dispatcher, including `--json` and hooks. `session-start` adds the line for the agent. The desktop app shows a non-dismissable notice in the main window with a "Migrate" action while the full list isn't empty, on every start. The notice goes away when the leftovers are gone. Nothing records that a notice was shown.

`taxilane migrate [--check] [--yes] [--json]` and the desktop "Migrate" action share one `MigrateLegacyLeftoversUseCase`. It runs each step independently, so one failure doesn't stop the rest, and reports cleaned, failed and remaining leftovers. When both user folders exist, the old one is deleted after confirmation: Taxilane has been running on the new one, so the old one only holds stale state. Package-manager leftovers are reported with their command and never run, keeping the app's rule of not running package managers itself. Repository files are renamed only in the current repository, because that's the one the user is committing in. Other registered projects that still have them are listed.

### 6c. The transition ends on a date

The transition is measured in time, not releases, because the release cadence is irregular. It ends on **January 10, 2027**, and every notice states the date. The code doesn't change behavior by itself on that date. The follow-up change, added to the roadmap as a new section, is released after that date. It removes the `shogun` command, the legacy device variables and reserved prefix, the old Scoop manifest, the cask rename's companion steps, every legacy reader and `LegacyNames`. A leftover `.shogunai.json` then becomes an error telling the user to rename it.

### 7. Device variables are exported twice

`TAXILANE_ANDROID_DEVICE_SERIAL` and `TAXILANE_IOS_DEVICE_UDID` are the names; the `SHOGUN_*` ones are exported with the same value by `env`, `emulator start`, `simulator start`, `device` and the session-start context during the transition. Both `TAXILANE_` and `SHOGUNAI_` stay reserved. The workflow rules and guide only mention the new names.

### 8. Distribution

- Assets: `Taxilane-<version>-arm64.dmg`, `-x64.dmg`, `Taxilane-<version>.msi`, `taxilane_<version>_amd64.deb` (jpackage's naming from `packageName`), `taxilane-<version>.zip`, `SHA256SUMS`. Installed versions find them by suffix.
- Homebrew: the template becomes `.github/homebrew/taxilane.rb` (`cask "taxilane"`, `app "Taxilane.app"`, binaries `taxilane` and `shogun`). The release job writes `Casks/taxilane.rb` in `CiroFeliu/homebrew-taxilane` and makes sure the tap has `cask_renames.json` with `{"shogunai": "taxilane"}` and no `Casks/shogunai.rb`. Once the tap repository is renamed, GitHub redirects the old remote, so existing taps keep fetching. Homebrew then migrates the installed `shogunai` cask to `taxilane` on `brew update`/`upgrade`. This is verified on a clean machine before release (task 9.4), because it's the riskiest path.
- Scoop: the template becomes `.github/scoop/taxilane.json`. The job writes `bucket/taxilane.json` and, during the transition, `bucket/shogunai.json` rendered from the same template plus a `notes` entry. The app's Scoop detection accepts both app folders.
- winget: the job publishes `CiroFeliu.Taxilane`. Until that identifier exists in winget-pkgs, the job fails visibly without blocking the rest (it already behaves like that). The first submission is made by the owner once the pending `CiroFeliu.ShogunAi` one is resolved. The MSI keeps ShogunAi's upgrade code, so Taxilane replaces ShogunAi whatever installed it.
- Release notes markers become `<!-- taxilane:notes:en|es -->`. During the transition the workflow wraps the same text in the legacy markers inside the new ones, so installed ShogunAi versions still find their notes. The new parser strips the legacy markers from inside the block and falls back to them for older releases.

### 9. macOS identity change

A new bundle id is a new app for macOS. Apple Events and notifications permissions are asked again, the `.dmg` installs `Taxilane.app` next to `ShogunAi.app`, and both could run at once. Moving the folder (decision 3) refuses to proceed while ShogunAi holds its lock. `ShogunAi.app` counts as a leftover, so Taxilane warns about it on every start and `taxilane migrate` moves it to the Trash. The release notes tell users about the permission prompts.

### 10. Specs and docs

Spec deltas cover only behavior that changes (the capabilities in the proposal). After `/opsx:archive` syncs them, a mechanical pass replaces the product's names in `openspec/specs/` (`ShogunAi`→`Taxilane`, `shogun `→`taxilane `, file names, packages), leaving the legacy-name-migration spec's old names as they are. That pass changes no behavior, and writing 79 deltas that only rename would bury the real changes in review.

`docs/` (both languages), the READMEs, `AGENTS.md`, `mkdocs.yml` and the release guide are rewritten with the new names. The release guide gets the release-day runbook. The index page and READMEs say once that "ShogunAi is now Taxilane", with no reasons. `docs/decisions/` stays as it is (read-only by the project's rules).

### 11. Architecture rules, caps and coverage

- Architecture tests and `ArchitectureExceptions.kt` reference package paths; they are rewritten with the packages, keeping every entry and reason.
- `FILE_LENGTH_CAPS` keys follow their files' new paths with the same values. No cap is raised and no file is added. New migration code goes into new files.
- Kover rules don't change. Every new line in `core` and `cli` (legacy readers, migrations, both-prefix matcher, channel detection) gets unit tests with fakes. No `@Serializable` class with all-default fields is added, so `core`'s branch maximum is unchanged.

## Risks / Trade-offs

- [Huge diff hides real changes] → Implement in two stages before the single implementation commit. First comes the mechanical rename (tasks 1–3), verified by `./gradlew test koverVerify` with no behavior change. Then come the migration features. The pull request description points reviewers at the migration files.
- [Homebrew cask rename across a renamed tap behaves differently than expected] → Verify on a clean account (the project's clean-account rehearsal) with the old tap installed before announcing. Fallback: keep publishing `Casks/shogunai.rb` as a cask that installs Taxilane and declares `deprecate!` pointing to `taxilane`.
- [Running ShogunAi and Taxilane at once] → The folder move refuses while ShogunAi's lock is held. After the move, a still-running ShogunAi CLI recreates `~/.shogunai` only if run again. That folder is then reported as a leftover and deleted by `taxilane migrate`.
- [GitHub Pages docs URL changes with the repository name and isn't redirected] → `mkdocs.yml`'s `site_url` moves. The README links the new URL. The old Pages URL stops working; acceptable for a young project.
- [Release-day ordering] → Code points to the new repository names before they exist. The runbook orders it: merge to `develop`, rename the three repositories, then cut the release. The release workflow fails visibly if a target repository is missing.
- [Old tokens] → The Actions secrets keep their names; their fine-grained scopes must include the renamed tap and bucket. GitHub keeps a token's repository access across a rename, but the runbook has a check for it.

## Migration Plan

Release-day runbook (owner), added to `docs/process/release.md`:
1. Merge the pull request into `develop` and follow the normal release branch.
2. Before the release workflow runs, rename on GitHub: `CiroFeliu/ShogunAi`→`CiroFeliu/Taxilane`, `CiroFeliu/homebrew-shogunai`→`CiroFeliu/homebrew-taxilane`, `CiroFeliu/scoop-shogunai`→`CiroFeliu/scoop-taxilane`. Check that `HOMEBREW_TAP_TOKEN` and `SCOOP_BUCKET_TOKEN` still list the renamed repositories.
3. Update local clones' remotes (`git remote set-url`) and the GitHub Pages settings if needed.
4. Run the release. Check the tap has `Casks/taxilane.rb` and `cask_renames.json`, and the bucket has `taxilane.json` and `shogunai.json`.
5. Rehearse an upgrade from the previous ShogunAi on a clean account: Homebrew, `.dmg`, Scoop and `.msi`.
6. Once the pending `CiroFeliu.ShogunAi` winget submission is resolved, submit `CiroFeliu.Taxilane`.

Rollback: the previous ShogunAi release keeps working on its own (its data is untouched until Taxilane first runs). After the move, a user who goes back to ShogunAi can rename `~/.taxilane` to `~/.shogunai`; the release notes say so.

## Open Questions

None. The transition ends on January 10, 2027 (decision 6c). The release carrying this change is **1.0.0**, after 0.14.0, because the command, the JSON origin, the packages and every distribution name break.

## Implementation notes

Decisions taken while implementing, beyond the ones above:

- The repository-config rename notice (5.2) is the CLI's leftovers notice line, as the spec describes, rather than a separate message.
- The desktop app has no current repository, so its "Migrate" action renames the legacy configuration of every registered project instead of offering a per-project "Rename to .taxilane.json" action (5.3).
- `taxilane migrate --json` without `--yes` only plans, and exits like `--check`.
- When moving the user's folder fails, the desktop app reads the language of its error from the legacy settings, since the new ones don't exist yet.
- Device variables are reserved under `TAXILANE_`, so a user override only works through the legacy `SHOGUN_*` names during the transition.
- Multirepo registry keys are normalized when read, so approvals given under ShogunAi survive.
- The applications folders and Homebrew Caskrooms are part of `HostEnvironment`, like the user's bin folders, so the desktop end-to-end tests run against isolated folders instead of the machine's `/Applications` and Caskroom. Those tests also drop every inherited `HERDR_*`, `ORCA_*` and `GRADLE_USER_HOME` variable.
- jpackage drops the executable bit of the files in the app's resources. The build sets it again on `resources/shogun` after `createDistributable`, and `CommandLineTool` sets it before linking the transition command, so an app built without the fix still links a runnable command. Changing the bit doesn't break the code signature.
- The window helper script is written under its Taxilane name and deletes the one left under its ShogunAi name.
- The fix for the Compose 1.13 deprecations that broke `develop` (pull request #338) is brought into the renamed paths in this change, so the branch builds before `develop` is merged into it.
