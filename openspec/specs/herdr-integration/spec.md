# herdr-integration Specification

## Purpose
Connects Taxilane with Herdr, the terminal multiplexer for AI agents: Taxilane worktrees open in Herdr grouped under their repository with their environment and agent, and worktrees created from Herdr by mistake are still provisioned and flagged.

## Requirements

### Requirement: Open a worktree in Herdr from the desktop app
When Herdr is installed, the worktree's detail, its row's context menu, the command palette, the tray and the menu bar SHALL offer an "Open in Herdr" action, as the primary action when Herdr is the default runner and in "Open with…" otherwise, that opens the worktree in Herdr as a worktree of its repository, grouped under the repository's space, focused, with a single pane in the worktree whose shell has the worktree's environment, and runs the project's agent launch command in that pane.

#### Scenario: Worktree with an environment
- **WHEN** the user opens in Herdr a worktree whose repository declares `env` or a provider that adds variables (e.g. the emulator provider)
- **THEN** a focused Herdr workspace opens in the worktree under the repository's space, its shell has every variable `taxilane env` prints for that worktree (e.g. `PORT`, `ANDROID_SERIAL`), and the agent command runs in it with those variables

#### Scenario: Worktree without an environment
- **WHEN** the repository declares no environment
- **THEN** the workspace opens in the worktree under the repository's space and runs the agent command, with no extra variables

#### Scenario: Agent command
- **WHEN** the project's agent launch configuration resolves to `claude`, or to `headroom wrap claude` with Headroom turned on
- **THEN** that is the command run in the workspace, the same one the copied launch command uses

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
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing pane is kept

#### Scenario: Several panes
- **WHEN** the workspace has two or more panes and none has a live agent
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing panes are kept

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

### Requirement: Report why a worktree can't be opened in Herdr
The "Open in Herdr" action SHALL show a message instead of failing silently when Herdr isn't installed or its command fails, and SHALL NOT change the worktree in either case.

#### Scenario: Herdr not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the app shows that Herdr isn't installed, with a link to herdr.dev

#### Scenario: Herdr not running or failing
- **WHEN** the `herdr` command exits with an error, e.g. because no Herdr server is running
- **THEN** the app shows that the worktree couldn't be opened in Herdr, with Herdr's error message

### Requirement: Ship a Herdr plugin for worktrees created from Herdr
The repository SHALL ship a Herdr plugin manifest in `integrations/herdr/`, installable with `herdr plugin install CiroFeliu/Taxilane/integrations/herdr`, that declares support for macOS, Linux and Windows and runs `taxilane hook herdr` on Herdr's `worktree.created` and `worktree.removed` events, passing it as an argument list without a shell.

#### Scenario: Plugin installed
- **WHEN** the user installs the plugin and Herdr creates a worktree (from its UI, `herdr worktree create` or its socket API)
- **THEN** Herdr runs `taxilane hook herdr` with the event in its environment

#### Scenario: Worktree removed from Herdr
- **WHEN** the plugin is installed and Herdr removes a worktree (from its UI, `herdr worktree remove` or its socket API)
- **THEN** Herdr runs `taxilane hook herdr` with the `worktree.removed` event in its environment

#### Scenario: Manifest accepted by Herdr
- **WHEN** the manifest is linked with `herdr plugin link integrations/herdr`
- **THEN** Herdr links it without errors or warnings and lists its `worktree.created` and `worktree.removed` hooks

### Requirement: Provision worktrees for Herdr's worktree.created event
`taxilane hook herdr` SHALL read the event name from `HERDR_PLUGIN_EVENT` and its JSON from `HERDR_PLUGIN_EVENT_JSON` and, for `worktree.created`, provision the worktree at the event's `data.worktree.path` like `taxilane provision <path>`, printing each copied file's relative path.

#### Scenario: Worktree created by Herdr
- **WHEN** the hook runs with `HERDR_PLUGIN_EVENT=worktree.created` and an event whose `data.worktree.path` is a linked worktree of a repository
- **THEN** that worktree gets the files declared by `.taxilane.json`, `.worktreeinclude` and the repository's Taxilane project, its ports are reserved, its `envFile` is written, and the command exits with code 0

