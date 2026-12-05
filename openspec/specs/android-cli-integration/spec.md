# android-cli-integration Specification

## Purpose

Lets Taxilane work alongside Google's official `android` command-line tool when it is installed: agents use it on their worktree's own emulator without bypassing the emulator pool, its usage metrics stay off unless the person turns them on, and its agent skill and `android init` never change the machine behind the person's back.

## Requirements

### Requirement: Detect the Android CLI
The system SHALL consider the Android CLI installed when an executable named `android` (`android.exe` on Windows) is found in a folder of the `PATH` Taxilane uses to find tools. It SHALL read its version only when a check or command shows the version, never to decide whether it is installed.

#### Scenario: Installed with Homebrew
- **WHEN** `/opt/homebrew/bin/android` exists and `/opt/homebrew/bin` is in the `PATH`
- **THEN** the Android CLI counts as installed at that path

#### Scenario: Not on the PATH
- **WHEN** no folder of the `PATH` has an `android` executable
- **THEN** the Android CLI counts as not installed, and nothing about it is run

### Requirement: Taxilane's own calls never send metrics
Every `android` command Taxilane runs SHALL pass `--no-metrics` before the subcommand, whatever the metrics setting says. The only command it SHALL run is reading the version with `android --no-metrics --version`, within a time limit. It SHALL NOT run any other `android` subcommand.

#### Scenario: Reading the version
- **WHEN** the installation check reads the Android CLI's version
- **THEN** it runs `android --no-metrics --version` and no other `android` command

#### Scenario: Metrics turned on
- **WHEN** the person has turned the metrics setting on and `taxilane android` reads the version
- **THEN** the command still passes `--no-metrics`

### Requirement: Metrics setting
The machine settings SHALL hold whether the person allows the Android CLI's usage metrics, off by default and when the settings file doesn't have it. `taxilane android metrics on|off` and the switch in the desktop app's Tools preferences SHALL change it in the same file. The CLI and the app SHALL read the same value.

#### Scenario: Default
- **WHEN** the settings file has never stored the metrics setting
- **THEN** metrics count as off

#### Scenario: Turned on from the CLI
- **WHEN** the person runs `taxilane android metrics on`
- **THEN** the setting is stored as on, the command confirms it, and the desktop app's switch shows it on the next time it reads the settings

#### Scenario: Turned off from the app
- **WHEN** the person turns the switch off in Tools preferences
- **THEN** `taxilane android` reports metrics as off

### Requirement: Show the Android CLI's state
`taxilane android` SHALL print whether the Android CLI is installed, its path and version when it is, whether metrics are allowed, and every folder where the `android-cli` agent skill is installed. With `--json` it SHALL print the same as one JSON object. It SHALL exit with 0 whether or not the Android CLI is installed.

#### Scenario: Installed, metrics off, skill in Claude Code's folder
- **WHEN** `android` is installed in version 1.1.16919734, metrics are off and Claude Code's skills folder has the `android-cli` skill
- **THEN** the output names the path, the version, metrics off and Claude Code's skills folder

#### Scenario: Not installed
- **WHEN** `android` isn't on the `PATH`
- **THEN** the output says it isn't installed, still shows the metrics setting, and the exit code is 0

#### Scenario: JSON
- **WHEN** the person runs `taxilane android --json`
- **THEN** the output is one JSON object with whether it is installed, the path, the version, whether metrics are allowed and the list of skill folders

### Requirement: Guide rule for the Android CLI
In a repository that declares the emulator provider, when the Android CLI is installed, the `resources` topic and the `SessionStart` context SHALL tell agents to start the worktree's emulator with `taxilane emulator start` and pass `--device "$ANDROID_SERIAL"` to `android run`, `install`, `layout`, `screen` and `input`. They SHALL also tell agents never to use `android emulator start` or `stop`.

#### Scenario: Repository with the emulator provider and the CLI installed
- **WHEN** a session starts in a worktree of a repository that declares the emulator provider and `android` is on the `PATH`
- **THEN** the context tells the agent to pass `--device "$ANDROID_SERIAL"` to those `android` commands after `taxilane emulator start`, and never to start or stop emulators with `android emulator`

#### Scenario: CLI not installed
- **WHEN** the repository declares the emulator provider and `android` isn't on the `PATH`
- **THEN** `taxilane guide` prints the rule after the applicable ones, marked with its condition, and the session context doesn't include it

#### Scenario: Repository without the emulator provider
- **WHEN** the repository doesn't declare the emulator provider and `android` is installed
- **THEN** the rule isn't among the applicable rules or in the session context

