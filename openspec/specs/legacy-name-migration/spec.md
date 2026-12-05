# legacy-name-migration Specification

## Purpose

Keep a ShogunAi setup working after the product became Taxilane: read the legacy names until the transition ends, replace what the app installed on the machine, warn about what is left, and migrate it on request.

## Requirements

### Requirement: Transition period
The transition from the ShogunAi names SHALL last until January 10, 2027. Until then the system SHALL keep reading every legacy name this capability lists and provide the transition `shogun` command. Every notice about legacy names SHALL state that date as the end of the transition.

#### Scenario: Notice names the date
- **WHEN** any notice about legacy names is shown
- **THEN** it says that the old names stop working after January 10, 2027

### Requirement: Legacy leftovers on disk
The system SHALL treat as a legacy leftover, while it exists, the ShogunAi user folder `~/.shogunai`, a repository's `.shogunai.json`, a multirepo folder's `.shogunai-multirepo.json`, a Gradle init script under its ShogunAi name, and the `shogun` launcher or `PATH` entry the app installed for ShogunAi. `taxilane migrate --check` SHALL list every leftover, each with what migrating does to it.

#### Scenario: Leftovers listed
- **WHEN** `~/.shogunai` exists and the current repository has `.shogunai.json`
- **THEN** `taxilane migrate --check` lists both, says that the folder will be moved and the file renamed, and exits with code 1

#### Scenario: Nothing left
- **WHEN** no leftover exists
- **THEN** `taxilane migrate --check` says the migration is complete and exits with code 0

