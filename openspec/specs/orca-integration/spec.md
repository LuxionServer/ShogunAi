# orca-integration Specification

## Purpose
Connects Taxilane with Orca, the desktop app for running coding agents in worktrees. Taxilane worktrees open in Orca under their repository, with their environment and the project's agent. Worktrees Orca creates are provisioned and released through its repository hooks.

## Requirements

### Requirement: Open a worktree in Orca from the desktop app
When Orca is installed, the worktree's detail, its row's context menu, the command palette, the tray and the menu bar SHALL offer an "Open in Orca" action, as the primary action when Orca is the default runner and in "Open with…" otherwise, that opens the worktree in Orca under its repository. The action SHALL open a focused terminal in the worktree whose shell has the worktree's environment, and SHALL run the project's agent launch command in it.

#### Scenario: Worktree with an environment
- **WHEN** the user opens in Orca a worktree whose repository declares `env` or a provider that adds variables
- **THEN** Orca shows the worktree under its repository with a focused terminal in it, the terminal's shell has every variable `taxilane env` prints for that worktree, and the agent command runs with them

#### Scenario: Worktree without an environment
- **WHEN** the repository declares no environment
- **THEN** the terminal opens in the worktree and runs the agent command, with no extra variables

#### Scenario: Agent command and permissions
- **WHEN** the project's agent launch configuration resolves to `claude`
- **THEN** that command runs, the same one the copied launch command uses, with the session name Taxilane gives Claude sessions, and Orca's own agent launch settings, such as its full-access default, aren't applied

### Requirement: Make the worktree visible in Orca
Before opening a worktree, Taxilane SHALL register its repository with Orca when Orca doesn't know it. When Orca would hide worktrees it didn't create for that repository, Taxilane SHALL set the repository to show them. It SHALL NOT change any other repository's setting.

#### Scenario: Repository unknown to Orca
- **WHEN** the user opens in Orca a worktree of a repository Orca has never registered
- **THEN** Orca registers the repository and lists the worktree under it

#### Scenario: External worktrees hidden
- **WHEN** Orca knows the repository but hides worktrees it didn't create
- **THEN** that repository is set to show them, and the worktree appears in Orca's sidebar

#### Scenario: Already visible
- **WHEN** Orca already shows the repository's external worktrees
- **THEN** no repository setting changes

### Requirement: Reuse the worktree's live agent in Orca
When Orca already has a terminal with a live agent in the worktree, opening it in Orca SHALL focus that terminal, SHALL NOT type anything into any terminal and SHALL NOT open another one. When none of the worktree's terminals has a live agent, it SHALL open a new terminal with the same environment and agent command as a fresh open, and leave the other terminals as they are.

#### Scenario: Agent running
- **WHEN** the user opens in Orca a worktree where Orca reports a `claude` agent in one of its terminals
- **THEN** that terminal is focused and nothing is created or typed

#### Scenario: Agent finished its turn
- **WHEN** the worktree's only agent reports `done`
- **THEN** it counts as live and its terminal is focused

#### Scenario: Terminals without an agent
- **WHEN** the worktree has Orca terminals but none runs an agent
- **THEN** a new terminal runs the agent command with the worktree's environment, and the existing terminals stay open

### Requirement: Start Orca when it isn't running
When Orca is installed but its desktop app isn't running, opening a worktree in Orca SHALL start Orca and wait up to 30 seconds for it to accept commands before opening the worktree.

#### Scenario: Orca closed
- **WHEN** the user opens a worktree in Orca while Orca is closed
- **THEN** Orca starts, and the worktree opens in it with its agent

#### Scenario: Orca doesn't come up
- **WHEN** Orca still doesn't accept commands 30 seconds after being started
- **THEN** the open fails with an error saying Orca didn't start

### Requirement: Report why a worktree can't be opened in Orca
Opening in Orca SHALL fail with a message, and SHALL NOT change the worktree, when Orca isn't installed or its command fails.

#### Scenario: Orca not installed
- **WHEN** neither the `orca` command nor, on Linux, `orca-ide` can be found
- **THEN** the app shows that Orca isn't installed, with a link to onorca.dev

#### Scenario: Orca command fails
- **WHEN** an `orca` command returns an error
- **THEN** the app shows that the worktree couldn't be opened in Orca, with Orca's error message

### Requirement: Verify the agent started in Orca
After starting the agent command in a new Orca terminal, Taxilane SHALL wait up to 10 seconds for Orca to report an agent in that terminal, or for Claude Code's session registry to show a live session in the workspace's folder that runs in that terminal or has the name given to the new session. When the time runs out, the open SHALL fail with an error naming the terminal and the command, and the terminal SHALL stay open.