#### Scenario: Repository without Taxilane configuration
- **WHEN** the worktree's repository has no `.taxilane.json`, no `.worktreeinclude` and no Taxilane project
- **THEN** nothing is copied and the command exits with code 0

#### Scenario: Other event
- **WHEN** the hook runs with an event other than `worktree.created` and `worktree.removed`
- **THEN** it does nothing and exits with code 0

#### Scenario: Missing or invalid event
- **WHEN** `HERDR_PLUGIN_EVENT` or `HERDR_PLUGIN_EVENT_JSON` is missing, the JSON is invalid or it has no `data.worktree.path`
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Provisioning fails
- **WHEN** provisioning fails, e.g. because `.taxilane.json` is unreadable or the path isn't a worktree of its repository
- **THEN** the error is printed on standard error, where Herdr's plugin log keeps it, and the command exits with code 1

### Requirement: Flag worktrees created from Herdr outside the worktrees folder
After provisioning, when the repository has a Taxilane project and the worktree isn't inside the project's worktrees folder, `taxilane hook herdr` SHALL show a Herdr notification naming the worktree and the project's worktrees folder and recommending creating worktrees from Taxilane, and SHALL still exit with code 0.

#### Scenario: Created in Herdr's folder
- **WHEN** Herdr creates `~/.herdr/worktrees/main-repo/feature-task-7` for a repository whose Taxilane project keeps worktrees in `~/projects`
- **THEN** the worktree is provisioned and Herdr shows a notification saying it's outside `~/projects` and that new worktrees should be created from Taxilane

#### Scenario: Inside the worktrees folder or without a project
- **WHEN** the worktree is inside the project's worktrees folder, or the repository has no Taxilane project
- **THEN** no notification is shown

#### Scenario: Notification fails
- **WHEN** Herdr can't show the notification
- **THEN** the failure is noted on standard error and the command still exits with code 0