### Requirement: Legacy leftovers outside the files
The system SHALL also treat as a legacy leftover a Claude Code hook whose command starts with `shogun hook ` (in the user settings or a repository's settings), the `shogunai.worktrees` Herdr plugin, `ShogunAi.app` in the applications folder on macOS, and an installation held by the `shogunai` Homebrew cask, Scoop's `shogunai` manifest or winget's `CiroFeliu.ShogunAi`.

#### Scenario: Old plugin listed
- **WHEN** Herdr lists `shogunai.worktrees`
- **THEN** `taxilane migrate --check` lists it and says it will be replaced by `taxilane.worktrees`

### Requirement: CLI warns while leftovers remain
While a leftover remains, every CLI command SHALL print on standard error, every time, a notice naming the leftovers it found and asking to run `taxilane migrate`, in JSON mode and when run as a hook too. The CLI SHALL only look for leftovers it can check without running other programs: the user folder, the current repository's files and settings, the user settings, the init scripts and the launcher.

#### Scenario: CLI notice
- **WHEN** the user runs `taxilane status` in a repository that has `.shogunai.json`
- **THEN** standard error has the notice naming `.shogunai.json` and `taxilane migrate`, and standard output is the usual status

#### Scenario: JSON mode
- **WHEN** the user runs `taxilane status --json` in a repository that has `.shogunai.json`
- **THEN** standard output is the usual JSON and standard error has the notice

#### Scenario: Clean setup
- **WHEN** no leftover exists
- **THEN** no command, hook or window shows a migration notice

### Requirement: Agents are told to have the setup migrated
While a leftover the CLI can check remains, `taxilane hook session-start` SHALL add to the context it prints a line asking the agent to tell the user that the setup must be migrated, naming the leftovers and `taxilane migrate`.

#### Scenario: Agent told at session start
- **WHEN** `taxilane hook session-start` runs in a repository whose `.claude/settings.json` has ShogunAi hooks
- **THEN** the printed context has a line asking the agent to tell the user to run `taxilane migrate`, naming the repository's hooks

### Requirement: Desktop app warns while leftovers remain
Every time the desktop app starts while any leftover remains, it SHALL show a notice in the main window listing them with a "Migrate" action. The notice SHALL disappear when no leftover remains, and SHALL NOT be dismissed for good while one does.

#### Scenario: Warned on every start
- **WHEN** the desktop app starts again while `ShogunAi.app` is still in the applications folder
- **THEN** the leftovers notice is shown again

### Requirement: Migrate every leftover
`taxilane migrate` and the desktop app's "Migrate" action SHALL show the planned steps and ask for confirmation, unless `--yes` is given, then clean every leftover they can: move `~/.shogunai` as the startup move does or, when both folders exist, delete it; rename the current repository's legacy files; replace the legacy hooks of the user settings and the current repository, the Herdr plugin, the init scripts and the launcher; and move `ShogunAi.app` to the Trash.

#### Scenario: Full migration
- **WHEN** the user runs `taxilane migrate --yes` with `~/.shogunai`, the current repository's `.shogunai.json` and legacy user hooks
- **THEN** `~/.taxilane` holds the old folder's files, the repository has `.taxilane.json` and no `.shogunai.json`, the user settings have only `taxilane hook` commands, and the command reports each step and says that the renamed file must be committed

#### Scenario: Both folders exist
- **WHEN** `~/.taxilane` and `~/.shogunai` both exist and the user confirms the migration
- **THEN** `~/.shogunai` is deleted and `~/.taxilane` is unchanged

#### Scenario: Old Homebrew package
- **WHEN** Homebrew holds the app as the `shogunai` cask
- **THEN** the migration shows `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai` and runs nothing for it

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is changed

#### Scenario: JSON mode without confirmation
- **WHEN** the user runs `taxilane migrate --json` without `--yes`
- **THEN** it asks nothing, changes nothing and reports the planned steps as JSON

### Requirement: Report what the migration did
The migration SHALL report what it cleaned, what failed and why, and what is left, running each step even when an earlier one fails. It SHALL list the registered projects whose repositories still have a legacy file, and show the command that moves an installation held by an old package without running it. `taxilane migrate --json` SHALL report the same as JSON, following the CLI's JSON rules.

#### Scenario: One step fails
- **WHEN** replacing the Herdr plugin fails during `taxilane migrate --yes`
- **THEN** the other steps still run, the report names the plugin step with its error, and the plugin is listed as left

### Requirement: Move the user's folder at startup
When `~/.taxilane` doesn't exist and `~/.shogunai` does, the desktop app and the CLI SHALL move the old folder to the new name before reading any machine file, keeping every file in it. When both exist, they SHALL use `~/.taxilane` and leave the old one to the migration.

#### Scenario: First run after upgrading
- **WHEN** a user with `~/.shogunai/projects.json` runs `taxilane status` for the first time
- **THEN** the folder is now `~/.taxilane`, `~/.shogunai` no longer exists and the command lists the projects registered under ShogunAi

#### Scenario: ShogunAi still running
- **WHEN** the old folder's app lock is held by a running ShogunAi desktop app
- **THEN** the folder is not moved, and the desktop app or the CLI says that ShogunAi must be quit first, naming it, and exits without creating `~/.taxilane`

#### Scenario: The move fails
- **WHEN** the old folder can't be moved, for example because of its permissions
- **THEN** the system leaves both names as they were and fails with an error naming both folders and the cause

### Requirement: Read a repository's configuration under its old name
When a repository has no `.taxilane.json` but has `.shogunai.json`, the system SHALL read `.shogunai.json` as its configuration with the same rules. The same applies to `.taxilane-multirepo.json` and `.shogunai-multirepo.json` in a multirepo folder. When both names exist, the new one SHALL be used and the old one ignored. Every write SHALL go to the new name and delete the old file.

#### Scenario: Repository cloned with the old file
- **WHEN** a repository has only `.shogunai.json` declaring the Gradle provider
- **THEN** `taxilane status` and the desktop app treat the repository as declaring the Gradle provider

#### Scenario: Saving the configuration
- **WHEN** the user saves the repository configuration of a repository that has only `.shogunai.json`
- **THEN** the system writes `.taxilane.json`, deletes `.shogunai.json`, and says that the renamed file must be committed

#### Scenario: Both files present
- **WHEN** a repository has both `.taxilane.json` and `.shogunai.json`
- **THEN** only `.taxilane.json` is read, and `.shogunai.json` is still reported as a leftover

### Requirement: Read worktree state files under their old names
The state files the system keeps in a worktree's Git folder (agent session records, the environment state and the provisioning record) SHALL be read from their ShogunAi names when the new ones are missing, and SHALL be written only under the new names, removing the old file or folder after a successful write.

#### Scenario: Environment state from ShogunAi
- **WHEN** a worktree has reserved ports recorded by ShogunAi and the user runs `taxilane env`
- **THEN** the same ports are printed, and they are recorded under the new name afterwards

### Requirement: Replace user-level integrations at startup
When the desktop app starts, it SHALL replace the legacy hooks in Claude Code's user settings, the `shogunai.worktrees` Herdr plugin, the legacy Gradle init scripts and the launcher it installed for ShogunAi with their Taxilane equivalents, without asking. It SHALL keep every other setting and hook, never modify settings that aren't valid JSON, and report a failed step in the leftovers notice. Repository settings SHALL NOT be changed at startup, because they are versioned.

#### Scenario: Hooks installed under ShogunAi
- **WHEN** the user settings have ShogunAi's hooks and the desktop app starts
- **THEN** each one is replaced by its `taxilane hook` equivalent and no hook is duplicated

#### Scenario: Old plugin installed
- **WHEN** Herdr lists `shogunai.worktrees` and not `taxilane.worktrees`
- **THEN** after startup Herdr lists `taxilane.worktrees` and not `shogunai.worktrees`

#### Scenario: Herdr not installed
- **WHEN** Herdr isn't installed
- **THEN** the app runs no Herdr command for the migration

#### Scenario: Launcher from ShogunAi on macOS
- **WHEN** the app finds the `shogun` link it created pointing to `ShogunAi.app`
- **THEN** the folder has a `taxilane` link to the running app and a `shogun` transition command, and both work from a new terminal

#### Scenario: Plugin replacement fails
- **WHEN** installing `taxilane.worktrees` fails
- **THEN** the leftovers notice says so with the error, and the old plugin's commands keep working through the transition command

### Requirement: Device variables under both names
During the transition, wherever the system exports a held physical device to a worktree, it SHALL export `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` and, with the same value, `SHOGUN_ANDROID_DEVICE_SERIAL` or `SHOGUN_IOS_DEVICE_UDID`. Both the `TAXILANE_` and the `SHOGUNAI_` prefixes SHALL stay reserved for the system's own variables.

#### Scenario: Android device held
- **WHEN** a worktree holds an Android device and the user runs `taxilane env`
- **THEN** the output has `TAXILANE_ANDROID_DEVICE_SERIAL` and `SHOGUN_ANDROID_DEVICE_SERIAL` with the same serial

### Requirement: Transition shogun command
Every installation channel that installs `taxilane` SHALL also install a `shogun` command during the transition. Every time it runs, in JSON mode and as a hook too, it SHALL print on standard error that `shogun` is now `taxilane` and stops working after January 10, 2027, then run `taxilane` with the same arguments, standard input and exit code, without changing standard output.

#### Scenario: Old command typed by the user
- **WHEN** the user runs `shogun status`
- **THEN** standard error has the notice, standard output is the same as `taxilane status`, and the exit code is the same

#### Scenario: Old command in JSON mode
- **WHEN** a script runs `shogun status --json`
- **THEN** standard output is the same JSON as `taxilane status --json` and standard error has the notice

### Requirement: Agents are told when something still calls shogun
When the transition command runs `taxilane hook session-start`, the printed context SHALL ask the agent to tell the user that something still calls `shogun` and must be migrated.

#### Scenario: Old hook command at session start
- **WHEN** an agent runs `shogun hook session-start` with the hook's JSON on standard input
- **THEN** standard error has the notice, and the printed context has the usual context plus a line asking the agent to tell the user to run `taxilane migrate`

### Requirement: Recognize installations made under the old names
The installation channel SHALL be detected as Homebrew when Homebrew holds the `taxilane` or the `shogunai` cask, as Scoop when the app runs from Scoop's `taxilane` or `shogunai` app folder, and as winget when winget lists `CiroFeliu.Taxilane` or `CiroFeliu.ShogunAi`.

#### Scenario: Scoop installation from ShogunAi
- **WHEN** Taxilane runs from Scoop's `shogunai` app folder
- **THEN** the channel is Scoop, and the installation is reported as a leftover