#### Scenario: Agent detected
- **WHEN** a new terminal runs `claude` and Orca reports an agent in it two seconds later
- **THEN** the open succeeds

#### Scenario: Agent only in the registry
- **WHEN** a new terminal runs `claude -n main-repo-task-123`, Orca reports no agent in it, and a live session named `main-repo-task-123` appears in the worktree's folder
- **THEN** the open succeeds

#### Scenario: Agent never detected
- **WHEN** neither Orca nor Claude Code's session registry shows the agent 10 seconds after the new terminal started
- **THEN** the open fails with an error naming the terminal and the command, and the terminal stays open

#### Scenario: Agent only focused
- **WHEN** the open only focuses a live agent
- **THEN** nothing is started and nothing is waited for

### Requirement: Open a worktree in Orca from the command line
`taxilane open <target> --orca`, or `taxilane open <target>` without a runner flag when Orca is the runner in use, SHALL open the worktree in Orca exactly as the desktop app's "Open in Orca" does. It SHALL report on standard error, with exit code 1, that Orca isn't installed, that it didn't start, that its command failed, or that the agent didn't start. `--json` SHALL report whether the agent was started in a new terminal or a live one was focused.

#### Scenario: Worktree with an environment
- **WHEN** the user runs `taxilane open TASK-123 --orca` and the repository declares `env`
- **THEN** the terminal's shell has every variable `taxilane env` prints for that worktree, and the agent command runs with them

#### Scenario: Orca in use without a flag
- **WHEN** Orca is the runner in use and the user runs `taxilane open TASK-123`
- **THEN** the worktree opens in Orca as with `taxilane open TASK-123 --orca`

#### Scenario: Orca not installed
- **WHEN** the `orca` command can't be found
- **THEN** the error says Orca isn't installed, names onorca.dev, and the command exits with code 1

#### Scenario: Both targets given
- **WHEN** the user passes both `--herdr` and `--orca`
- **THEN** the command fails with a usage error and opens nothing

### Requirement: Report the Orca outcome in the desktop app
After "Open in Orca", the desktop app SHALL say, in English and Spanish, whether the agent was started in a new terminal or a live agent was focused. It SHALL show an agent that didn't start as an error with the terminal and the command as technical details.

#### Scenario: Live agent focused
- **WHEN** "Open in Orca" focuses the worktree's live agent
- **THEN** the confirmation says the running agent was focused

#### Scenario: Agent didn't start
- **WHEN** Orca doesn't report the agent in time
- **THEN** the worktree shows the error with the terminal and the command as technical details

### Requirement: Provision worktrees from Orca's setup script
`taxilane hook orca setup` SHALL provision the worktree at `ORCA_WORKTREE_PATH` like `taxilane provision <path>`, printing each copied file's relative path, so that a repository's `orca.yaml` can run it as its `scripts.setup`.

#### Scenario: Worktree created by Orca
- **WHEN** Orca creates a worktree of a repository whose `orca.yaml` runs `taxilane hook orca setup`
- **THEN** that worktree gets the files declared by `.taxilane.json`, `.worktreeinclude` and the repository's Taxilane project, its ports are reserved, its `envFile` is written, and the command exits with code 0

#### Scenario: Repository without Taxilane configuration
- **WHEN** the repository has no `.taxilane.json`, no `.worktreeinclude` and no Taxilane project
- **THEN** nothing is copied and the command exits with code 0

#### Scenario: Missing variable
- **WHEN** `ORCA_WORKTREE_PATH` isn't set
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Provisioning fails
- **WHEN** provisioning fails, e.g. because `.taxilane.json` is unreadable
- **THEN** the error is printed on standard error, where Orca's setup terminal shows it, and the command exits with code 1

### Requirement: Flag worktrees created from Orca outside the worktrees folder
After provisioning, when the repository has a Taxilane project and the worktree isn't inside the project's worktrees folder, `taxilane hook orca setup` SHALL print a note naming the project's worktrees folder and recommending creating worktrees from Taxilane, and SHALL still exit with code 0.

#### Scenario: Created in Orca's folder
- **WHEN** Orca creates `~/orca/workspaces/main-repo/TASK-7` for a repository whose Taxilane project keeps worktrees in `~/projects`
- **THEN** the worktree is provisioned and the setup terminal shows that it's outside `~/projects` and that new worktrees should be created from Taxilane

