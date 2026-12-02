## MODIFIED Requirements

### Requirement: Each worktree has one state
Each worktree SHALL have the first state that applies: "Folder missing" when its folder is gone; "Waiting for you" when an agent is blocked or done; "Agent working" when an agent is working, in background or without a known state; "Other" for an unread status or the main worktree; "Inactive"; "Unfinished" when there are uncommitted changes, commits not pushed to its upstream, or commits of its own and no upstream; then "New" with no commits of its own, "Merged", and "Stopped" otherwise.

#### Scenario: Idle agent with pending work
- **WHEN** Herdr reports a worktree's agent as idle and the worktree has 2 uncommitted changes
- **THEN** the worktree is under "Unfinished"

#### Scenario: Agent working with uncommitted changes
- **WHEN** a worktree's agent is working and the worktree has uncommitted changes
- **THEN** the worktree is under "Agent working"

#### Scenario: Blocked agent
- **WHEN** a worktree's agent is blocked
- **THEN** the worktree is under "Waiting for you", whatever its Git status

#### Scenario: Done agent
- **WHEN** a worktree's agent is done and the worktree is clean
- **THEN** the worktree is under "Waiting for you"

#### Scenario: Idle agent without pending work
- **WHEN** Herdr reports a worktree's agent as idle, the worktree is clean and its pushed branch has commits of its own
- **THEN** the worktree is under "Stopped", and its row shows the idle agent

#### Scenario: Agent without a known state
- **WHEN** a `claude` process runs in a clean worktree and no tool reports its state
- **THEN** the worktree is under "Agent working"

#### Scenario: Commits not pushed
- **WHEN** a worktree's branch is 2 commits ahead of its upstream, has no changes and no agent, and its activity date is recent
- **THEN** the worktree is under "Unfinished"

#### Scenario: Branch never pushed
- **WHEN** a worktree's branch has commits of its own, no upstream, no changes and no agent, and its activity date is recent
- **THEN** the worktree is under "Unfinished"

#### Scenario: Old unfinished work
- **WHEN** a worktree has 3 uncommitted changes, no agent, and its last commit of its own is 5 days old, with the default threshold
- **THEN** the worktree is under "Inactive", and its row still shows its 3 changes

#### Scenario: New worktree
- **WHEN** a worktree's branch has no commits the main branch lacks, isn't merged, has no changes and no agent
- **THEN** the worktree is under "New"

#### Scenario: Pushed work waiting
- **WHEN** a worktree's branch has commits of its own, all pushed to its upstream, no changes and no agent, and its activity date is recent
- **THEN** the worktree is under "Stopped"

#### Scenario: Agent in background
- **WHEN** Claude's turn ended in a clean worktree while a build it launched in the background is still running
- **THEN** the worktree is under "Agent working", not "Waiting for you"

### Requirement: Nothing active
When no worktree is "Waiting for you", and the statuses have been read and no text filter is active, "Active" SHALL say "Nothing needs you" with the number of agents working or in background in its worktrees, or that none is working, and offer "See all worktrees". The notice SHALL sit above the other groups, or alone when the view lists nothing. It SHALL use neutral colors, not a warning or an empty-inbox illustration.

#### Scenario: Agents working, nothing waiting
- **WHEN** two worktrees have a working agent, one is "Unfinished" and none is "Waiting for you"
- **THEN** "Active" shows "Nothing needs you" with "2 agents working" and "See all worktrees" above the "Agent working" and "Unfinished" groups

#### Scenario: Everything finished
- **WHEN** every worktree of every project is clean and merged, inactive or the main one, with no agent
- **THEN** "Active" shows only "Nothing needs you", says no agent is working, and offers "See all worktrees"

#### Scenario: Something waits
- **WHEN** one worktree's agent is done
- **THEN** "Active" doesn't show "Nothing needs you"

#### Scenario: See all worktrees
- **WHEN** the user activates "See all worktrees" in the notice
- **THEN** the "All worktrees" view opens

#### Scenario: Agent in background counts as working
- **WHEN** one worktree's agent is working, another's runs in background and none is "Waiting for you"
- **THEN** "Active" shows "Nothing needs you" with "2 agents working"
