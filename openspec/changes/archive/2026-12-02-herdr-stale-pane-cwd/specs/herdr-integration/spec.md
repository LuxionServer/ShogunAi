# Spec Delta

## ADDED Requirements

### Requirement: Change into the folder before starting the agent
Every agent launch command ShogunAi types into a Herdr pane SHALL first change into the folder the agent is opened for, by its absolute path, quoted for the pane's shell, and SHALL run the agent only if that succeeds: `cd -- '<folder>' && <command>` on macOS and Linux, and `Set-Location -LiteralPath '<folder>' -ErrorAction Stop; <command>` on Windows. This SHALL apply to worktrees, group members and the multirepo agent, from the command line and the desktop app.

#### Scenario: Shell whose folder was remounted
- **WHEN** the worktree's idle pane was created before the volume holding the worktrees was mounted again, and the user runs `shogun open TASK-123 --herdr`
- **THEN** the command typed into the pane is `cd -- '<worktree>' && claude -n <name>`, the shell finds the worktree again and the agent starts

#### Scenario: Path with spaces and quotes
- **WHEN** the worktree's path is `/home/dev/projects/it's a TASK-123`
- **THEN** the typed command starts with `cd -- '/home/dev/projects/it'\''s a TASK-123' && ` on macOS and Linux, and with `Set-Location -LiteralPath '/home/dev/projects/it''s a TASK-123' -ErrorAction Stop; ` on Windows

### Requirement: Replace a pane whose shell lost its folder
Before reusing the worktree's idle pane, ShogunAi SHALL read its shell's current directory from `herdr pane process-info`. When Herdr lists the shell without one, or in a folder other than the worktree, ShogunAi SHALL add a pane in the worktree as when the pane runs a program, close the stale pane and run the agent in the new pane. When Herdr doesn't list the shell's process, it SHALL reuse the pane as before.

#### Scenario: Shell without a current directory
- **WHEN** Herdr lists the idle pane's shell without `cwd`, e.g. because the worktree's folder was deleted and recreated at the same path
- **THEN** a new pane opens in that workspace in the worktree with every variable `shogun env` prints for it, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell in another folder
- **WHEN** Herdr lists the idle pane's shell with a `cwd` other than the worktree
- **THEN** a new pane opens in the worktree, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell process not listed
- **WHEN** Herdr's process information doesn't list the pane's shell among its foreground processes
- **THEN** the agent launch command runs in that pane and no pane is created or closed

## MODIFIED Requirements

### Requirement: Reuse the worktree's Herdr workspace
When Herdr already has the worktree open, the "Open in Herdr" action SHALL NOT open another workspace and SHALL NOT close any existing pane, except a pane whose shell lost its folder, which it replaces. When a pane of that workspace has a live agent (Herdr reports an agent status other than `unknown`), it SHALL focus that agent's pane and SHALL NOT type anything into any pane.

#### Scenario: Already open
- **WHEN** the user opens in Herdr a worktree Herdr already has open and one of its panes runs `claude`
- **THEN** that agent's pane is focused, no workspace or pane is created and nothing is typed into its panes

#### Scenario: Already open without an agent
- **WHEN** the user opens in Herdr a worktree Herdr already has open with a single pane in the worktree, after quitting the agent that ran in it, and that pane's shell is back at its prompt
- **THEN** no workspace or pane is created and the agent launch command runs in that pane

#### Scenario: Pane running a program
- **WHEN** the workspace's only pane has no live agent but runs a program in the foreground, e.g. a dev server
- **THEN** a new pane opens in that workspace in the worktree with every variable `shogun env` prints for it, the agent launch command runs in the new pane, and the existing pane is kept

#### Scenario: Several panes
- **WHEN** the workspace has two or more panes and none has a live agent
- **THEN** a new pane opens in that workspace in the worktree with every variable `shogun env` prints for it, the agent launch command runs in the new pane, and the existing panes are kept

#### Scenario: Pane in another folder
- **WHEN** the workspace's only pane has no live agent and its shell is in a folder other than the worktree
- **THEN** a new pane opens in that workspace in the worktree with the worktree's environment and runs the agent launch command, and the existing pane is kept

#### Scenario: Processes unknown
- **WHEN** Herdr can't report what runs in the workspace's only pane, e.g. because its version lacks that information
- **THEN** a new pane opens in that workspace as when the pane runs a program, and the open doesn't fail because of it

#### Scenario: Agent finished its turn
- **WHEN** the only agent of the open workspace reports `done` or `idle`
- **THEN** it counts as a live agent and its pane is focused

#### Scenario: Pane whose shell lost its folder
- **WHEN** the workspace's only pane is idle in the worktree but Herdr lists its shell without a current directory
- **THEN** a new pane opens in the worktree, the stale pane is closed and the agent launch command runs in the new pane

### Requirement: Verify the agent started in Herdr
Every time ShogunAi types an agent launch command into a Herdr pane, it SHALL wait up to 10 seconds for Herdr to report an agent status other than `unknown` in that pane. When the time runs out, the open SHALL fail with an error naming the pane and the agent command, and the pane SHALL be left open. When the pane's recent output says the current directory no longer exists, the error SHALL say the pane's shell lost its folder and suggest running `cd` to it.

#### Scenario: Agent detected
- **WHEN** a fresh open types `claude` into pane `w1:p1` and Herdr reports `idle` for it two seconds later
- **THEN** the open succeeds

#### Scenario: Agent never detected
- **WHEN** Herdr still reports `unknown` for the pane 10 seconds after the command was typed
- **THEN** the open fails with an error saying the agent didn't start in that pane, naming the command, and the pane stays open

#### Scenario: Already open with an agent
- **WHEN** the open only focuses a live agent
- **THEN** nothing is typed and nothing is waited for

#### Scenario: Shell lost its folder
- **WHEN** the agent isn't detected in time and the pane's recent output contains "The current directory no longer exists"
- **THEN** the error says the shell of that pane lost the worktree's folder and suggests `cd '<worktree>'`, in the command line and, in English and Spanish, in the desktop app