#### Scenario: Inside the worktrees folder
- **WHEN** the worktree is inside the project's worktrees folder, or the repository has no Taxilane project
- **THEN** no note is printed

### Requirement: Release a worktree from Orca's archive script
`taxilane hook orca archive` SHALL free what Taxilane holds for the worktree at `ORCA_WORKTREE_PATH` before Orca removes it, the same as `taxilane remove` does: its emulator, its simulator and its idle Gradle daemons. It SHALL NOT remove the worktree or its branch, and it SHALL exit with code 0 even when freeing something fails, so that Orca's removal goes on.

#### Scenario: Worktree with an emulator
- **WHEN** Orca archives a worktree whose emulator Taxilane started
- **THEN** the emulator is stopped, the worktree and its branch are left to Orca, and the command exits with code 0

#### Scenario: Freeing fails
- **WHEN** stopping the worktree's simulator fails
- **THEN** the failure is printed on standard error and the command exits with code 0

#### Scenario: Unknown action
- **WHEN** `taxilane hook orca` runs with an action other than `setup` or `archive`
- **THEN** it prints a usage error and exits with code 2

### Requirement: Close the Orca terminals of a removed worktree
Every Taxilane removal path SHALL close the Orca terminals of each worktree it actually removes, after the removal succeeds: the desktop app's remove action and "Clean up", `taxilane remove`, `taxilane clean --yes` and `taxilane hook worktree-remove`. When Git can't remove the worktree because its folder is locked by a process, Taxilane SHALL close the worktree's Orca terminals and retry the removal once.

#### Scenario: Worktree open in Orca
- **WHEN** the user removes a worktree with Orca terminals
- **THEN** the worktree is removed and its Orca terminals are closed

#### Scenario: Removal fails
- **WHEN** removing a worktree with Orca terminals fails for a reason other than a locked folder
- **THEN** its Orca terminals stay open

#### Scenario: Folder locked by Orca's shells
- **WHEN** the removal fails because the folder is in use and the worktree has Orca terminals
- **THEN** its Orca terminals are closed, the removal is retried once and succeeds

### Requirement: Orca never blocks a removal
A removal SHALL behave as before, with no Orca message, when Orca isn't installed, isn't running or has no terminals in the worktree. Taxilane SHALL NOT start Orca to remove a worktree. When closing the terminals fails, the removal SHALL still succeed and a warning SHALL name the worktree and Orca's error.

#### Scenario: Orca not running
- **WHEN** a worktree is removed while Orca is installed but closed
- **THEN** the removal behaves as before, Orca isn't started and no Orca message is shown

#### Scenario: Closing fails
- **WHEN** the worktree is removed but closing its Orca terminals fails
- **THEN** the removal is reported as done, the desktop app shows a warning with Orca's message, and the command line prints it on standard error without changing the exit code

### Requirement: Warn before closing Orca terminals
Before the user confirms a removal, Taxilane SHALL say which of the worktrees to remove have Orca terminals and that those terminals, and the agents in them, will be closed. Looking this up SHALL NOT delay or block the confirmation.

#### Scenario: Remove dialog
- **WHEN** the user opens the remove dialog of a worktree with Orca terminals
- **THEN** the dialog says its Orca terminals and the agent in them will be closed

#### Scenario: Cleanup dry run
- **WHEN** the user runs `taxilane clean` without `--yes` and a candidate has Orca terminals
- **THEN** the output includes `would close Orca terminals of <path>` for it

#### Scenario: Orca not reachable
- **WHEN** Orca isn't running or can't be reached
- **THEN** the dialog shows no Orca notice and works as before

### Requirement: Reading Orca's agents doesn't slow the list
Reading agents from Orca SHALL run at most once per check for all projects. It SHALL run nothing when Orca isn't installed and SHALL NOT start Orca. After a failed read it SHALL wait at least 30 seconds before trying again, and a failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Orca closed
- **WHEN** Orca isn't running during several consecutive checks
- **THEN** Taxilane asks Orca at most once every 30 seconds, never starts it, and shows agents without Orca states meanwhile

### Requirement: Keep Orca's board status in step with the worktree's state
For each non-main worktree Orca lists, Taxilane SHALL set Orca's board status from the worktree's state: `todo` when it's new, `in-progress` when an agent is working or it needs you, `in-review` when it's stopped or inactive, and `completed` when it's merged. A folder missing, the main worktree or a state not read yet SHALL leave the status untouched.

