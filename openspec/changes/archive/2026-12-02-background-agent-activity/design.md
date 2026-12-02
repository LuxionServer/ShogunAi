# Design

## Context

ShogunAi reads an agent's state from four sources: Claude Code's hooks (`AgentSessionStore`, written by `shogun hook agent-state`), Claude Code's session registry (`~/.claude/sessions/<pid>.json`, `ClaudeSession.state`), Herdr and Orca. `DetectRunningAgentsUseCase` merges them per worktree, after scanning processes (`ps -A -o pid=,comm=` and `lsof`) and attributing each `claude` pid to a worktree. The desktop app feeds the result to `worktreeActivity` (state groups), the agent indicator and `AgentNotificationWatch` → `AgentNotificationTracker`. While the app is closed, the `Stop` hook schedules a pending notification and a detached `shogun hook notify-pending` confirms it after the grace period with `PendingAgentNotifications`, reading the state through `ReadAgentActivityUseCase.stateOf`.

When Claude Code runs a command with `run_in_background`, its turn ends: every source reports done (or idle), although Claude Code wakes the agent when the process exits. The background command runs in a shell that is a direct child of the `claude` process, with this command line:

```
/bin/zsh -c source ~/.claude/shell-snapshots/snapshot-zsh-<id>.sh 2>/dev/null || true && … && eval '<command>' < /dev/null && pwd -P >| /tmp/claude-<id>-cwd
```

The shell running a foreground tool call has the same signature, but then the session is busy. Other direct children live for the whole session and aren't work: MCP servers (`java … maestro mcp`, `gradlew … hotMcpServer`) and `caffeinate`.

## Goals / Non-Goals

**Goals:**
- A Claude Code agent reported done or idle by any source, with live background shells, is shown as "in background" with its commands, groups with working agents, and doesn't notify until it really stops.
- The same rule in the app and in the command line's notification path.

**Non-Goals:**
- Other agents (Codex, Gemini…): no known signature for their background work.
- Protecting pooled resources (emulators, simulators, custom pools, physical devices) while a background shell runs.
- A time limit on background shells (see Decisions).

## Decisions

### A new `AgentState.BACKGROUND`, not a flag next to the state

Every consumer (indicator, state groups, tracker, notification preferences, status JSON) already switches on `AgentState`, and exhaustive `when`s make the compiler list every place that must decide what "in background" means. A separate flag would let a consumer silently keep treating the agent as done, which is the bug being fixed. `RunningAgent` gains `backgroundShells: List<BackgroundShell>` (each with a nullable `command`) to carry the commands for the tooltip and `shogun status --json`.

