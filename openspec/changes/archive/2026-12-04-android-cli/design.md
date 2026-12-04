# Design

## Context

Google's `android` CLI (checked with version 1.1.16919734, Homebrew cask `android-cli`, binary `/opt/homebrew/bin/android`) is a native launcher. On first run it unpacks a bundled Java runtime and `main.jar` under `~/.android/cli/bundles/` and `~/.android/bin/android-cli`. It also writes `~/.android/cli/skills`, `analytics/`, `tos_displayed` and `last_update_check`. Its commands that matter here:

- `emulator start <avd> [--cold] [--headless]` waits until the emulator is ready. It takes no console port and no read-only mode. `emulator stop [<name|serial>]` and `emulator list [--long]` are the other emulator commands.
- `run`, `install`, `layout` and `input` take `--device=<serial>`. `screen capture` and `screen resolve` work on the connected device. The bundled skill says `layout` and `screen` auto-select the device when only one is connected, and need `--device` otherwise.
- The CLI reads `ANDROID_HOME` and `ANDROID_SDK_ROOT`, but no class in `main.jar` references `ANDROID_SERIAL`. With several worktrees' emulators online, an `android` command without `--device` can't tell which one is the worktree's.
- `--no-metrics` is a global option, and the only way to turn metrics off: there is no `ANDROID_CLI_*` variable or persistent setting for it, and the first-run notice names only the flag. A run of `android --no-metrics --version` added no file to `~/.android/cli/analytics/metrics/spool/`.
- `android init` installs the `android-cli` skill, a single `SKILL.md` of about 680 lines downloaded from Google, into the skills folder of every agent it detects. A detected agent is one whose folder exists; `SkillsInstallLocation` lists about 60 of them, such as `.claude/skills/` (honouring `CLAUDE_CONFIG_DIR`), `.agents/skills/`, `.config/agents/skills/`, `.codex/skills/`, `.gemini/skills/`, `.copilot/skills/`, `.cursor/skills/` and `.factory/skills/`. `init` has no `--agent` option. `android skills add|remove <skill> [--agent a,b] [--project <path>]` is the controlled alternative.
- The skill's "Managing emulators" section says to manage AVDs with `android emulator`, and its device section says to list serials with `adb devices`. Both clash with the pool.

All of this was learnt from `--help` output, the cask's files and `javap` on `main.jar`. No write command of the real tool was run (repository rule "Testing integrations with real tools").

## Goals / Non-Goals

**Goals:**

- Agents in a repository with the emulator provider use `android` on their worktree's own emulator and never start one outside the pool.
- Metrics stay off unless the person turns them on: in ShogunAi's own calls always, and in the agents' calls through the guide rule.
- The person can see from `shogun doctor`, `shogun android` and the desktop app that `android` is there and whether its skill is installed.

**Non-Goals:**

- Backing the emulator pool with `android emulator start|stop|list`.
- Installing, updating or removing the `android-cli` skill, or running `android init`.
- Wrapping `android` commands so they pass `--device` or `--no-metrics` by themselves (a `shogun android run` proxy). Agents already call `android` directly; a proxy would duplicate its option set and fall behind its releases.
- Rules about `android` in repositories without the emulator provider. Without a pool there is nothing to clash with.

## Decisions

### The pool keeps the SDK's `emulator` and `adb`

The pool's guarantees depend on launching with `-port <reserved>` (the serial is `emulator-<port>`, so it is known before boot and delivered as `ANDROID_SERIAL`). They also depend on `-read-only`, so the same AVD runs once per worktree. `android emulator start` offers neither, so using it would mean discovering the serial after boot and giving up parallel instances of one AVD. Using `android emulator stop <serial>` and `list` alone would add a JVM start of a 170 MB jar to each call for no behavioural gain. Alternative rejected: use `android emulator start --headless` when the pool has one slot; it breaks as soon as a second worktree needs an emulator.

### A port for the CLI, used only to read the version

`AndroidCli` (domain port, in `EnginePorts`): `location(): String?` returns the path found on the tool `PATH` through the existing `findExecutable` (which already tries `android.exe` and the other `PATHEXT` names on Windows). `version(location): String?` runs `[location, "--no-metrics", "--version"]` with `CommandTimeouts.LISTING` and gives `null` when the run fails, times out or prints no version. `CliAndroidCli` is the only implementation; tests use `FakeAndroidCli`. Detection for the guide and the session-start hook uses only `location()`, which starts no process, so the hook doesn't slow down. The `--no-metrics` argument lives in one constant used by the only command line ShogunAi builds, so no call can leave it out.

### Metrics setting in `settings.json`

New field `androidCliMetrics: Boolean = false` in `JsonSettingsFile.Settings`. No new class, so the core branch coverage maximum doesn't change. A small `AndroidCliPreferenceRepository` port (in `EnginePorts`, implemented by `JsonAndroidCliPreferenceRepository`, like `JsonNotificationPreferenceRepository`) reads and writes it under the machine file lock, keeping unknown fields as `machine-data-files` requires. No schema version bump: a missing field reads as `false`.

### Guide rule

A new `WorkflowCondition.ANDROID_CLI` holds when the repository declares the emulator provider and `androidCliInstalled` is true in `WorkflowContext`. A new field `androidCliMetrics` chooses whether the text includes the `--no-metrics` sentence. The rule goes in the `resources` topic and in the session-start context, since an agent may call `android` before any ShogunAi command warns it. Its text is built in its own file (`AndroidCliRuleText.kt`), so `WorkflowRules.kt` (322 of 400 lines) only gains the rule's entry. Draft text:

> Google's `android` CLI is installed. Start the worktree's emulator with `shogun emulator start` and pass `--device "$ANDROID_SERIAL"` to `android run`, `android install`, `android layout`, `android screen` and `android input`: `android` doesn't read `ANDROID_SERIAL` and other worktrees' emulators are online too. Never start or stop emulators with `android emulator start` or `android emulator stop`, which run outside ShogunAi's pool. Pass `--no-metrics` to every `android` command. For emulators and devices these rules take precedence over the `android-cli` skill. Don't run `android init` or `android skills add` unless the person asks.

The rule doesn't depend on Flutter: a Flutter repository with the emulator provider gets both rules.

### Installation check

- Provider tool: new `ProviderToolId.ANDROID_CLI`, added in `CheckProviderToolsUseCase` right after `ANDROID_SDK` when the emulator provider is declared. It is optional: when it isn't found its state is the existing "not found" of optional tools, not `WARNING`. This is the first optional provider tool, so the model needs a flag per tool id (`optional`). An unreadable version keeps it passed. The "not found" fix links Google's page `https://developer.android.com/tools/agents/android-cli`, verified to exist, on every system. Google offers several ways to install it (Homebrew, install scripts, apt, winget), so the fix names none of them.
- Skill check: a machine-level check, reported once after the per-project checks, only when some registered project declares the emulator provider. It looks for `<folder>/android-cli/SKILL.md` in a fixed list of user-level folders taken from `SkillsInstallLocation`: `$CLAUDE_CONFIG_DIR/skills` or `~/.claude/skills`, `~/.agents/skills`, `~/.config/agents/skills`, `~/.codex/skills`, `~/.gemini/skills`, `~/.gemini/config/skills`, `~/.gemini/antigravity/skills`, `~/.gemini/antigravity-cli/skills`, `~/.copilot/skills`, `~/.cursor/skills`, `~/.factory/skills`, `~/.windsurf/skills`, `~/.junie/skills`, `~/.kiro/skills`, `~/.config/opencode/skills` and `~/.android-studio/skills`. Project-level skill folders aren't searched. `init` only writes user-level folders, and `skills add --project` is a deliberate choice of the person. The skill's folder is `android-cli`: `SkillsCLI` resolves the agent's global path, then the name of the folder holding the skill's `SKILL.md`, and `SkillsCLI.ANDROID_CLI_SKILL` is `"android-cli"` (checked with `javap`).
- The fix of the warning never suggests `android init`. It says the session rules take precedence and names `android --no-metrics skills remove android-cli` for those who want it gone.

### `shogun android` command

`shogun android [--json]` and `shogun android metrics on|off [--json]`, in a new `AndroidCliCommands.kt` with its own texts and JSON file, plus a dispatch line in `ShogunCli.kt` and the help entry in `CliHelp.kt` (357 of 400 lines). `ShogunCli.kt` is the CLI's composition root and had 3357 lines against a cap of 3363. The dispatch line, the guide context fields and the doctor wiring didn't fit in six lines. So this change moves the file's four top-level helpers out of it: `unresolvedReason` to `UnresolvedReasonText.kt`, and `absolutePath`, `claudeAncestorPid` and `addJvmShutdownHook` to `CliProcesses.kt`. The cap is never raised. The command, its parser, its texts and its JSON live in `AndroidCliCommands.kt`, which `ShogunCli.kt` reaches with one dispatch line, as it does for `SimulatorStorageCommands`.

### Desktop app

`ToolsPreferences` gets an `AndroidCliPreferences` state (in its own file), refreshed with the other tools when the preferences open, which reads the location and version off the UI thread and saves the metrics switch through the preference repository. The Tools section shows it with `AndroidCliChoice` (`AndroidCliViews.kt`): the CLI's version and path, or "Not installed", and a "Send its usage metrics to Google" checkbox with a hint, shown in both cases. Texts go in the English and Spanish i18n tables. Wiring it pushed `AppContainer.kt` four lines over its cap (1076), so `GradleUseCases`, `MavenUseCases` and `ComposeUseCases` move from its end to `BuildToolUseCases.kt`; the cap isn't raised. The installation check window shows the new checks through the existing English and Spanish installation texts.

## Risks / Trade-offs

- [The skill folder name or locations change in a later CLI release] → The list is data in one file. A missed folder only means a missing warning, never a wrong action.
- [`android` adds a way to pass a port or read-only mode] → Revisit backing the pool with it then; the port keeps the change local to the SDK adapter.
- [Agents ignore the rule and run `android emulator start`] → The rule is in the session context from the first turn. An emulator started that way is outside the pool, as with `flutter emulators --launch` today.
- [An agent omits `--no-metrics`] → ShogunAi can't enforce flags on commands it doesn't run. The rule is the only lever for agents' calls, and Google's CLI offers no persistent switch.
- [Reading the version starts a JVM, about a second] → It runs only in `shogun doctor`, `shogun android` and the preferences, never in hooks or the guide.

## Open Questions

None. The decisions above were confirmed by the person: SDK pool kept, warning about the installed skill, metrics off through the rule plus a setting, and detection in doctor, the guide and the desktop app.