#### Scenario: A new worktree goes to "todo"
- **WHEN** Orca lists a worktree with no commits of its own, no uncommitted changes and no agent running, and its status is `in-progress`
- **THEN** Taxilane sets its board status in Orca to `todo`

#### Scenario: A merged worktree goes to "completed"
- **WHEN** a worktree Orca lists is merged into its base
- **THEN** Taxilane sets its board status in Orca to `completed`

#### Scenario: A pushed worktree goes to "in-review"
- **WHEN** a worktree Orca lists has commits of its own, all pushed, nothing uncommitted, isn't merged and has no agent working
- **THEN** Taxilane sets its board status in Orca to `in-review`

#### Scenario: The main worktree is left alone
- **WHEN** Orca lists the repository's main worktree
- **THEN** Taxilane doesn't change its board status, comment or links

### Requirement: Respect a status moved by hand in Orca
Taxilane SHALL write a worktree's board status only when the status that matches its state differs from the one Taxilane last wrote for that worktree, remembered across restarts of the app and the command line. A status moved by hand in Orca SHALL stay until the worktree's state maps to a different status.

#### Scenario: A card moved by hand stays
- **WHEN** Taxilane set a worktree to `in-review`, someone moved it to `todo` in Orca and the worktree's state hasn't changed
- **THEN** the next sync leaves the status at `todo`

#### Scenario: A state change moves the card again
- **WHEN** that worktree is then merged into its base
- **THEN** the next sync sets its status to `completed`

### Requirement: Show Taxilane's summary as the worktree's comment in Orca
For each non-main worktree Orca lists, Taxilane SHALL set Orca's comment to a one-line summary of the worktree's state starting with `Taxilane: `, such as `Taxilane: needs you · 3 uncommitted changes · 2 commits not pushed`. It SHALL write it only when Orca's comment is empty or starts with `Taxilane: `, and only when it differs.

#### Scenario: An empty comment gets the summary
- **WHEN** Orca lists a worktree with an empty comment, 3 uncommitted changes and 2 commits not pushed to its upstream
- **THEN** Taxilane sets its comment to a summary that starts with `Taxilane: needs you` and mentions the 3 uncommitted changes and the 2 commits not pushed

#### Scenario: A comment written in Orca is kept
- **WHEN** a worktree's comment in Orca is "waiting for design review"
- **THEN** Taxilane doesn't change the comment

#### Scenario: An unchanged summary isn't rewritten
- **WHEN** a worktree's comment in Orca already equals Taxilane's summary
- **THEN** Taxilane doesn't send a comment for it

### Requirement: Link the worktree's pull request in Orca
When the GitHub CLI (`gh`) is installed and signed in, and a worktree Orca lists has a branch pushed to an upstream and no pull request linked in Orca, Taxilane SHALL link the most recent pull request whose head is that branch, open, merged or closed. A pull request already linked in Orca SHALL NOT be replaced or cleared.

#### Scenario: A pushed branch with a pull request is linked
- **WHEN** a worktree's branch `feature/login` is pushed, Orca has no pull request linked to it and `gh` finds pull request 42 for that branch
- **THEN** Taxilane links pull request 42 to the worktree in Orca

#### Scenario: An existing link is kept
- **WHEN** Orca already links pull request 7 to the worktree
- **THEN** Taxilane doesn't look the branch up and doesn't change the link

#### Scenario: No GitHub CLI
- **WHEN** `gh` isn't installed, isn't signed in or the repository isn't on GitHub
- **THEN** Taxilane links nothing and still syncs the status and the comment

### Requirement: Link the worktree's issue in Orca
When the last segment of a worktree's branch starts with an issue number (`123-login`, `123`, `issue-123` or `gh-123`), Orca has no issue linked to it and `gh` finds that issue in the repository, Taxilane SHALL link the issue in Orca. An issue already linked SHALL NOT be replaced or cleared.

#### Scenario: A branch named after an issue
- **WHEN** a worktree's branch is `feature/123-login`, Orca has no issue linked and issue 123 exists
- **THEN** Taxilane links issue 123 to the worktree in Orca

#### Scenario: A task id that isn't an issue number
- **WHEN** a worktree's branch is `feature/TASK-123`
- **THEN** Taxilane doesn't link any issue

### Requirement: Keep GitHub lookups rare
Taxilane SHALL look up a worktree's pull request or issue with `gh` at most once every 10 minutes per worktree, counted across the desktop app and every command and hook, and each lookup SHALL have a time limit of 10 seconds per lookup, and SHALL NOT look up a link Orca already has. A failed lookup SHALL be treated as no link.

