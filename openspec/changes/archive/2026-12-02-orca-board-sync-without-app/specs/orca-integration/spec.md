## ADDED Requirements

### Requirement: Sync Orca's board from Claude Code's hooks
After `shogun hook agent-state` records a Claude Code session's state, when the session runs in a non-main worktree of a repository and Orca is installed, ShogunAi SHALL sync that worktree's board status, comment and links in Orca in a separate process, and the hook SHALL return without waiting for it. A sync that fails SHALL NOT change the hook's output or exit code.

#### Scenario: The agent finishes its turn with the desktop app closed
- **WHEN** Orca is running, ShogunAi's desktop app isn't, and Claude Code's Stop hook fires in worktree TASK-123 after its agent pushed the branch
- **THEN** the hook exits right away and, shortly after, TASK-123's card in Orca shows the status, comment and pull request link for its new state

### Requirement: No sync from hooks where there's no card
`shogun hook agent-state` SHALL NOT start a sync for the main worktree, a multirepo folder, a directory outside a repository, or when Orca isn't installed.

#### Scenario: Orca isn't installed
- **WHEN** Claude Code's UserPromptSubmit hook fires in a worktree and Orca isn't installed
- **THEN** the hook records the session's state and starts no sync

#### Scenario: Main worktree
- **WHEN** Claude Code's Stop hook fires in a repository's main worktree
- **THEN** the hook starts no sync

### Requirement: Sync Orca's board from the command line
`shogun orca sync [<target>]` SHALL sync the board status, comment and links of the worktree the target names, or of every worktree of the current project without a target, by the same rules as the desktop app, without the desktop app running. When Orca isn't installed or isn't running, it SHALL NOT start Orca.

#### Scenario: Catching up after a merge on GitHub
- **WHEN** worktree TASK-123's pull request was merged on GitHub, Orca is running and its card shows `in-review`
- **THEN** `shogun orca sync TASK-123` moves the card to `completed`, prints `updated <path> in Orca` and exits with `0`

#### Scenario: Every worktree of the project
- **WHEN** `shogun orca sync` runs in a project with three worktrees, one of them already in step in Orca and one not listed by Orca
- **THEN** it updates only the remaining worktree and prints one line for it

### Requirement: What `shogun orca sync` reports
`shogun orca sync` SHALL print `updated <path> in Orca` for each worktree whose card it changed and a one-line warning on standard error for each one it couldn't update, and SHALL say on standard error when Orca isn't running. It SHALL exit with `1` when Orca isn't running or any update failed, and `0` otherwise. With `--json`, it SHALL print whether Orca is running, the worktrees updated and the failures.

#### Scenario: Orca not running
- **WHEN** `shogun orca sync` runs while Orca's desktop app isn't running
- **THEN** it doesn't start Orca, prints that Orca isn't running on standard error and exits with `1`

### Requirement: Concurrent syncs keep what each remembers
Syncs that run at the same time SHALL keep every board status and lookup time each of them remembers.

#### Scenario: Two sessions sync at once
- **WHEN** the hooks of two sessions in worktrees TASK-1 and TASK-2 sync at the same time and each writes a board status
- **THEN** ShogunAi remembers the status it wrote for both worktrees

## MODIFIED Requirements

### Requirement: Keep GitHub lookups rare
ShogunAi SHALL look up a worktree's pull request or issue with `gh` at most once every 10 minutes per worktree, counted across the desktop app and every command and hook, and each lookup SHALL have a time limit of 10 seconds per lookup, and SHALL NOT look up a link Orca already has. A failed lookup SHALL be treated as no link.

#### Scenario: Repeated checks
- **WHEN** the desktop app checks its projects every few seconds and a pushed worktree has no pull request
- **THEN** `gh` is asked about that worktree's branch at most once every 10 minutes

#### Scenario: Repeated hooks
- **WHEN** Claude Code's hooks sync a pushed worktree with no pull request on every prompt and every finished turn for an hour
- **THEN** `gh` is asked about that worktree's branch at most six times

### Requirement: When ShogunAi syncs a worktree to Orca
ShogunAi SHALL sync the worktrees Orca lists on the desktop app's periodic check while Orca is running, the worktree it opens with "Open in Orca" or `shogun open --orca`, the worktree `shogun hook orca setup` provisions, the worktree of a Claude Code session after each `shogun hook agent-state`, and the worktrees `shogun orca sync` names. Syncing SHALL NOT start Orca, change a repository's visibility in Orca or act on a worktree Orca doesn't list.

#### Scenario: Orca not running
- **WHEN** Orca is installed but its desktop app isn't running during the desktop app's periodic check
- **THEN** ShogunAi doesn't start Orca and doesn't sync anything

#### Scenario: Opening from the command line
- **WHEN** `shogun open TASK-123 --orca` opens a worktree in Orca
- **THEN** the worktree's status, comment and links are synced before the command ends

#### Scenario: A worktree created from Orca
- **WHEN** Orca runs `shogun hook orca setup` for a worktree it has just created
- **THEN** after provisioning, ShogunAi syncs that worktree's status and comment in Orca
