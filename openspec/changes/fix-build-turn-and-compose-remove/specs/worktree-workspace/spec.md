## ADDED Requirements

### Requirement: Removing a worktree takes its Compose project down
When the repository declares the `docker-compose` provider, removing a worktree from the desktop app SHALL take down its Compose project after the worktree is removed and remove the networks and built images it leaves, keeping its volumes. A project that can't be taken down, or Docker being unavailable, SHALL be shown as a notice and SHALL NOT turn the removal into a failure.

#### Scenario: Running project taken down
- **WHEN** the user removes a worktree whose Compose project is running
- **THEN** the worktree leaves the list and its project is taken down with its volumes kept

#### Scenario: Docker unavailable
- **WHEN** Docker isn't reachable when the user removes a worktree
- **THEN** the worktree leaves the list and a notice says its Compose project was kept

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the provider and the user removes a worktree
- **THEN** Docker isn't run