#### Scenario: Repeated checks
- **WHEN** the desktop app checks its projects every few seconds and a pushed worktree has no pull request
- **THEN** `gh` is asked about that worktree's branch at most once every 10 minutes

#### Scenario: Repeated hooks
- **WHEN** Claude Code's hooks sync a pushed worktree with no pull request on every prompt and every finished turn for an hour
- **THEN** `gh` is asked about that worktree's branch at most six times

### Requirement: When Taxilane syncs a worktree to Orca
Taxilane SHALL sync the worktrees Orca lists on the desktop app's periodic check while Orca is running, the worktree it opens with "Open in Orca" or `taxilane open --orca`, the worktree `taxilane hook orca setup` provisions, the worktree of a Claude Code session after each `taxilane hook agent-state`, and the worktrees `taxilane orca sync` names. Syncing SHALL NOT start Orca, change a repository's visibility in Orca or act on a worktree Orca doesn't list.

#### Scenario: Orca not running
- **WHEN** Orca is installed but its desktop app isn't running during the desktop app's periodic check
- **THEN** Taxilane doesn't start Orca and doesn't sync anything

#### Scenario: Opening from the command line
- **WHEN** `taxilane open TASK-123 --orca` opens a worktree in Orca
- **THEN** the worktree's status, comment and links are synced before the command ends

#### Scenario: A worktree created from Orca
- **WHEN** Orca runs `taxilane hook orca setup` for a worktree it has just created
- **THEN** after provisioning, Taxilane syncs that worktree's status and comment in Orca

### Requirement: A failed sync never fails the action
A sync that fails, because Orca's command fails, answers late or doesn't list the worktree, SHALL NOT fail or delay the action that triggered it beyond the sync's own time limit, and SHALL NOT be reported as an error of that action. The command line SHALL print a one-line warning on standard error; the desktop app SHALL ignore it and retry on its next check.

#### Scenario: Orca rejects the update
- **WHEN** `taxilane open TASK-123 --orca` opens the worktree but `orca worktree set` fails
- **THEN** the command still exits with success and prints a warning naming the worktree on standard error

### Requirement: Read the ports Orca sees each worktree listen on
When Orca is running, the system SHALL read the listening ports Orca ties to a workspace, matched to Taxilane's worktrees by path, each with its port number, the process listening and the address a dev server printed in an Orca terminal when Orca saw one. A port Orca reports more than once for the same worktree SHALL count once. Listeners Orca doesn't tie to a workspace SHALL be ignored.

#### Scenario: Dev server in a worktree
- **WHEN** a Python server listens on 127.0.0.1:8765 from a worktree's folder and printed `http://127.0.0.1:8765` in an Orca terminal
- **THEN** the worktree's observed ports are 8765, by `Python`, at `http://127.0.0.1:8765`

#### Scenario: Port on IPv4 and IPv6
- **WHEN** Orca reports port 5580 twice for the same worktree
- **THEN** the worktree's observed ports list 5580 once

#### Scenario: Worktree shown but not created by Orca
- **WHEN** a worktree created by Taxilane is visible in Orca and a process in its folder listens on port 10004
- **THEN** the worktree's observed ports include 10004

### Requirement: Reading Orca's ports doesn't slow the list
Reading the ports from Orca SHALL run at most once per check for all worktrees. It SHALL run nothing when Orca isn't installed and SHALL NOT start Orca. After a failed read it SHALL wait at least 30 seconds before trying again, and a failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Orca not running
- **WHEN** Orca is installed but its app isn't running
- **THEN** no worktree has observed ports, Orca isn't started, and nothing reports an error

#### Scenario: Failed read
- **WHEN** reading the ports from Orca fails
- **THEN** no worktree has observed ports, and Orca isn't asked for them again for at least 30 seconds

### Requirement: Find a live Claude that Orca doesn't report
When none of a workspace's Orca terminals reports an agent, opening it in Orca SHALL look in Claude Code's session registry for a live session in the workspace's folder whose process runs in one of those terminals. It SHALL focus that terminal and report `focused` with the session's name, and SHALL NOT start another agent. It SHALL prefer the session with the expected name, then the most recently started one.

#### Scenario: Orca lost track of the agent
- **WHEN** the user opens in Orca a worktree whose terminal runs a live Claude session named `main-repo-task-123`, but Orca reports no agent in any of its terminals
- **THEN** that terminal is focused, the result is `focused` with `session_name` `main-repo-task-123`, and no terminal is created

