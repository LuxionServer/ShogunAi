# Proposal

## Why

Herdr panes and their shells live for days. When the volume holding the worktrees is unmounted and mounted again (an external disk, a USB reconnect, a long sleep), or a worktree folder is deleted and recreated at the same path, every shell that had its current directory there keeps a reference to the old folder: `$PWD` still shows the worktree path and the folder exists, but the shell's real current directory is gone. `shogun open --herdr` reuses the worktree's idle pane and types the agent command into that shell, Claude Code refuses to start ("The current directory no longer exists"), and the open fails ten seconds later with a timeout that doesn't say why.

## What Changes

- Every agent launch command ShogunAi types into a Herdr pane changes into the folder first: `cd -- '<folder>' && <agent command>` (POSIX shells), or `Set-Location -LiteralPath '<folder>' -ErrorAction Stop; <agent command>` on Windows. A `cd` to an absolute path resolves it again, so a stale shell recovers. This covers worktrees, multirepo groups and the multirepo agent, from the command line and the desktop app.
- Before reusing a workspace's idle pane, ShogunAi reads `herdr pane process-info` for it. When Herdr lists the pane's shell without a current directory (its folder no longer exists) or in a folder other than the worktree, ShogunAi adds a fresh pane in the worktree, closes the stale one and starts the agent in the new pane.
- When the agent still doesn't start in time, ShogunAi reads the pane's recent output (`herdr pane read`); if it contains "current directory no longer exists", the error says the pane's shell lost its folder and suggests running `cd` to it, in the command line and in the desktop app (English and Spanish).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: the agent launch command changes into the folder first; an idle pane whose shell lost its folder is replaced instead of reused (so reusing a workspace may now close that one pane); the agent-not-started error explains a lost folder.

## Impact

- `core`: `HerdrPaneProcesses` gains the shell's directory, `HerdrClient` gains `readPane`, `CliHerdrClient` parses `foreground_processes[].cwd` and reads pane output, `HerdrAgentLauncher` builds the `cd` prefix, chooses between reusing, replacing and splitting, and adds the lost-folder hint; `OpenWorktreeInHerdrUseCase` and `OpenMultirepoAgentInHerdrUseCase` close the replaced pane; `FakeHerdrClient`.
- `cli`: the end-to-end fake `herdr` reads the agent after the `cd` prefix.
- `desktopApp`: English and Spanish texts and technical details of the agent-not-started error.
- No roadmap entry is affected.
