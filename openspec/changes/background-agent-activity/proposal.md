# Proposal

## Why

When Claude Code launches a command with `run_in_background` (a Gradle build, a test run), its turn ends: the `Stop` hook fires and Claude Code's session registry goes to `idle`. ShogunAi then shows the agent as done, files the worktree under "Waiting for you", and may send the "is done" notification, although Claude Code wakes the agent by itself when the process exits. The user is called to an agent that is still busy.

## What Changes

- Detect, for every Claude Code process ShogunAi already attributes to a worktree, its live background shells: direct child processes whose command line carries Claude Code's shell-snapshot signature (`…/.claude/shell-snapshots/snapshot-…`), read with one extra `ps` listing through the existing command executor. Other children (MCP servers, `caffeinate`) are ignored.
- Add a new agent state, "running in background", for a Claude agent reported as done or idle (by Claude Code's hooks or session registry, Herdr or Orca) that still has background shells. It overrides those sources the same way a transcript written after the last hook already turns a done agent back into working. The commands being run are kept with the agent, read from the shell's `eval '…'` argument.
- The agent indicator shows the new state with its own word ("in background" / "en segundo plano"), the info color, and the background commands in its tooltip.
- A worktree whose agent runs in background is under "Agent working", not "Waiting for you", and counts as an agent working in "Nothing needs you".
- Running in background is not a stopped state: it doesn't notify, and an agent that goes from working or running in background to done or blocked notifies with the usual grace period. This applies to the desktop app and to the command line's notification hook while the app is closed.
- Worktrees whose agent runs in background count as in use for the cleanups that protect active worktrees (`activeWorktrees` in the app and the CLI).
- No time limit: a background shell that never ends (a dev server, `hotRun`, `docker compose up`) keeps the agent in background for as long as it lives (decision of the user).
- Resource pools get no extra protection from background shells: they keep reading the hooks' state, and the lease duration remains the only protection once the turn ends.
- `shogun status --json` reports the new state as `background` with its commands.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `agent-indicator`: a sixth state word, "in background", its color, its place in the urgency order, and the commands in the tooltip.
- `agent-notifications`: running in background doesn't notify, and the end of a background run (to done or blocked) notifies like the end of a turn, from the app and from the command line.
- `worktree-views`: an agent running in background puts the worktree under "Agent working" and counts in "Nothing needs you".

## Impact

- `core`: `AgentState` gains `BACKGROUND`; `RunningAgent` gains the background commands; a new background-shell reader (parsing `ps` output) used by `DetectRunningAgentsUseCase` and by `PendingAgentNotifications`; `AgentNotificationTracker` treats `BACKGROUND` like `WORKING` as the state that precedes a notification; `worktreeActivity` and the notification texts handle the new state.
- `cli`: the notification hook wires the background-shell reader; `activeWorktrees` and `StatusJson` handle the new state.
- `desktopApp`: `AgentPhase`, the indicator model and tooltip, the "agents working" count, `activeWorktrees`, and English and Spanish texts.
- Docs: the architecture page that describes agent detection, in English and Spanish, if it covers agent states.