#### Scenario: Session outside Orca
- **WHEN** a live Claude session runs in the worktree's folder but not in any of the worktree's Orca terminals, for example in another terminal app
- **THEN** a new Orca terminal runs the agent command as in a fresh open

#### Scenario: Terminal unknown
- **WHEN** the terminal a live session runs in can't be determined, for example because the system doesn't expose another process's environment
- **THEN** a new Orca terminal runs the agent command as in a fresh open

#### Scenario: Multirepo agent
- **WHEN** the user opens the multirepo agent in Orca and its folder's terminal runs a live Claude session that Orca doesn't report
- **THEN** that terminal is focused and no other agent is started

### Requirement: Show a started emulator in Orca's emulator view
When Taxilane starts a worktree's emulator, from the command line or the desktop app, and that worktree is open in a running Orca, Taxilane SHALL show the emulator in the worktree's emulator view in Orca, with that emulator selected, unless the worktree's iOS simulator is running too. It SHALL do so whether the start launched the emulator or found it already running.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists, and its emulator `emulator-5556` boots
- **THEN** the worktree's emulator view in Orca shows `emulator-5556` with live video

#### Scenario: Already running
- **WHEN** the worktree's emulator is already running and the user starts it again
- **THEN** Orca's emulator view shows it again, reusing the view it already had, without a second one

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's emulator from its detail or from the machine view's Android emulators, and Orca lists that worktree
- **THEN** the emulator is shown in that worktree's emulator view in Orca

#### Scenario: Another worktree is active in Orca
- **WHEN** the emulator starts while Orca shows a different worktree
- **THEN** the emulator is shown in its own worktree's view and Orca keeps showing the worktree it was showing

### Requirement: Showing the emulator in Orca never gets in the way
Showing an emulator in Orca SHALL be best effort: Taxilane SHALL NOT start Orca for it, SHALL NOT try when Orca isn't installed, isn't running or doesn't list the worktree, and a failure to show it SHALL NOT fail the emulator's start or the open, nor change the emulator.

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's emulator while Orca is installed but not running
- **THEN** the emulator starts, Orca isn't started and no Orca command is run besides its status

#### Scenario: Worktree not in Orca
- **WHEN** Orca is running but doesn't list the worktree
- **THEN** the emulator starts and nothing is shown in Orca

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the emulator fails
- **THEN** the start still succeeds and the emulator keeps running

### Requirement: Report whether the emulator was shown in Orca
`taxilane emulator start` SHALL say on standard error, after the start, when the emulator was shown in Orca, when showing it was skipped because the worktree's simulator is running too, and when showing it failed, with Orca's message, and say nothing about Orca otherwise. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows `emulator-5556` in Orca
- **THEN** standard error says it's shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the emulator fails with a message
- **THEN** standard error says the emulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane emulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

### Requirement: Show the running emulator when opening a worktree in Orca
Opening a worktree in Orca, from the command line, the desktop app or a group, SHALL show the worktree's running emulator or booted simulator in its emulator view, when its repository declares that device's provider, before the agent's terminal is started or focused. When both run it SHALL show neither. It SHALL NOT start a stopped device, and failing to show one SHALL NOT fail the open.

#### Scenario: Emulator running
- **WHEN** the user opens in Orca a worktree whose emulator `emulator-5556` is running
- **THEN** Orca's emulator view of the worktree shows `emulator-5556`, and the agent's terminal is the one in front

#### Scenario: Simulator booted
- **WHEN** the user opens in Orca a worktree whose simulator is booted
- **THEN** Orca's emulator view of the worktree shows that simulator, and the agent's terminal is the one in front

#### Scenario: Emulator stopped
- **WHEN** the worktree's emulator and simulator aren't running or were never acquired
- **THEN** the worktree opens as before and no device is started or shown

#### Scenario: Reported by the command line
- **WHEN** `taxilane open TASK-123 --orca --json` shows `emulator-5556`
- **THEN** the JSON has `"emulator": "emulator-5556"`, `"simulator": null` and `"devicesSkipped": false`; `emulator` or `simulator` is `null` when that device wasn't shown

### Requirement: Stopping the emulator needs nothing from Orca
Stopping or releasing a worktree's emulator SHALL NOT run any Orca command. Orca's stream of that emulator ends when the emulator exits, and starting the emulator again SHALL show it live in the same view.

#### Scenario: Stop while shown
- **WHEN** the user stops a worktree emulator that Orca shows
- **THEN** the emulator exits and no Orca command runs

