# Proposal

## Why

ShogunAi keeps Orca's board in step (status, a `ShogunAi: ` summary comment and GitHub pull request or issue links), but only while the desktop app runs its periodic check, or when a worktree is opened in Orca or provisioned by Orca's `setup` script. Someone who works from Orca and Claude Code without ShogunAi's desktop app open sees stale cards: a worktree whose agent finished, whose branch was pushed or merged stays in the column it was put in when it was opened. This is the first slice of the roadmap's "Orca's board beyond what ShogunAi already keeps in step" item: syncing without the desktop app.

## What Changes

- **From Claude Code's hooks.** The `shogun hook agent-state` hook, already installed for UserPromptSubmit, Notification, Stop and SessionEnd, starts a sync of the session's worktree in the background after recording the session's state, when Orca is installed. The hook doesn't wait for it, so Claude Code isn't slowed down, and nothing new has to be installed.
- **From the command line.** A new `shogun orca sync [<target>]` syncs one worktree, or every worktree of the current project without a target, and says which worktrees it updated. It is what the hook starts, and covers other agents, scripts and a board that fell behind after a merge on GitHub.
- **Lookups stay rare across processes.** The 10-minute limit per worktree on `gh` lookups is remembered in `~/.shogunai/orca.json`, shared by the app and every command, instead of living in one process's memory.
- **Concurrent syncs don't lose each other's memory.** The board statuses and lookup times ShogunAi remembers are merged into `orca.json` under its file lock, so two syncs running at once (two sessions, or a session and the app) keep both records.
- Unchanged: the mapping from states to the four default columns, the comment rules, never replacing a link, never starting Orca and never touching a worktree Orca doesn't list.

Left for later, as roadmap bullets: custom board statuses (Orca's CLI doesn't list a board's configured statuses), and Linear and GitLab links (Orca 1.4.274 accepts `--linear-issue`, `--gitlab-issue` and `--gitlab-mr`, but ShogunAi has no source for them yet).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: a worktree's board status, comment and links are also synced from Claude Code's `agent-state` hook and from `shogun orca sync`, without the desktop app; the limit on `gh` lookups applies across the app and the command line.

## Impact

- `core`: `OrcaWorkspaceStore` remembers link lookup times next to the board statuses and merges both under its lock; `OrcaWorktreeSync` reads and records lookups through it and reports which worktrees it updated. A small port to start a `shogun` command in the background, which `HostNotificationSetup` already knows how to do.
- `cli`: new `orca sync` command (arguments, help, text), the `agent-state` hook starts it, and the existing single-worktree sync moves out of `ShogunCli.kt` into its own file (the file is at its length cap).
- `desktopApp`: only follows the new sync result and store signatures.
- `docs`: the Orca guide pages (English and Spanish) and the CLI reference; the roadmap item keeps its remaining parts.
