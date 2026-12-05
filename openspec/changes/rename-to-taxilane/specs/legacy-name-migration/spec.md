## ADDED Requirements

### Requirement: Move the user's folder from the old name
When the user's Taxilane folder (`~/.taxilane`) doesn't exist and the ShogunAi folder (`~/.shogunai`) does, the desktop app and the CLI SHALL move the old folder to the new name before reading any machine file, keeping every file in it. When both folders exist, the system SHALL use the Taxilane folder and leave the old one untouched.

#### Scenario: First run after upgrading
- **WHEN** a user with `~/.shogunai/projects.json` runs `taxilane status` for the first time
- **THEN** the folder is now `~/.taxilane`, `~/.shogunai` no longer exists and the command lists the projects registered under ShogunAi

#### Scenario: Both folders exist
- **WHEN** `~/.taxilane` and `~/.shogunai` both exist
- **THEN** the system reads `~/.taxilane` and doesn't modify `~/.shogunai`

#### Scenario: ShogunAi still running
- **WHEN** the old folder's app lock is held by a running ShogunAi desktop app
- **THEN** the folder is not moved, and the desktop app or the CLI says that ShogunAi must be quit first, naming it, and exits without creating `~/.taxilane`

#### Scenario: The move fails
- **WHEN** the old folder can't be moved, for example because of its permissions
- **THEN** the system leaves both names as they were and fails with an error naming both folders and the cause

### Requirement: Read a repository's configuration under its old name
When a repository has no `.taxilane.json` but has `.shogunai.json`, the system SHALL read `.shogunai.json` as its configuration with the same rules. The same applies to `.taxilane-multirepo.json` and `.shogunai-multirepo.json` in a multirepo folder. When both names exist, the new one SHALL be used and the old one ignored. Every write SHALL go to the new name.

#### Scenario: Repository cloned with the old file
- **WHEN** a repository has only `.shogunai.json` declaring the Gradle provider
- **THEN** `taxilane status` and the desktop app treat the repository as declaring the Gradle provider

#### Scenario: Saving the configuration
- **WHEN** the user saves the repository configuration of a repository that has only `.shogunai.json`
- **THEN** the system writes `.taxilane.json`, deletes `.shogunai.json`, and says that the renamed file must be committed

#### Scenario: Both files present
- **WHEN** a repository has both `.taxilane.json` and `.shogunai.json`
- **THEN** only `.taxilane.json` is read

### Requirement: Say that a repository file uses the old name
When a repository's configuration is read from its old name, the desktop app SHALL show a notice in the project settings with an action to rename it, and the CLI SHALL print a one-line notice on standard error, naming the old and the new file. The notice SHALL NOT be printed in JSON mode, nor by the hooks.

#### Scenario: CLI notice
- **WHEN** the user runs `taxilane provision` in a repository that has only `.shogunai.json`
- **THEN** standard error has one line saying that `.shogunai.json` should be renamed to `.taxilane.json`, and the command works as usual

#### Scenario: Rename from the desktop app
- **WHEN** the user chooses the rename action in a project whose repository has only `.shogunai.json`
- **THEN** the file is renamed to `.taxilane.json` with its contents unchanged, and the notice disappears

#### Scenario: Hooks stay quiet
- **WHEN** `taxilane hook session-start` runs in a repository that has only `.shogunai.json`
- **THEN** it prints no rename notice

### Requirement: Read worktree state files under their old names
The state files the system keeps in a worktree's Git folder (agent session records, the environment state and the provisioning record) SHALL be read from their old ShogunAi names when the new ones are missing, and SHALL be written only under the new names, removing the old file or folder after a successful write.

#### Scenario: Environment state from ShogunAi
- **WHEN** a worktree has reserved ports recorded by ShogunAi and the user runs `taxilane env`
- **THEN** the same ports are printed, and they are recorded under the new name afterwards

### Requirement: Replace ShogunAi's Claude Code hooks
When the desktop app starts, and when `taxilane hooks install` runs, hooks in Claude Code's user settings whose command starts with `shogun hook ` SHALL be replaced with the current `taxilane hook ` ones, keeping every other setting and hook. At startup the app SHALL do it without asking only when the user had ShogunAi's hooks installed, and SHALL say once that it did. Settings that aren't valid JSON SHALL NOT be modified.

#### Scenario: Hooks installed under ShogunAi
- **WHEN** the user settings have ShogunAi's hooks and the desktop app starts for the first time as Taxilane
- **THEN** each ShogunAi hook is replaced by its `taxilane hook` equivalent, no hook is duplicated, and the app shows once that the hooks were updated to the new name