#### Scenario: Start again
- **WHEN** the user starts that emulator again while the worktree is open in Orca
- **THEN** Orca's emulator view shows it live again

### Requirement: Show a started simulator in Orca's emulator view
When Taxilane starts a worktree's iOS simulator, from the command line or the desktop app, and that worktree is open in a running Orca, Taxilane SHALL show the simulator in the worktree's emulator view in Orca, with that simulator selected. It SHALL do so whether the start booted the simulator or found it already booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the start nor changes the simulator.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists, and its simulator boots
- **THEN** the worktree's emulator view in Orca shows that simulator with live video

#### Scenario: Already booted
- **WHEN** the worktree's simulator is already booted and the user starts it again
- **THEN** Orca's emulator view shows it again, without a second view

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's simulator from its detail or from the machine view's iOS simulators, and Orca lists that worktree
- **THEN** the simulator is shown in that worktree's emulator view in Orca

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's simulator while Orca is installed but not running
- **THEN** the simulator boots, Orca isn't started and no Orca command is run besides its status

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the simulator fails
- **THEN** the start still succeeds and the simulator stays booted

### Requirement: Report whether the simulator was shown in Orca
`taxilane simulator start` SHALL say on standard error, after the start, when the simulator was shown in Orca, when showing it was skipped because the worktree's emulator is running too, and when showing it failed, with Orca's message, and say nothing about Orca otherwise. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows the simulator in Orca
- **THEN** standard error says its UDID is shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the simulator fails with a message
- **THEN** standard error says the simulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane simulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

### Requirement: Show neither device when both run
Orca's emulator view shows one device per worktree and shuts down the iOS simulator it was showing when another device is shown in that worktree. So, when a worktree's emulator and its simulator are both running, Taxilane SHALL NOT show either of them in Orca: not after starting one of them, and not when opening the worktree in Orca. The start and the open SHALL still succeed, and the command line SHALL say why nothing was shown.

#### Scenario: Emulator started while the simulator runs
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists and whose simulator is booted
- **THEN** the emulator starts, nothing is shown in Orca, the simulator stays booted, standard error says the emulator wasn't shown because the worktree's simulator is running too, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Simulator started while the emulator runs
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists and whose emulator is running
- **THEN** the simulator boots, nothing is shown in Orca, standard error says the simulator wasn't shown because the worktree's emulator is running too, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Opened with both running
- **WHEN** the user opens in Orca a worktree whose emulator and simulator are both running
- **THEN** the worktree opens, no device is shown in its emulator view, the command line says why, and `taxilane open TASK-123 --orca --json` has `"emulator": null`, `"simulator": null` and `"devicesSkipped": true`

#### Scenario: Only one device running
- **WHEN** a worktree whose repository declares both providers has only its simulator booted
- **THEN** the simulator is shown in Orca as if the repository declared only the simulator provider

### Requirement: Stopping the simulator needs nothing from Orca
Stopping or releasing a worktree's simulator SHALL NOT run any Orca command. Orca's stream of that simulator ends when the simulator shuts down, and starting the simulator again SHALL show it live in the same view.

#### Scenario: Stop while shown
- **WHEN** the user stops a worktree simulator that Orca shows
- **THEN** the simulator shuts down and no Orca command runs

#### Scenario: Start again
- **WHEN** the user starts that simulator again while the worktree is open in Orca
- **THEN** Orca's emulator view shows it live again

### Requirement: Show an acquired Android physical device in Orca's emulator view
When a worktree acquires an Android physical device that is connected, and the worktree is open in a running Orca, Taxilane SHALL show that device in the worktree's emulator view in Orca, with it selected, unless the worktree's iOS simulator is booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the acquisition nor changes the device.

#### Scenario: Worktree open in Orca
- **WHEN** an agent runs `taxilane device acquire --android` in a worktree that Orca lists, and gets the Pixel 8
- **THEN** the worktree's emulator view in Orca shows the Pixel 8 with live video

#### Scenario: Simulator booted
- **WHEN** the worktree's simulator is booted and it acquires the Pixel 8
- **THEN** nothing is shown in Orca and the simulator stays booted

#### Scenario: Orca closed
- **WHEN** the worktree acquires the Pixel 8 while Orca isn't running
- **THEN** the acquisition succeeds and no Orca command runs besides its status

### Requirement: Report whether the physical device was shown in Orca
`taxilane device acquire` SHALL say on standard error when the device was shown in Orca, when it was skipped because the worktree's simulator is booted, when it isn't shown because Orca can't show an iOS physical device, and when showing it failed, with Orca's message. Its standard output SHALL stay unchanged. With `--json`, it SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `unsupported` or `failed`.