### Requirement: Close the Herdr workspace of a removed worktree
Every Taxilane removal path (the desktop app's remove action and "Clean up", `taxilane remove`, `taxilane clean --yes` and `taxilane hook worktree-remove`) SHALL close the Herdr workspace of each worktree it actually removes, looking the workspace up before removing and closing it only after the removal succeeds.

#### Scenario: Worktree open in Herdr
- **WHEN** the user removes a worktree that Herdr has open
- **THEN** the worktree is removed and its Herdr workspace is closed

#### Scenario: Cleanup with several worktrees open in Herdr
- **WHEN** `taxilane clean --yes` or the desktop "Clean up" removes two worktrees open in Herdr and prunes a missing one that Herdr also has open
- **THEN** the three Herdr workspaces are closed

#### Scenario: Removal fails
- **WHEN** removing a worktree open in Herdr fails, e.g. because it has uncommitted changes and isn't forced
- **THEN** its Herdr workspace stays open

#### Scenario: Claude Code removes the worktree
- **WHEN** `taxilane hook worktree-remove` removes a worktree that Herdr has open
- **THEN** its Herdr workspace is closed

#### Scenario: Folder locked by Herdr's shells
- **WHEN** removing a worktree that Herdr has open fails because the folder can't be deleted (permission denied, busy or used by another process)
- **THEN** its Herdr workspace is closed, the removal is retried once and succeeds, and the workspace isn't closed a second time

#### Scenario: Panes in another workspace
- **WHEN** the removal is blocked by the folder being locked and a Herdr pane outside the worktree's workspace, such as one in the repository's workspace, has its directory inside the worktree
- **THEN** that pane is closed individually before the retry and the other panes of its workspace stay open

#### Scenario: Locked without Herdr
- **WHEN** the folder is locked but Herdr isn't installed, isn't running or has nothing open in the worktree
- **THEN** nothing is closed and the removal fails with the folder-in-use error

#### Scenario: Another failure
- **WHEN** the removal fails for a reason other than a locked folder
- **THEN** no Herdr workspace or pane is closed

### Requirement: Herdr never blocks a removal
A removal SHALL behave as before when Herdr isn't installed, isn't running or doesn't have the worktree open, with no Herdr message; when closing the workspace fails, the removal SHALL still succeed and a warning SHALL name the worktree and Herdr's error.

#### Scenario: Herdr not available
- **WHEN** a worktree is removed while Herdr isn't installed, its server isn't running or it doesn't have the worktree open
- **THEN** the removal behaves as before and no Herdr message is shown

#### Scenario: Closing fails
- **WHEN** the worktree is removed but `herdr workspace close` fails
- **THEN** the removal is reported as done, the desktop app shows a warning with Herdr's message, and the command line prints it on standard error without changing the exit code

### Requirement: Warn before closing Herdr workspaces
Before the user confirms a removal, Taxilane SHALL say which of the worktrees to remove are open in Herdr and that their workspace, and the agent running there, will be closed. The lookup SHALL NOT delay or block the confirmation.

#### Scenario: Remove dialog
- **WHEN** the user opens the remove dialog of a worktree that Herdr has open
- **THEN** the dialog says that its Herdr workspace and the agent in it will be closed

#### Scenario: Cleanup dialog
- **WHEN** the user opens the "Clean up" dialog and one of the listed worktrees is open in Herdr
- **THEN** that worktree is marked as open in Herdr, with the same notice

#### Scenario: Worktree not open in Herdr
- **WHEN** the worktree isn't open in Herdr, or Herdr can't be reached
- **THEN** the dialog shows no Herdr notice and works as before

#### Scenario: Cleanup dry run
- **WHEN** the user runs `taxilane clean` without `--yes` and a candidate is open in Herdr
- **THEN** the output includes `would close Herdr workspace of <path>` for it

### Requirement: Delete the branch of worktrees removed from Herdr
For Herdr's `worktree.removed` event, `taxilane hook herdr` SHALL read the removed worktree's `data.worktree.path` and `data.worktree.branch`, find its repository from `data.workspace.worktree.repo_root` or else from the Taxilane project whose worktrees folder contains the path, and, when that repository has a Taxilane project, delete the branch only if it is merged into the project's main branch, keeping it otherwise.

#### Scenario: Merged branch
- **WHEN** Herdr removes a worktree of a repository with a Taxilane project and its branch is merged into the main branch
- **THEN** the branch is deleted and the command exits with code 0

#### Scenario: Unmerged branch
- **WHEN** the removed worktree's branch has commits that aren't merged into the main branch, even if it is merged into its upstream
- **THEN** the branch is kept, a note saying so goes to standard error, and the command exits with code 0

#### Scenario: Repository without a Taxilane project
- **WHEN** the removed worktree's repository has no Taxilane project
- **THEN** no branch is deleted and the command exits with code 0

#### Scenario: Detached worktree
- **WHEN** the event has no `data.worktree.branch`
- **THEN** nothing is deleted and the command exits with code 0

#### Scenario: Repository can't be found
- **WHEN** the event has no `data.workspace.worktree.repo_root` and no Taxilane project's worktrees folder contains the path
- **THEN** a note goes to standard error and the command exits with code 0

#### Scenario: Missing path
- **WHEN** the `worktree.removed` event has no `data.worktree.path`
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Removal started from Taxilane
- **WHEN** Taxilane removes a worktree and closes its Herdr workspace
- **THEN** Herdr emits no `worktree.removed` event and the hook doesn't run

### Requirement: Focus the worktree's agent in Herdr
When Herdr reports an agent in a worktree, the worktree's "Open in Herdr" action SHALL focus that agent's pane instead of opening or focusing the workspace, and SHALL NOT type anything into it.

#### Scenario: Agent pane focused
- **WHEN** Herdr reports a blocked `claude` agent in a worktree and the user activates "Open in Herdr"
- **THEN** Herdr focuses that agent's pane

### Requirement: Reading Herdr's agents doesn't slow the list
Reading agents from Herdr SHALL run at most once per check for all projects, SHALL run nothing when Herdr isn't installed, and after a failed read SHALL wait at least 30 seconds before trying again. A failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Server stopped
- **WHEN** Herdr's server isn't running during several consecutive checks
- **THEN** Taxilane runs `herdr` at most once every 30 seconds and shows agents without states meanwhile

### Requirement: Open a worktree in Herdr from the command line
`taxilane open <target> --herdr`, or `taxilane open <target>` without a runner flag when Herdr is the runner in use, SHALL open the worktree in Herdr with the same workspace, environment and agent command as the desktop app's "Open in Herdr", SHALL reuse an existing workspace as that action does (focusing a live agent, or starting one in the workspace's idle pane or in a new pane when there's none).

#### Scenario: Worktree with an environment
- **WHEN** the user runs `taxilane open TASK-123 --herdr` and the repository declares `env`
- **THEN** the workspace's shell has every variable `taxilane env` prints for that worktree and the agent command runs with them

#### Scenario: Herdr in use without a flag
- **WHEN** Herdr is the runner in use and the user runs `taxilane open TASK-123`
- **THEN** the worktree opens in Herdr as with `taxilane open TASK-123 --herdr`

#### Scenario: Herdr not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the error says Herdr isn't installed, names herdr.dev, and the command exits with code 1

#### Scenario: Workspace left without an agent
- **WHEN** the user runs `taxilane new TASK-123`, then `taxilane open TASK-123 --herdr`, quits the agent inside its pane, and runs `taxilane open TASK-123 --herdr` again
- **THEN** the second run starts the agent again in that same pane, the workspace still has a single pane, and the output names that pane

### Requirement: Verify the agent started in Herdr
Every time Taxilane types an agent launch command into a Herdr pane, it SHALL wait up to 10 seconds for Herdr to report an agent status other than `unknown` in that pane. When the time runs out, the open SHALL fail with an error naming the pane and the agent command, and the pane SHALL be left open. When the pane's recent output says the current directory no longer exists, the error SHALL say the pane's shell lost its folder and suggest running `cd` to it.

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

### Requirement: Report the Herdr outcome in the desktop app
The desktop app SHALL tell apart, after "Open in Herdr", that the worktree was opened with its agent, that its agent was started in its already open workspace, and that its live agent was focused, in English and Spanish, and SHALL show an agent that didn't start as an error naming the pane and the command.

#### Scenario: Agent started in an open workspace
- **WHEN** "Open in Herdr" starts the agent in the worktree's already open workspace
- **THEN** the confirmation says the agent was started in the existing workspace, not that it was already open

#### Scenario: Agent didn't start
- **WHEN** Herdr doesn't detect the agent in time
- **THEN** the worktree shows the error with the pane and the command as technical details

### Requirement: Start the agent in the open workspace's idle pane
When the worktree's open Herdr workspace has no live agent and a single pane, in the worktree, whose shell Herdr reports at its prompt with no other process in the foreground, the "Open in Herdr" action SHALL run the agent launch command in that pane.

#### Scenario: Idle pane reused
- **WHEN** the user opens in Herdr a worktree Herdr already has open with a single pane in the worktree, after quitting the agent that ran in it, and that pane's shell is back at its prompt
- **THEN** no workspace or pane is created and the agent launch command runs in that pane

### Requirement: Add a pane to the open workspace
When the worktree's open Herdr workspace has no live agent and no idle pane to reuse, the "Open in Herdr" action SHALL add a pane to that workspace in the worktree, with the same environment and agent launch command as a fresh open.

#### Scenario: Program in the foreground
- **WHEN** the workspace's only pane has no live agent but runs a program in the foreground, e.g. a dev server
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing pane is kept

#### Scenario: Two or more panes
- **WHEN** the workspace has two or more panes and none has a live agent
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing panes are kept

#### Scenario: Only pane in another folder
- **WHEN** the workspace's only pane has no live agent and its shell is in a folder other than the worktree
- **THEN** a new pane opens in that workspace in the worktree with the worktree's environment and runs the agent launch command, and the existing pane is kept

#### Scenario: Pane processes unknown
- **WHEN** Herdr can't report what runs in the workspace's only pane, e.g. because its version lacks that information
- **THEN** a new pane opens in that workspace as when the pane runs a program, and the open doesn't fail because of it

### Requirement: Close Herdr's shells that lock a worktree's folder
When Git can't complete a removal because the worktree's folder is locked by a process (for example, on Windows, a shell Herdr has open in it), Taxilane SHALL close the worktree's Herdr workspace and every Herdr pane whose directory is inside the worktree, and retry the removal once. It SHALL NOT close anything for any other failure.

#### Scenario: Locked by Herdr's shells
- **WHEN** removing a worktree that Herdr has open fails because the folder can't be deleted (permission denied, busy or used by another process)
- **THEN** its Herdr workspace is closed, the removal is retried once and succeeds, and the workspace isn't closed a second time

#### Scenario: Pane of another workspace inside the worktree
- **WHEN** the removal is blocked by the folder being locked and a Herdr pane outside the worktree's workspace, such as one in the repository's workspace, has its directory inside the worktree
- **THEN** that pane is closed individually before the retry and the other panes of its workspace stay open

#### Scenario: Failure other than a locked folder
- **WHEN** the removal fails for a reason other than a locked folder
- **THEN** no Herdr workspace or pane is closed

### Requirement: Report why opening in Herdr failed
`taxilane open --herdr`, and `taxilane open` when Herdr is the runner in use, SHALL report on standard error, with exit code 1, that Herdr isn't installed, that its command failed, or that the agent didn't start.

#### Scenario: Not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the error says Herdr isn't installed, names herdr.dev, and the command exits with code 1

#### Scenario: Herdr's command fails
- **WHEN** the `herdr` command that opens the workspace exits with an error
- **THEN** the error says Herdr's command failed and the command exits with code 1

#### Scenario: Agent didn't start
- **WHEN** the workspace opens but the agent doesn't start in it
- **THEN** the error says the agent didn't start and the command exits with code 1

### Requirement: Change into the folder before starting the agent
Every agent launch command Taxilane types into a Herdr pane SHALL first change into the folder the agent is opened for, by its absolute path, quoted for the pane's shell, and SHALL run the agent only if that succeeds: `cd -- '<folder>' && <command>` on macOS and Linux, and `Set-Location -LiteralPath '<folder>' -ErrorAction Stop; <command>` on Windows. This SHALL apply to worktrees, group members and the multirepo agent, from the command line and the desktop app.

#### Scenario: Shell whose folder was remounted
- **WHEN** the worktree's idle pane was created before the volume holding the worktrees was mounted again, and the user runs `taxilane open TASK-123 --herdr`
- **THEN** the command typed into the pane is `cd -- '<worktree>' && claude -n <name>`, the shell finds the worktree again and the agent starts

#### Scenario: Path with spaces and quotes
- **WHEN** the worktree's path is `/home/dev/projects/it's a TASK-123`
- **THEN** the typed command starts with `cd -- '/home/dev/projects/it'\''s a TASK-123' && ` on macOS and Linux, and with `Set-Location -LiteralPath '/home/dev/projects/it''s a TASK-123' -ErrorAction Stop; ` on Windows

### Requirement: Replace a pane whose shell lost its folder
Before reusing the worktree's idle pane, Taxilane SHALL read its shell's current directory from `herdr pane process-info`. When Herdr lists the shell without one, or in a folder other than the worktree, Taxilane SHALL add a pane in the worktree as when the pane runs a program, close the stale pane and run the agent in the new pane. When Herdr doesn't list the shell's process, it SHALL reuse the pane as before.

#### Scenario: Shell without a current directory
- **WHEN** Herdr lists the idle pane's shell without `cwd`, e.g. because the worktree's folder was deleted and recreated at the same path
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell in another folder
- **WHEN** Herdr lists the idle pane's shell with a `cwd` other than the worktree
- **THEN** a new pane opens in the worktree, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell process not listed
- **WHEN** Herdr's process information doesn't list the pane's shell among its foreground processes
- **THEN** the agent launch command runs in that pane and no pane is created or closed
