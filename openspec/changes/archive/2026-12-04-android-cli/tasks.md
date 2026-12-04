# Tasks

## 1. Detection and metrics setting (core)

- [x] 1.1 Confirm from read-only sources (`javap` on `SkillsCLI`/`SkillsInstallLocation`, `--help`) the skill folder name `android-cli`, the user-level skills folders, and the install page URL for the "not found" fix; record any difference in design.md. Verify: design.md matches what was found, and no `android` write command was run
- [x] 1.2 Add the `AndroidCli` port (`location`, `version`) and `CliAndroidCli` running only `[path, "--no-metrics", "--version"]` with the listing timeout, plus `FakeAndroidCli`. Verify: unit tests cover found, not on the `PATH`, a version printed, a failed run and a timeout, and assert the exact argv
- [x] 1.3 Add `androidCliMetrics` (default `false`) to `settings.json` and an Android CLI preference repository that reads and writes it under the machine file lock. Verify: tests for the default when missing, round trip, and unknown fields kept
- [x] 1.4 Add the skill locator over the user-level skills folders, honouring `CLAUDE_CONFIG_DIR`. Verify: tests with a fake `FileManager` for no skill, the skill in two folders, and `CLAUDE_CONFIG_DIR` replacing `~/.claude`

## 2. Guide rule

- [x] 2.1 Add `WorkflowCondition.ANDROID_CLI` and the `androidCliInstalled`/`androidCliMetrics` context fields, the rule in the `resources` topic and the session-start context, and its text in `AndroidCliRuleText.kt`. Verify: `WorkflowRulesTest` covers the rule applicable with the emulator provider and the CLI, listed with its condition when the CLI is missing, absent without the emulator provider, with and without the `--no-metrics` sentence, the precedence over the skill, and no text that suggests `android init`
- [x] 2.2 Fill the context from `location()` and the metrics setting in `shogun guide` and `shogun hook session-start`, without running `android`. Verify: `GuideCommandsTest` and the session-start tests with `FakeAndroidCli` assert the rule's presence and that `version` is never called
- [x] 2.3 Document the rule in `docs/guide/providers.md` (emulator section) and `docs/agents.md`, with their Spanish pages. Verify: `mkdocs build --strict` passes

## 3. Installation check

- [x] 3.1 Add `ProviderToolId.ANDROID_CLI` as an optional provider tool reported after the Android SDK for projects that declare the emulator provider: passed with path and version, passed with an unreadable version, and not found without a warning. Verify: `CheckProviderToolsUseCaseTest` covers each state and the exit code of `shogun doctor` with the tool missing
- [x] 3.2 Add the machine-level Android skill check, reported only when a registered project declares the emulator provider, warning with the folders and a fix that never suggests `android init`. Verify: tests for no project with the provider, no skill, and the skill in two folders, plus `InstallationReportText` and `--json` output tests
- [x] 3.3 Show both checks in the desktop app's "Check Installation…" window with English and Spanish texts. Verify: the window's state tests cover the new findings and `./gradlew :desktopApp:test` passes
- [x] 3.4 Document both checks in `docs/guide/installation.md` and its Spanish page. Verify: `mkdocs build --strict` passes

## 4. `shogun android` command

- [x] 4.1 Move a self-contained block out of `ShogunCli.kt` into its own file so the wiring and dispatch fit under its cap (3363), without raising it. Verify: the architecture tests pass and no behaviour test changes
- [x] 4.2 Add `shogun android [--json]` and `shogun android metrics on|off [--json]` in `AndroidCliCommands.kt`, with the help entry in `CliHelp.kt`, texts and JSON. Verify: CLI tests cover installed, not installed (exit 0), skill folders, JSON shape, turning metrics on and off, and an invalid argument's usage error; an e2e test runs `shogun android --json` against a stand-in `android` placed first on the `PATH`, checking it gets `--no-metrics --version`, and turns metrics on and off
- [x] 4.3 Document the command in `docs/guide/cli.md` and its Spanish page. Verify: `mkdocs build --strict` passes

## 5. Desktop app preferences

- [x] 5.1 Add the Android CLI row (path and version or not installed, version read off the UI thread) and the metrics switch to Tools preferences, with English and Spanish texts. Verify: view-model tests for installed, not installed and toggling the switch persisting the setting, and a check of the window in the headless app (`shogun headless start`)
- [x] 5.2 Document the preference in `docs/guide/desktop-app.md` and its Spanish page. Verify: `mkdocs build --strict` passes

## 6. Integration

- [x] 6.1 Run `./gradlew test koverVerify` and fix any missed line or branch with tests. Verify: the command passes with `core` and `cli` at 100% lines
- [x] 6.2 Check end to end on this Mac, with read-only commands only: `shogun doctor` reports the Android CLI and the skill state, `shogun android` shows path and version, and `shogun guide resources` in a repository with the emulator provider shows the rule. Verify: outputs match the spec scenarios, and `~/.android/cli/analytics/metrics/spool/` gains no file from ShogunAi's calls

## Workflow follow-up

- Archive the change with `/opsx:archive` once validated, in this branch and before opening the pull request.
- Update `docs/roadmap.md` and `docs/roadmap.es.md` if the change affects them.
- Open the pull request against `develop`, assigned to CiroFeliu.
