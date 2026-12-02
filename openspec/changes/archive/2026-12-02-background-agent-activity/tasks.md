# Tasks

## 1. Domain model

- [x] 1.1 Add `AgentState.BACKGROUND`, `BackgroundShell(command: String?)` and `RunningAgent.backgroundShells`; handle the new state in every exhaustive `when` (`NotificationPreferences.allows` returns false). Verify: `./gradlew :core:compileKotlin` with no warnings and a unit test for `allows(BACKGROUND)`.
- [x] 1.2 Store and read the `background` state in `FileAgentSessionStore` (round-trip test).

## 2. Background shell detection

- [x] 2.1 Parse `ps -A -o ppid=,command=` output into background shells per `claude` pid: shell-snapshot signature only, command from the `eval` argument, quoted or not, with `'\''` unescaped, no command when unreadable. Verify with fixture tests (generic paths) covering MCP servers, `caffeinate`, other parents, quotes and a missing `eval`.
- [x] 2.2 Add `ClaudeBackgroundShells` over `ShellCommandExecutor` (argv), returning no shells for an empty pid set (without running `ps`) or a failing listing. Verify with a fake executor.
- [x] 2.3 In `DetectRunningAgentsUseCase`, keep the `claude` pids per worktree and turn a `claude` agent reported `DONE` or `IDLE` by any source into `BACKGROUND` with its shells, keeping its source, Herdr pane and focus; treat a stored `background` hook state as done; place `BACKGROUND` between working and idle in `urgency`. Verify with tests for hooks, registry, Herdr and Orca sources, working agents untouched, other agents untouched and a failing listing.
- [x] 2.4 Keep the file under the length cap (move code out to a new file if needed). Verify: architecture tests pass.

## 3. Notifications

- [x] 3.1 `AgentNotificationTracker` arms the grace period from `WORKING` or `BACKGROUND`, never notifies for `BACKGROUND`, and drops a pending agent found in background. Verify with tracker tests for working→background, background→done, background→blocked and done→background during grace.
- [x] 3.2 `ReadAgentActivityUseCase` reads a stored `background` as done (transcript check included). Verify with unit tests.
- [x] 3.3 `PendingAgentNotifications` takes the background shell reader, confirms a session with background shells as `BACKGROUND` (no notification) and rewrites its record to `background` only when unchanged; `shouldSchedule` accepts `WORKING` or `BACKGROUND` as previous. Wire it in the CLI's `AgentNotificationHook`. Verify with use case tests and a CLI hook test with a stored `background` previous state.

## 4. Command line

- [x] 4.1 `shogun status --json`: `"state": "background"`, a `background` array of commands, `herdrState` null when overridden. Verify with `StatusJson` tests.
- [x] 4.2 `activeWorktrees` in the CLI counts `BACKGROUND`. Verify with a CLI test.

## 5. Desktop app

- [x] 5.1 `AgentPhase.BACKGROUND` (info color) between working and running, mapped from `AgentState.BACKGROUND`; English "in background" and Spanish "en segundo plano". Verify with indicator model and strings tests.
- [x] 5.2 Tooltip lists the background commands under the agent, shortened to 80 characters, and the source line says the state comes from Claude Code's background processes (English and Spanish). Verify with indicator model tests.
- [x] 5.3 Worktree with an agent in background is under "Agent working" (`worktreeActivity`) and counts in "Nothing needs you"; `activeWorktrees` in `AppContainer` counts `BACKGROUND`. Verify with grouping and board tests.

## 6. Docs and verification

- [x] 6.1 Update `docs/architecture/domain.md` and `domain.es.md` (agent states, background shells) and any page describing agent detection. Verify: `mkdocs build --strict` passes.
- [x] 6.2 Run `./gradlew test koverVerify`; raise any floor that passes a whole percentage. Verify: build passes.
- [x] 6.3 Validate in the real app with `shogun headless start`: a Claude session in this worktree with a background `sleep` shows "in background" with its command and sits under "Agent working", then returns to done when it ends.

## Workflow follow-up

- Archive the change (`/opsx:archive`) and update the roadmap if it applies, before opening the pull request.
- Open the pull request against `develop`, assigned to CiroFeliu.