#### Scenario: No hooks installed
- **WHEN** the user settings have no ShogunAi hook
- **THEN** the app doesn't write the settings file

#### Scenario: Repository hooks
- **WHEN** a repository's `.claude/settings.json` has ShogunAi's hooks
- **THEN** `taxilane hooks status --project` reports them as outdated, and they keep working through the transition `shogun` command until `taxilane hooks install --project` replaces them

### Requirement: Replace ShogunAi's Herdr plugin
When the desktop app starts and Herdr reports the `shogunai.worktrees` plugin installed, the app SHALL remove it and install the `taxilane.worktrees` plugin, with the same steps the reinstall action uses. It SHALL say once that it did, and report the failure when a step fails, leaving the old plugin's commands working through the transition command.

#### Scenario: Old plugin installed
- **WHEN** Herdr lists `shogunai.worktrees` and not `taxilane.worktrees`
- **THEN** after startup Herdr lists `taxilane.worktrees` and not `shogunai.worktrees`

#### Scenario: Herdr not installed
- **WHEN** Herdr isn't installed
- **THEN** the app runs no Herdr command for the migration

### Requirement: Replace ShogunAi's Gradle init scripts
When a Gradle init script installed by ShogunAi (the iOS simulator or the headless app script, under its old file name) is present, the system SHALL install the current script under the Taxilane name and remove the old file the next time it checks or installs that script.

#### Scenario: Simulator init script
- **WHEN** Gradle's init folder has ShogunAi's iOS simulator init script and the user runs `taxilane simulator status` in a repository that applies Kotlin Multiplatform
- **THEN** the status reports the wiring as present, and the init folder has the Taxilane script and not the old one

### Requirement: Replace the launcher the app installed
When the desktop app finds a `shogun` launcher it had installed for the command-line tool, it SHALL install the `taxilane` launcher in the same folder and replace the old launcher with the transition command. When it had added a `PATH` entry pointing to the old installation's folder, it SHALL point it to the new one.

#### Scenario: Launcher from ShogunAi on macOS
- **WHEN** the app finds the `shogun` link it created pointing to `ShogunAi.app`
- **THEN** the folder has a `taxilane` link to the running app and a `shogun` transition command, and both work from a new terminal

### Requirement: Device variables under both names
During the transition, wherever the system exports a held physical device to a worktree, it SHALL export `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` and, with the same value, `SHOGUN_ANDROID_DEVICE_SERIAL` or `SHOGUN_IOS_DEVICE_UDID`. Both the `TAXILANE_` and the `SHOGUNAI_` prefixes SHALL stay reserved for the system's own variables.

#### Scenario: Android device held
- **WHEN** a worktree holds an Android device and the user runs `taxilane env`
- **THEN** the output has `TAXILANE_ANDROID_DEVICE_SERIAL` and `SHOGUN_ANDROID_DEVICE_SERIAL` with the same serial

### Requirement: Transition shogun command
Every installation channel that installs `taxilane` SHALL also install a `shogun` command during the transition. That command SHALL print one line on standard error saying that `shogun` is now `taxilane` and will be removed in a later release, then run `taxilane` with the same arguments, standard input and exit code. It SHALL print nothing on standard error when it runs as a hook (`shogun hook …`) or with `--json`.

#### Scenario: Old command typed by the user
- **WHEN** the user runs `shogun status`
- **THEN** standard error has the notice, standard output is the same as `taxilane status`, and the exit code is the same

#### Scenario: Old hook command
- **WHEN** an agent runs `shogun hook session-start` with the hook's JSON on standard input
- **THEN** the output is the same as `taxilane hook session-start` and nothing is printed on standard error

### Requirement: Recognize installations made under the old names
The installation channel SHALL be detected as Homebrew when Homebrew holds the `taxilane` or the `shogunai` cask, as Scoop when the app runs from Scoop's `taxilane` or `shogunai` app folder, and as winget when winget lists `CiroFeliu.Taxilane` or `CiroFeliu.ShogunAi`.

#### Scenario: Scoop installation from ShogunAi
- **WHEN** Taxilane runs from Scoop's `shogunai` app folder
- **THEN** the channel is Scoop

### Requirement: Old app left on macOS
When the desktop app runs on macOS and `ShogunAi.app` is still in the applications folder, it SHALL say once that the old app can be deleted, with an action that moves it to the Trash after confirmation.

#### Scenario: Installed from the dmg next to ShogunAi
- **WHEN** `/Applications/ShogunAi.app` exists and Taxilane starts
- **THEN** the app offers once to move `ShogunAi.app` to the Trash, and does it only when the user confirms
