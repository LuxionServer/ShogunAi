# worktree-base-branch Specification

## Purpose
Records the branch each worktree's branch was created from, so a pull request's base can be answered by Taxilane and by `gh` instead of being guessed by every agent.

## Requirements

### Requirement: Record the base branch of a new branch
When Taxilane creates a worktree on a new branch, it SHALL record the branch the new branch starts from as `branch.<branch>.gh-merge-base` in the repository's Git config, the key `gh pr create` reads as its default base. It SHALL record nothing when the start point isn't a branch, and nothing in the working tree.

#### Scenario: From the current worktree's HEAD
- **WHEN** the user runs `taxilane new TASK-123` in the main checkout, whose HEAD is on `develop`
- **THEN** `git config branch.feature/TASK-123.gh-merge-base` prints `develop` and `git status` in the new worktree shows no change

#### Scenario: From a linked worktree
- **WHEN** the user runs `taxilane new TASK-123` inside a linked worktree whose HEAD is on `epic/redesign`
- **THEN** the recorded base of `feature/TASK-123` is `epic/redesign`

#### Scenario: Explicit local start point
- **WHEN** the user runs `taxilane new TASK-123 --from epic/redesign`
- **THEN** the recorded base of `feature/TASK-123` is `epic/redesign`

#### Scenario: Remote start point
- **WHEN** the user runs `taxilane new TASK-123 --from origin/develop`
- **THEN** the recorded base of `feature/TASK-123` is `develop`, without the remote prefix

#### Scenario: Start point that isn't a branch
- **WHEN** the user runs `taxilane new TASK-123 --from v1.2.0`, a tag, or `--from` a commit hash, or from a worktree with a detached HEAD
- **THEN** the worktree is created and no base is recorded for `feature/TASK-123`

#### Scenario: Recording fails
- **WHEN** writing the Git config entry fails after the worktree was added
- **THEN** the worktree and its new branch are removed and the command fails with the Git error, as any other failed creation

### Requirement: Every way Taxilane creates a new branch records its base
Claude Code's `WorktreeCreate` hook, the desktop app's "New worktree" and the creation of a multirepo group's worktrees SHALL record the base the same way as `taxilane new`.

#### Scenario: Claude Code's hook
- **WHEN** Claude Code runs `taxilane hook worktree-create` with a `cwd` whose HEAD is on `develop`
- **THEN** the recorded base of `feature/<name>` is `develop`

#### Scenario: Desktop app
- **WHEN** the user creates a worktree in the desktop app starting from `epic/redesign`
- **THEN** the recorded base of the new branch is `epic/redesign`

#### Scenario: Multirepo group
- **WHEN** a group's worktree is created on a new branch from the repository's main branch `develop`
- **THEN** the recorded base of its branch in that repository is `develop`