### Requirement: The rule keeps metrics off unless allowed
While the metrics setting is off, the Android CLI rule SHALL tell agents to pass `--no-metrics` to every `android` command. While it is on, the rule SHALL NOT mention metrics.

#### Scenario: Metrics off
- **WHEN** the session context includes the Android CLI rule and metrics are off
- **THEN** the rule tells the agent to pass `--no-metrics` to every `android` command

#### Scenario: Metrics on
- **WHEN** the person turned metrics on
- **THEN** the rule says nothing about `--no-metrics`

### Requirement: The rule takes precedence over the Android skill
The Android CLI rule SHALL state that, for emulators and devices, Taxilane's rules take precedence over the `android-cli` skill. It SHALL tell agents not to run `android init` or `android skills add` unless the person asks for it.

#### Scenario: Skill installed
- **WHEN** an agent has the `android-cli` skill, which manages emulators with `android emulator` and lists serials with `adb devices`
- **THEN** the session context it gets says Taxilane's rules win for emulators and devices

### Requirement: Never run or suggest android init
Taxilane SHALL NOT run `android init`, `android skills add` or `android skills remove`, and no output, fix or guide text SHALL suggest running `android init`.

#### Scenario: Skill missing
- **WHEN** the Android CLI is installed and no agent has the `android-cli` skill
- **THEN** neither the installation check nor `taxilane android` suggests running `android init`

### Requirement: Report the Android CLI in the installation check
For each registered project that declares the emulator provider, the installation check SHALL report the Android CLI after the Android SDK. It SHALL pass, naming its path and version, when installed; else report it as a missing optional tool, with how to install it, without a warning.

#### Scenario: Installed
- **WHEN** a project declares the emulator provider and `android --no-metrics --version` prints `1.1.16919734`
- **THEN** the check passes naming the path and version 1.1.16919734

#### Scenario: Version unreadable
- **WHEN** `android` is found but reading its version fails or times out
- **THEN** the check still passes, naming the path and saying the version couldn't be read

#### Scenario: Not installed
- **WHEN** a project declares the emulator provider and `android` isn't on the `PATH`
- **THEN** the check is reported as a missing optional tool, `taxilane doctor` doesn't count it as a warning or failure, and its exit code isn't affected

#### Scenario: Project without the emulator provider
- **WHEN** no registered project declares the emulator provider
- **THEN** the installation check reports nothing about the Android CLI

### Requirement: Warn about the Android skill in the installation check
When a registered project declares the emulator provider, the installation check SHALL look for the `android-cli` skill in the agents' user-level skills folders. It SHALL warn, naming each folder, that the skill manages emulators outside Taxilane's pool and that Taxilane's session rules take precedence. Otherwise it SHALL pass.

#### Scenario: Skill in two agents' folders
- **WHEN** the skill is in Claude Code's skills folder and in `~/.agents/skills`
- **THEN** the check warns naming both folders, and its fix says the session rules take precedence over it and that it can be removed with `android --no-metrics skills remove android-cli`

#### Scenario: Claude Code's folder moved
- **WHEN** `CLAUDE_CONFIG_DIR` is set and its `skills` folder has the skill
- **THEN** the check looks there instead of `~/.claude/skills` and warns naming that folder

#### Scenario: No skill
- **WHEN** no known skills folder has the skill
- **THEN** the check passes

#### Scenario: Only reads
- **WHEN** the check looks for the skill
- **THEN** it only reads folders and runs no `android` command

### Requirement: Android CLI in the desktop app's preferences
The desktop app's Tools preferences SHALL show the Android CLI: its path and version when installed, or that it isn't installed. They SHALL show the metrics switch in both cases, so the person can choose before installing it.

#### Scenario: Installed
- **WHEN** the person opens Tools preferences and `android` is installed
- **THEN** they see its path and version and the metrics switch off by default

#### Scenario: Not installed
- **WHEN** `android` isn't on the `PATH`
- **THEN** the preferences say it isn't installed and still show the metrics switch

### Requirement: The emulator pool keeps the SDK emulator
When the Android CLI is installed, the emulator provider SHALL still start, stop and list emulators with the SDK's `emulator` and `adb` as it does without it.

#### Scenario: Start with the CLI installed
- **WHEN** `android` is installed and an agent runs `taxilane emulator start`
- **THEN** the emulator is launched with the SDK's `emulator` on the worktree's reserved console port in read-only mode, and no `android` command runs