#### Scenario: iOS device
- **WHEN** a worktree open in Orca acquires an iPhone
- **THEN** standard error says Orca can't show a physical iPhone, and `--json` reports `"orcaView": "unsupported"`

#### Scenario: Failed
- **WHEN** Orca's command to show the Pixel 8 fails with a message
- **THEN** standard error says the device couldn't be shown in Orca, with that message, and the command exits with code 0

### Requirement: Show the held physical device when opening a worktree in Orca
Opening a worktree in Orca SHALL show the connected Android physical device the worktree holds in its emulator view, in place of its running emulator, unless its simulator is booted. It SHALL NOT acquire a device, and failing to show it SHALL NOT fail the open. `taxilane open --orca --json` SHALL report it as `physicalDevice`, `null` when none was shown.

#### Scenario: Holds the Pixel 8
- **WHEN** the user opens in Orca a worktree that holds the connected Pixel 8 and whose emulator is stopped
- **THEN** Orca's emulator view shows the Pixel 8 and `--json` has `"physicalDevice"` with its serial

#### Scenario: Pixel 8 and emulator both running
- **WHEN** the worktree holds the connected Pixel 8 and its emulator runs
- **THEN** the Pixel 8 is shown, the emulator keeps running, and `--json` has `"emulator": null`

### Requirement: Sync Orca's board from Claude Code's hooks
After `taxilane hook agent-state` records a Claude Code session's state, when the session runs in a non-main worktree of a repository and Orca is installed, Taxilane SHALL sync that worktree's board status, comment and links in Orca in a separate process, and the hook SHALL return without waiting for it. A sync that fails SHALL NOT change the hook's output or exit code.

#### Scenario: The agent finishes its turn with the desktop app closed
- **WHEN** Orca is running, Taxilane's desktop app isn't, and Claude Code's Stop hook fires in worktree TASK-123 after its agent pushed the branch
- **THEN** the hook exits right away and, shortly after, TASK-123's card in Orca shows the status, comment and pull request link for its new state

### Requirement: No sync from hooks where there's no card
`taxilane hook agent-state` SHALL NOT start a sync for the main worktree, a multirepo folder, a directory outside a repository, or when Orca isn't installed.

#### Scenario: Orca isn't installed
- **WHEN** Claude Code's UserPromptSubmit hook fires in a worktree and Orca isn't installed
- **THEN** the hook records the session's state and starts no sync

#### Scenario: Main worktree
- **WHEN** Claude Code's Stop hook fires in a repository's main worktree
- **THEN** the hook starts no sync

### Requirement: Sync Orca's board from the command line
`taxilane orca sync [<target>]` SHALL sync the board status, comment and links of the worktree the target names, or of every worktree of the current project without a target, by the same rules as the desktop app, without the desktop app running. When Orca isn't installed or isn't running, it SHALL NOT start Orca.

#### Scenario: Catching up after a merge on GitHub
- **WHEN** worktree TASK-123's pull request was merged on GitHub, Orca is running and its card shows `in-review`
- **THEN** `taxilane orca sync TASK-123` moves the card to `completed`, prints `updated <path> in Orca` and exits with `0`

#### Scenario: Every worktree of the project
- **WHEN** `taxilane orca sync` runs in a project with three worktrees, one of them already in step in Orca and one not listed by Orca
- **THEN** it updates only the remaining worktree and prints one line for it

### Requirement: What `taxilane orca sync` reports
`taxilane orca sync` SHALL print `updated <path> in Orca` for each worktree whose card it changed and a one-line warning on standard error for each one it couldn't update, and SHALL say on standard error when Orca isn't running. It SHALL exit with `1` when Orca isn't running or any update failed, and `0` otherwise. With `--json`, it SHALL print whether Orca is running, the worktrees updated and the failures.

#### Scenario: Orca not running
- **WHEN** `taxilane orca sync` runs while Orca's desktop app isn't running
- **THEN** it doesn't start Orca, prints that Orca isn't running on standard error and exits with `1`

### Requirement: Concurrent syncs keep what each remembers
Syncs that run at the same time SHALL keep every board status and lookup time each of them remembers.

#### Scenario: Two sessions sync at once
- **WHEN** the hooks of two sessions in worktrees TASK-1 and TASK-2 sync at the same time and each writes a board status
- **THEN** Taxilane remembers the status it wrote for both worktrees