### Requirement: Existing branches keep their record
Creating a worktree for an existing branch (`taxilane new --branch`, or a group's branch that already exists) SHALL neither write nor remove its recorded base.

#### Scenario: Branch with a record
- **WHEN** `feature/TASK-123`'s worktree was removed keeping the branch, and the user runs `taxilane new --branch feature/TASK-123`
- **THEN** its recorded base is still the one recorded when the branch was created

#### Scenario: Remote branch without a record
- **WHEN** the user runs `taxilane new --branch hotfix/login` for a branch that only exists on `origin`
- **THEN** the worktree is created and no base is recorded for `hotfix/login`

### Requirement: Print a worktree's base from the command line
`taxilane base [<target>]` SHALL print the recorded base of the worktree at the current directory, or of `<target>` (task id, path or branch, as `taxilane remove` resolves it), alone on standard output. Without a record it SHALL print on standard error that none is recorded, how to set it, and exit with code 1. `--json` SHALL print `{"path", "branch", "base"}`, with `base` `null` and exit code 1 when none is recorded.

#### Scenario: Recorded base
- **WHEN** the user runs `taxilane base` inside the worktree of `feature/TASK-123`, recorded with base `epic/redesign`
- **THEN** standard output is the single line `epic/redesign` and the exit code is 0

#### Scenario: Another worktree
- **WHEN** the user runs `taxilane base TASK-123` from the main checkout
- **THEN** it prints the recorded base of the worktree of `feature/TASK-123`

#### Scenario: No record
- **WHEN** the worktree was created with `git worktree add` and the user runs `taxilane base`
- **THEN** nothing is printed on standard output, standard error says no base is recorded and suggests `taxilane base --set <branch>`, and the exit code is 1

#### Scenario: Detached worktree
- **WHEN** the target worktree has a detached HEAD
- **THEN** the command says it has no branch and exits with code 1

#### Scenario: Not a worktree of the repository
- **WHEN** the user runs `taxilane base` outside a Git repository, or with a target that matches no worktree
- **THEN** the error is printed on standard error and the command exits with code 1

### Requirement: Set a worktree's base from the command line
`taxilane base [<target>] --set <branch>` SHALL record `<branch>` as the target worktree's base, replacing any previous record, after checking that it names a local branch or a branch of a remote, whose remote prefix it removes. It SHALL print the recorded base.

#### Scenario: Worktree created by another tool
- **WHEN** the user runs `taxilane base --set develop` in a worktree created by Herdr on `feature/login`
- **THEN** `branch.feature/login.gh-merge-base` is `develop` and `taxilane base` prints `develop`

#### Scenario: Remote branch
- **WHEN** the user runs `taxilane base --set origin/epic/redesign`
- **THEN** the recorded base is `epic/redesign`

#### Scenario: Not a branch
- **WHEN** the user runs `taxilane base --set missing-branch` or `--set v1.2.0`, a tag
- **THEN** nothing is recorded, the command says `<branch>` isn't a branch and exits with code 1

#### Scenario: Missing value
- **WHEN** the user runs `taxilane base --set`
- **THEN** it prints that `--set` needs a value and exits with code 2

### Requirement: Show the base in status
`taxilane status` SHALL show `base=<branch>` on the line of each worktree with a recorded base, and `base-ahead=<n> base-behind=<m> of <base>` with its divergence from its base (recorded or main branch). All the recorded bases SHALL be read with one Git command, and a failure to read them SHALL leave every `base` `null` without failing the command.

#### Scenario: Mixed worktrees
- **WHEN** the repository has the main worktree, a worktree recorded with base `develop` and one created by another tool
- **THEN** only the second line shows `base=develop`, and in the JSON its `base` is `"develop"` while the others have `base: null`

#### Scenario: Existing fields
- **WHEN** the user runs `taxilane status --json`
- **THEN** every field present before this change keeps its name, type and value

#### Scenario: Divergence from the base
- **WHEN** a worktree on `feature/TASK-123`, recorded with base `epic/redesign`, is 3 commits ahead of and 1 behind `origin/epic/redesign` and 9 ahead of `develop`, the main branch
- **THEN** its line shows `base-ahead=3 base-behind=1 of epic/redesign`, and its JSON `status.base` is `{"branch": "epic/redesign", "ahead": 3, "behind": 1}` while `status.mainBranch.ahead` is still 9

#### Scenario: Divergence without a record
- **WHEN** a worktree without a recorded base is 2 commits ahead of `develop`, the main branch
- **THEN** its line shows `base-ahead=2 base-behind=0 of develop` and its JSON `status.base.branch` is `develop`

### Requirement: The record follows the branch
The recorded base SHALL live in the repository's shared Git config, so every worktree of the repository sees it, and it SHALL go away when Taxilane deletes the branch.

#### Scenario: Branch deleted
- **WHEN** the user runs `taxilane remove TASK-123 --delete-branch`
- **THEN** `git config branch.feature/TASK-123.gh-merge-base` no longer prints anything

### Requirement: A worktree's base is its recorded base or the main branch
The system SHALL compare each worktree's branch with its base: the branch's recorded base, resolved as `origin/<base>` when that exists and as the local branch otherwise, or the main branch when the branch has no record or its recorded base exists neither on `origin` nor locally. The recorded bases of a repository SHALL be read with one Git command per status read, and a failure to read them SHALL make every worktree use the main branch.

#### Scenario: Recorded base on the remote
- **WHEN** `feature/TASK-123` has recorded base `epic/redesign` and `origin/epic/redesign` exists
- **THEN** the worktree is compared with `origin/epic/redesign`

#### Scenario: Recorded base only local
- **WHEN** `feature/TASK-123` has recorded base `epic/redesign`, which exists locally but not on `origin`
- **THEN** the worktree is compared with the local `epic/redesign`

#### Scenario: Recorded base deleted
- **WHEN** `epic/redesign` was merged into `develop` and deleted locally and on `origin`
- **THEN** `feature/TASK-123` is compared with the main branch

#### Scenario: No recorded base
- **WHEN** the worktree was created by Herdr or with `git worktree add` and its branch has no record
- **THEN** it is compared with the main branch, as before

#### Scenario: Recorded bases can't be read
- **WHEN** reading the repository's recorded bases fails
- **THEN** every worktree is compared with the main branch and the status is still shown

### Requirement: Show the base in the status JSON
`taxilane status --json` SHALL add a `base` field to every worktree object: the recorded branch, or `null` when none is recorded or the worktree is detached; and a `base` object inside `status` with the `branch` it was compared with and the commits `ahead` and `behind`, or `null` when there is no base to compare with.

#### Scenario: Recorded base in JSON
- **WHEN** the repository has the main worktree, a worktree recorded with base `develop` and one created by another tool
- **THEN** in the JSON the second's `base` is `"develop"` while the others have `base: null`

#### Scenario: Divergence in JSON
- **WHEN** a worktree recorded with base `epic/redesign` is 3 commits ahead of and 1 behind `origin/epic/redesign`
- **THEN** its JSON `status.base` is `{"branch": "epic/redesign", "ahead": 3, "behind": 1}`

#### Scenario: Detached worktree
- **WHEN** a worktree has a detached HEAD
- **THEN** its JSON `base` is `null`
