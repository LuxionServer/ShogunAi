## ADDED Requirements

### Requirement: Take down the Compose project of a worktree removed from the command line
When the repository declares the `docker-compose` provider, `taxilane remove` SHALL, after removing the worktree, take down its Compose project and remove the networks and built images it leaves, keeping its volumes, as `clean --down-compose-projects` does. `--keep-compose-project` SHALL skip it and `--compose-volumes` SHALL remove the volumes too. A failure or Docker being unavailable SHALL be reported on standard error without changing the exit code.

#### Scenario: Running project taken down
- **WHEN** the worktree `TASK-1` has a running Compose project and the user runs `taxilane remove TASK-1 --force`
- **THEN** the worktree is removed, the output says `took down Compose project <name>`, its volumes are kept and `taxilane compose` no longer lists it as running

#### Scenario: Keep the project
- **WHEN** the user runs `taxilane remove TASK-1 --keep-compose-project`
- **THEN** the worktree is removed and Docker isn't run

#### Scenario: Remove the volumes too
- **WHEN** the user runs `taxilane remove TASK-1 --compose-volumes`
- **THEN** the project is taken down and its volumes are removed

#### Scenario: Conflicting options
- **WHEN** the user runs `taxilane remove TASK-1 --keep-compose-project --compose-volumes`
- **THEN** nothing is removed, the error says the options can't be combined and the command exits with code 2

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the `docker-compose` provider and the user runs `taxilane remove TASK-1`
- **THEN** the worktree is removed and Docker isn't run

#### Scenario: Docker unavailable
- **WHEN** Docker isn't reachable and the user runs `taxilane remove TASK-1`
- **THEN** the worktree is removed, standard error says the Compose project was kept and the command exits with code 0

#### Scenario: Compose result in JSON
- **WHEN** the user runs `taxilane remove TASK-1 --json` and its project is taken down
- **THEN** the object has `composeProjectsDown` with the project's name and `composeResources` with `removed`, `kept` and `failures`

### Requirement: Take down the Compose project of a worktree removed by Claude Code's hook
When the repository declares the `docker-compose` provider, `taxilane hook worktree-remove` SHALL take down the removed worktree's Compose project and remove the networks and built images it leaves, keeping its volumes. A failure or Docker being unavailable SHALL be reported on standard error and SHALL NOT change the exit code.

#### Scenario: Claude Code removes its worktree
- **WHEN** the hook runs for a worktree whose Compose project is running
- **THEN** the worktree is removed, the project is taken down with its volumes kept, and the command exits with code 0

### Requirement: Point to compose down for projects of removed worktrees
When a Compose project of a removed worktree still exists, `taxilane compose` SHALL end with a line saying that `taxilane compose down` takes down the projects of removed worktrees, before the `taxilane compose prune` hint for leftovers.

#### Scenario: Running project of a removed worktree
- **WHEN** a worktree was removed with `--keep-compose-project` and the user runs `taxilane compose`
- **THEN** its project is listed with `worktree=removed` and the output says to run `taxilane compose down`
