# Proposal

## Why

Google ships an official Android command-line tool, `android`, installed with Homebrew's `android-cli` cask or Google's install script. It builds, installs and runs apps, captures the screen and the layout tree, sends input and renders Compose previews. Agents pick it up fast, and its `android-cli` agent skill tells them to manage emulators with `android emulator` and to find serials with `adb devices`. In a repository with ShogunAi's emulator provider that clashes with the pool: `android emulator start` launches an emulator outside it, and with several worktrees online, a device picked from `adb devices` can belong to another worktree. When `android` is installed, ShogunAi should work with it instead of competing with it. It also has to keep the two side effects the tool brings in check: usage metrics sent to Google by default, and `android init`, which writes its skill into every agent's folder on the machine.

## What Changes

- The guide's `resources` topic and the `SessionStart` context get a rule for repositories that declare the emulator provider, shown when `android` is on the `PATH`. It tells agents never to start or stop emulators with `android emulator start|stop`, to start the worktree's emulator with `shogun emulator start`, and to pass `--device "$ANDROID_SERIAL"` to `android run`, `install`, `layout`, `screen` and `input`, since `android` doesn't read `ANDROID_SERIAL`. It also tells them to pass `--no-metrics` to every `android` command unless the person turned metrics on, that ShogunAi's rules take precedence over the `android-cli` skill for emulators and devices, and not to run `android init` or `android skills add` unless the person asks.
- A machine setting, `androidCliMetrics`, off by default, decides whether agents are told to pass `--no-metrics`. Every `android` command ShogunAi itself runs passes `--no-metrics`, whatever the setting says.
- A new `shogun android [--json]` command shows whether `android` is installed, where and in which version, the metrics setting, and where the `android-cli` skill is installed. `shogun android metrics on|off` changes the setting.
- `shogun doctor` and the desktop app's installation check report `android` as an optional tool of projects that declare the emulator provider: found with its path and version, or not found without a warning. They warn when the `android-cli` skill is installed in an agent's skills folder.
- The desktop app's Tools preferences show the Android CLI with its path and version, and a switch for the metrics setting.
- ShogunAi never runs `android init` and never suggests it.
- The emulator provider keeps launching emulators with the SDK's `emulator` on a reserved console port in read-only mode, and keeps stopping them with `adb emu kill`. `android emulator start` takes neither a port nor read-only mode, and the pool needs both. The reason is recorded in the design.

## Capabilities

### New Capabilities

- `android-cli-integration`: how ShogunAi detects Google's `android` CLI, keeps its metrics off unless the person turns them on, tells agents to use it alongside the emulator pool, reports it and its agent skill in the installation check, and never runs `android init`.

### Modified Capabilities

None. The guide rule, the installation check entries and the preferences come from requirements of the new capability. The existing `agent-workflow-guide`, `installation-check` and `emulator-provider` requirements stay as they are.

## Impact

- `core`: a port to find and query the `android` CLI (`AndroidCli`, with a local implementation that only runs `android --no-metrics --version`), the skill locator, a new workflow condition and rule in `WorkflowRules`, a new provider tool and machine check in the installation check, and the `androidCliMetrics` field in `settings.json`.
- `cli`: the `shogun android` command with its help, JSON and texts, and the session-start context.
- `desktopApp`: the Android CLI row and metrics switch in Tools preferences, and English and Spanish texts.
- `docs`: the providers guide (emulator section), the agents page and the installation check page, in English and Spanish, and the roadmap.
- No new dependency. Tests use a `FakeAndroidCli` and fixtures copied from `android --help` output. No test or check runs the real tool's write commands.
