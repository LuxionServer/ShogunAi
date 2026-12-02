# Design

## Context

`OrcaWorktreeSync` (archived `orca-worktree-sync`) writes a worktree's board status, `ShogunAi: ` comment and GitHub links with one `orca worktree set` per worktree, from what `orca worktree ps --json` already returns. Its callers are the desktop app's periodic check (every worktree, `prune = true`), `shogun open --orca` and `shogun hook orca setup` (one worktree each, through `ShogunCli.syncWithOrca`). The last status written per worktree lives in `~/.shogunai/orca.json` (`JsonOrcaWorkspaceStore.boardStatuses`), so a card moved by hand stays; the 10-minute limit on `gh` lookups lives in the use case's memory, so the CLI, which makes one sync per run, looks up every time.

Without the desktop app open, nothing moves the cards once a worktree is open. Claude Code's `shogun hook agent-state` already runs on UserPromptSubmit, Notification, Stop and SessionEnd in every session ShogunAi's hooks are installed for, and records the session's state that the worktree's `Activity` is computed from. The notifications change added `NotificationSetup.startInBackground(arguments)` (`HostNotificationSetup`), which starts the running `shogun` (same Java, class path and main class) detached with its output discarded, so a hook can hand work to another process and return.

What Orca 1.4.274 offers, read from `orca worktree set --help` and `orca agent-context` (read-only):
- `set` now also takes `--linear-issue`, `--gitlab-issue`, `--gitlab-mr` (number or URL, `null` clears), and `--comment ""` clears the comment.
- Board status ids: "defaults: todo, in-progress, in-review, completed; custom statuses use their configured id". No command lists a board's configured statuses; the only way to learn them is the `UNKNOWN_WORKSPACE_STATUS` warning of a write with an unknown id.

`ShogunCli.kt` is 5 lines below its length cap (3363).

## Goals / Non-Goals

**Goals:**
- Cards follow the worktree's state while Claude Code works in it, with the desktop app closed, without slowing Claude Code down.
- A command to sync on demand (other agents, scripts, a merge done on GitHub).
- `gh` lookups stay at most one per worktree every 10 minutes across every process.

**Non-Goals:**
- Custom board statuses: Orca's CLI can't list them, and mapping states to them needs a setting of its own. Roadmap bullet.
- Linear and GitLab links: Orca accepts them now, but ShogunAi has no source (no `glab`, no Linear integration; guessing a Linear key from a branch name would link wrong issues). Roadmap bullet.
- Hooks for other agents (Codex, Gemini): they don't run `agent-state`; `shogun orca sync` covers them by hand or from their own hooks.
- Removing the comment when a worktree leaves ShogunAi's states: unchanged.

## Decisions

### The hook starts `shogun orca sync <worktree>` in the background
After `hook agent-state` records the state, when the session runs in a worktree of a repository (not a multirepo folder), the worktree isn't the main one, and Orca is installed (`OrcaClient.isInstalled()`, a lookup on the `PATH`, no process), it starts `shogun orca sync <worktree path>` in the background and returns. Every event syncs, SessionEnd included, since the agent leaving changes the state.

The background launcher is a new port `BackgroundCommandLauncher { fun start(arguments: List<String>) }` in `domain/io`; `NotificationSetup` extends it, so `HostNotificationSetup.startInBackground` becomes its `start` and both features share one implementation. The CLI gets it as `notificationSetup` already is (`null` in tests unless a fake is given).

*Alternatives:* sync inside the hook (rejected: `orca worktree ps`, Git reads and up to 10 s of `gh` on every prompt would slow Claude Code); Claude Code's `async` hook option (rejected: it changes how `shogun hooks install` writes and compares every installed hook, and older Claude Code versions ignore it); a new hook entry (rejected: everyone would have to reinstall hooks).

Two syncs can run at once (two sessions, or a hook and the app). Each write is idempotent; what has to survive concurrency is the store, see below.

### `shogun orca sync [<target>]`
A new top-level `orca` command with one action, `sync`, room for more Orca actions later. With a target (same resolution as `base`: a path, branch or id among the project's worktrees), it syncs that worktree; without one, every non-prunable worktree of the project at the current directory. It reads agents with `detectRunningAgents` (which reads `orca worktree ps` through `OrcaWorktreeReader`, never starting Orca) and statuses as `shogun status` does, then calls `OrcaWorktreeSync` with `prune = false`.

Output:
- Orca not installed or not running: `shogun: Orca isn't running, so its board wasn't updated` on standard error, exit `1`.
- Otherwise one line per worktree updated, `updated <path> in Orca`, nothing for ones already in step or not listed, and `shogun: couldn't update <path> in Orca: <reason>` per failure; exit `1` if any failed, else `0`.
- `--json`: `{"orcaRunning": bool, "updated": [paths], "failures": [{"path", "message"}]}`.

To report what changed, `sync` returns `OrcaSyncResult(updated: List<String>, failures: List<OrcaSyncFailure>)` instead of the failures alone; the app ignores `updated`, `open --orca` and `hook orca setup` keep printing only failures.

The single-worktree sync used by `open --orca` and `hook orca setup` moves out of `ShogunCli.kt` into `OrcaBoardCommands.kt` (the `orca sync` command, the hook's background start and the shared sync), leaving dispatch lines in `ShogunCli.kt`, which must stay under its cap.

### Lookup times remembered in `orca.json`
`OrcaWorktreeSync` drops its in-memory `lookedUpAt` map and keeps the 10-minute limit with times read from and recorded in the store. Two syncs at once would otherwise both ask `gh`, and each new background process would always ask.

### One merged record per sync
`OrcaWorkspaceStore`'s `boardStatuses()`/`rememberBoardStatuses(map)` are replaced by:
```
data class OrcaBoardMemory(val statuses: Map<String, String> = emptyMap(), val lookups: Map<String, Long> = emptyMap())
fun boardMemory(): OrcaBoardMemory
fun rememberBoard(changes: OrcaBoardMemory, keepOnly: Set<String>? = null)
```
`rememberBoard` merges `changes` into what the file holds under `LocalFileLock`, then, when `keepOnly` is given (the app's full sync), drops paths not in it; it writes only when the result differs. A sync records only the entries it changed, so concurrent syncs of different worktrees keep each other's. `orca.json` gains `boardLookups`; existing files read without it. `OrcaBoardMemory` isn't `@Serializable` (the store's own `Store` class is), so the coverage maximum is unchanged.

### No change to what is written
The status mapping, the comment rules, never replacing a link, and the main worktree, folder workspaces and unlisted worktrees being left alone are as before.

## Risks / Trade-offs

- [A JVM starts per hook event while Orca is installed] → It's detached and discarded, and does nothing beyond one `orca status` when Orca isn't running. Not started for the main worktree, outside repositories or when Orca isn't installed.
- [Two background syncs of the same worktree race on `orca worktree set`] → Both compute the same update from the same state; the later one finds nothing to send or sends the same values.
- [A card moved by hand moves back on the next prompt] → Only when the worktree's state maps to a different column than ShogunAi last wrote, as with the app.
- [A merge on GitHub with no session running] → The card moves on the next sync: the app, the next session's hook, or `shogun orca sync`.

## Migration Plan

Additive. Existing `orca.json` files read as before. Nothing to reinstall: the hook already installed gains the sync. Rollback is reverting the change.

## Open Questions

None.