Urgency order (`DetectRunningAgentsUseCase.urgency` and the UI's `AgentPhase` order): blocked, done, working, background, idle; the UI's "running" (no state) stays between background and idle. Background is less urgent than working because a working agent is the one actively doing something right now.

### Detection: one extra `ps` through the command executor, only when a `claude` pid was found

A new `ClaudeBackgroundShells` (domain use case over `ShellCommandExecutor`) runs `ps -A -o ppid=,command=` and keeps the lines whose parent is one of the given `claude` pids and whose command contains `/.claude/shell-snapshots/snapshot-`. Parsing is a pure function tested with fixtures copied from real output (with generic paths). The command shown is the `eval` argument, up to the last ` < /dev/null`, without its surrounding quotes when it has them (Claude Code quotes most commands, `eval './gradlew test'`, but not all, `eval /path/script.sh`), with `'\''` turned back into `'`; when there's none, the shell still counts but has no command.

The existing scan uses `pid=,comm=` because `comm` is the executable path the agent names are matched against; mixing `comm` and `command` in one listing makes columns ambiguous (both can contain spaces), so a second listing is clearer. It runs only when the scan attributed at least one `claude` pid, so machines without Claude Code pay nothing. A failing listing yields no background shells and never fails detection: the agent then shows what the other sources say, as before.

Alternatives considered: reading Claude Code's task output files under `/tmp/claude-*/…/tasks/` (undocumented layout, no liveness), or `pgrep -P` per pid (one process per pid instead of one listing).

### Applied last, over every source

`ProcessScan` keeps the `claude` pids per worktree. After merging hooks, Herdr, Orca and the registry, `DetectRunningAgentsUseCase` turns each `claude` agent whose state is `DONE` or `IDLE` into `BACKGROUND` when any `claude` pid of that worktree has background shells, keeping its `stateSource`, `herdrPaneId` and focus so its runner and click-to-focus stay. This mirrors how `transcriptWrittenAfter` already overrides a stale done. With two Claude sessions in one worktree, one done and the other with a background shell, the worktree shows background: the per-worktree aggregation already picks one state for all of a worktree's Claude sessions, and the done one is not lost — it notifies once the background one stops.

The tooltip's source line for a background agent says the state comes from Claude Code's background processes, whatever source reported done. `shogun status --json` prints `"state": "background"` and a `background` array of commands, and `herdrState` stays Herdr's own word only when the state wasn't overridden (null otherwise).

### Notifications: background is not stopped, and it precedes a notification

`AgentNotificationTracker` arms the grace period when an agent known as `WORKING` **or `BACKGROUND`** becomes blocked or done. `BACKGROUND` isn't in `STOPPED_STATES`, so a turn that ends with a background shell doesn't arm it, and an agent found in background when the grace period ends is dropped like one that is working again. `NotificationPreferences.allows(BACKGROUND)` is false.

The command line path needs one more step: when the background command ends, Claude Code wakes the agent and its next `Stop` reports done, but `AgentNotificationHook.before` only schedules when the previous stored state was `WORKING`, and nothing guarantees a `UserPromptSubmit` in between. So when `PendingAgentNotifications` confirms a session as in background (its record's pid has background shells), it rewrites that record with state `background`, keeping `updatedAt`, only if the record is still the one it read. `shouldSchedule` then accepts `WORKING` or `BACKGROUND` as the previous state. Readers that don't scan processes treat a stored `background` as done: `ReadAgentActivityUseCase` (pools and the hook path) and the session states in `DetectRunningAgentsUseCase`, which re-apply background from live processes. A stored `background` also counts as a stopped state for the transcript check, so a transcript written later still means working.

### Resource pools: no protection from background shells

Pools keep their agent state from `ReadAgentActivityUseCase`, which never reports background (a stored `background` reads as done). Reasons:
- The user chose no time limit, so a dev server left in the background would hold an emulator, a simulator or a custom pool slot forever and starve other worktrees.
- Pool decisions run in short `shogun` processes and in the app's pool reads; adding a process listing to each would slow every acquisition for a case the lease already covers.
- The lease already protects a resource for the lease duration (20 minutes by default) after the last renewal, which covers most background builds and tests; an agent that resumes renews it again.

### Worktrees in use

`activeWorktrees` in the desktop app and the CLI (worktrees whose agent is working or blocked, which cleanups such as the DerivedData trim keep) also counts `BACKGROUND`: a background build may be using the files those cleanups delete.

### No time limit

Chosen by the user: a background shell counts for as long as it lives. A long-lived server keeps the agent "in background" and its "is done" notification waits until the server stops. The tooltip lists the command, so the user can tell a server from a build.

## Risks / Trade-offs

- [Claude Code changes its shell command line] → detection silently stops and agents show done as before; the signature lives in one parser with fixture tests to update.
- [Foreground shell seen during a race between `Stop` and the shell's exit] → the agent may show background for one refresh; it doesn't notify because the tracker confirms after 8 seconds.
- [Windows] → `ps` doesn't exist there; the listing fails and there's no background state, as with the existing scan.
- [A stored `background` marker left behind when the session ends] → `SessionEnd` removes the record; a dead pid makes it stale and it's pruned like any other.

## Migration Plan

None: the marker is a new value in the existing per-session file, and older ShogunAi versions skip a record whose state they don't recognise.
