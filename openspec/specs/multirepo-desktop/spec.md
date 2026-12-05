# multirepo-desktop Specification

## Purpose
Shows multirepos and their groups in the desktop app, and lets the user add and configure a multirepo and create a change across several repositories without the command line, writing the same declaration as `taxilane multirepo`.

## Requirements

### Requirement: Multirepo folder in the sidebar
The sidebar SHALL show each known multirepo as a collapsible folder named with its display name, containing its repositories' projects, with its collapsed state remembered across restarts. Selecting the multirepo SHALL open the multirepo view, titled with the same name, and selecting one of its projects that project's usual view.

#### Scenario: Multirepo listed
- **WHEN** the multirepo `product` has `app`, `api` and `docs`, the project `tools` belongs to no multirepo, and the user hasn't reordered the sidebar
- **THEN** the sidebar shows `▾ product` with `api`, `app` and `docs` inside, and `tools` at the top level, in alphabetical order

#### Scenario: Declared name
- **WHEN** the multirepo in `~/projects/product-workspace` declares `name` `Product`
- **THEN** the sidebar folder and the multirepo view's title read `Product`

#### Scenario: Open the multirepo view
- **WHEN** the user selects `product`
- **THEN** the content area shows the multirepo view of `product`

#### Scenario: Collapse
- **WHEN** the user collapses `product` and restarts the app
- **THEN** `product` is still collapsed

### Requirement: Multirepo activity in the sidebar
The multirepo's entry SHALL show the sum of its projects' active worktrees and the agent indicator when an agent runs in any of their worktrees, so the activity stays visible when the folder is collapsed.

#### Scenario: Agent in a repository of the multirepo
- **WHEN** `app` has two active worktrees and `api` one with an agent running
- **THEN** `product` shows 3 and the agent indicator

### Requirement: Multirepo view grouped by change
The multirepo view SHALL list its repositories' worktrees grouped by change by default: one group per group of the multirepo, then an "Ungrouped" block with the remaining worktrees. Rows SHALL be the usual worktree rows with the repository's alias in their first column. The view SHALL also offer grouping by state, and remember the chosen grouping.

#### Scenario: Grouped by change
- **WHEN** `product` has the groups `feature/TASK-1` (app, api) and `feature/TASK-2` (app, docs) and a loose `api` worktree
- **THEN** the view shows `TASK-1` with an `app` row and an `api` row, `TASK-2` with an `app` row and a `docs` row, and "Ungrouped" with the loose `api` row

#### Scenario: Grouped by state
- **WHEN** the user switches the multirepo view to group by state
- **THEN** its worktrees are grouped by state as in "Active", each row still showing its alias

### Requirement: Group header with a combined state
Each change group's header SHALL show as its title the group's branch without the prefix up to its last `/` (`TASK-12`), with the full branch as detail, its repositories' aliases and a combined state: "Merged" only when every worktree of the group is merged, and otherwise the most urgent state among its worktrees in the order of the worktree states.

#### Scenario: One worktree needs the user
- **WHEN** `app`'s worktree on `feature/TASK-1` is "Agent working" and `api`'s is "Waiting for you"
- **THEN** the header shows `TASK-1`, the detail `feature/TASK-1` and "Waiting for you"

#### Scenario: Agent working before unfinished work
- **WHEN** `app`'s worktree on `feature/TASK-1` is "Unfinished" and `api`'s is "Agent working"
- **THEN** the header shows "Agent working"

#### Scenario: Partly merged
- **WHEN** `app`'s worktree of the group is "Merged" and `api`'s is "Stopped"
- **THEN** the header shows "Stopped", not "Merged"

#### Scenario: All merged
- **WHEN** every worktree of the group is "Merged"
- **THEN** the header shows "Merged"

### Requirement: Group header actions
Each change group's header SHALL offer "Open all in <default runner>" as its button and, in its ⋯ menu, "Open all with…", "Add repository" and "Clean up group". Opening all SHALL work as `taxilane open <id> --herdr` or `--orca`, "Add repository" as `taxilane new <id> --repos <alias>`, and "Clean up group", enabled only for a cleanup candidate, SHALL be confirmed before removing the group as `taxilane clean --yes` would.

#### Scenario: Open all
- **WHEN** Herdr is the default runner and the user activates "Open all in Herdr" on `feature/TASK-1`
- **THEN** `app` and `api` open in Herdr under their repositories' spaces with their own environments and agents

#### Scenario: Open all in Orca
- **WHEN** the user activates "Orca" in "Open all with…" on `feature/TASK-1`
- **THEN** `app` and `api` open in Orca under their repositories with their own environments and agents, and the notice says, per repository, whether its agent was started or focused

#### Scenario: Open all in Orca with a failure
- **WHEN** `api`'s agent doesn't start in Orca in time
- **THEN** `app` is still opened and the view shows `api`'s error with the terminal and the command as technical details

#### Scenario: Add a repository to a group
- **WHEN** the user picks `docs` in "Add repository" of `feature/TASK-1`'s ⋯ menu
- **THEN** `docs`'s worktree is created on `feature/TASK-1` in `docs`'s project worktrees folder and appears in the group

#### Scenario: Group not ready to clean up
- **WHEN** `api`'s worktree of the group isn't merged
- **THEN** "Clean up group" is disabled and its reason says `api` isn't merged

#### Scenario: Clean up a group
- **WHEN** the user activates "Clean up group" on a candidate and confirms
- **THEN** its worktrees are removed and the dialog listed them and their Herdr workspaces before confirming, with the same option to delete merged branches as "Clean up"

#### Scenario: Clean up a group open in Orca
- **WHEN** a worktree of the candidate has Orca terminals
- **THEN** the dialog marks it as open in Orca and says its terminals and agents will be closed, and Orca not running leaves the dialog as before

#### Scenario: Long branch in the header
- **WHEN** a group's branch and repositories don't fit the header's second line
- **THEN** the line is truncated and its tooltip shows the full branch and repositories

### Requirement: Open the multirepo agent from the app
The multirepo view SHALL offer opening the multirepo agent in Herdr in its header's "More" (⋯) menu, as "Open multirepo agent in Herdr" when Herdr is the default runner or as "Herdr" under "Open multirepo agent with…" otherwise, which opens the multirepo agent as `taxilane open --herdr` does in the multirepo folder, and SHALL tell apart, in English and Spanish, that the agent was opened, started in its already open workspace, or focused.

#### Scenario: Open the multirepo agent
- **WHEN** the user activates it in `product`'s view
- **THEN** the multirepo agent's Herdr workspace opens in the multirepo folder, or its live agent is focused if open

#### Scenario: Open workspace without an agent
- **WHEN** the multirepo's Herdr workspace is open but has no live agent
- **THEN** the agent is started in that workspace, in its only pane when that pane is idle in the multirepo folder or in a new pane otherwise, and the notice says the agent was started, not that it was focused

#### Scenario: Agent doesn't start
- **WHEN** Herdr doesn't detect the multirepo agent in time
- **THEN** the view shows the error naming the pane and the command

### Requirement: Group tag in other views
In every view other than the multirepo view, the row of a worktree that belongs to a group SHALL show a tag with the group's title and the other repositories of the group (e.g. `TASK-12 · +api`), and activating the tag SHALL open the multirepo view with that group shown and selected. "Active" grouped by state SHALL NOT show the tag, since it lists the group as one change row whose child rows are its worktrees.

#### Scenario: Tag in a repository's view
- **WHEN** `app`'s view lists its worktree on `feature/TASK-12`, a group with `app` and `api`
- **THEN** the row shows `TASK-12 · +api`

#### Scenario: Follow the tag
- **WHEN** the user activates the tag
- **THEN** the multirepo view opens with that group expanded and scrolled into view

#### Scenario: No tag inside a change row
- **WHEN** "Active", grouped by state, shows the `TASK-12` change row expanded
- **THEN** its `app` and `api` child rows show no group tag

### Requirement: Add a multirepo from the app
The user SHALL be able to add a multirepo by dropping a folder on the sidebar or choosing it with "Add multirepo". Before confirming, the app SHALL list the Git repositories directly inside the folder, and any added from elsewhere, with their aliases, which already are projects, the proposed worktrees folder of each (optional) and the groups detected by branch. Confirming SHALL write the declaration as `taxilane multirepo init` and `add-repo` do, and approve it.

#### Scenario: Detected repositories
- **WHEN** the user drops `~/projects/product`, which contains `product-app`, `product-api`, `product-docs` and a folder `notes`
- **THEN** the dialog lists the three repositories with proposed aliases, marks `product-app` as already a project, proposes `~/projects/product-worktrees/app` and `.../api` as worktrees folders, and lists the group `feature/TASK-7` detected in `app` and `api`

#### Scenario: Confirm
- **WHEN** the user keeps `app` and `api`, accepts the proposed folder only for `api` and confirms
- **THEN** `~/projects/product/.taxilane-multirepo.json` declares them, `product-api` is registered with worktrees in `~/projects/product-worktrees/api`, `product-app`'s project is unchanged, the multirepo is approved, and the sidebar shows the folder

#### Scenario: Folder with an existing declaration
- **WHEN** the user drops a cloned `~/projects/product` whose declaration lists `api` as `/srv/other/api`
- **THEN** the dialog lists `api` with `/srv/other/api` marked as outside `~/projects`, and only confirming registers and approves it

#### Scenario: Folder inside a repository
- **WHEN** the dropped folder is inside a Git repository
- **THEN** the dialog says a multirepo can't be declared inside a repository and offers no confirmation

### Requirement: Multirepo settings
The multirepo SHALL have a settings screen to set its name, add, remove and rename repositories, choose the defaults, set the proposed worktrees folder, edit the shared variables, edit the multirepo agent with the projects' agent editor and delete the multirepo, saving as the `taxilane multirepo` subcommands do, with the agent in the user's Taxilane folder. The screen SHALL say when the declaration holds an ignored `agent`, and SHALL NOT save while the multirepo needs review.

#### Scenario: Set the name
- **WHEN** the user types `Product` in the name field and saves
- **THEN** the declaration's `name` is `Product`, the sidebar shows `Product`, and emptying the field and saving removes `name` so the folder's name is shown again

#### Scenario: Change the default repositories
- **WHEN** the user unchecks `api` in the default repositories and saves
- **THEN** `defaultRepos` is `["app"]` and `taxilane multirepo show` reports it

#### Scenario: Change the agent
- **WHEN** the user sets the multirepo agent to `codex` and saves
- **THEN** `.taxilane-multirepo.json` is unchanged and `taxilane open --herdr` in the multirepo folder runs `codex`, without Headroom unless the user turned it on

#### Scenario: Delete the multirepo
- **WHEN** the user deletes the multirepo and confirms
- **THEN** the declaration is removed, its projects go back to the top level of the sidebar unchanged, and no worktree is touched

#### Scenario: Changed from the command line
- **WHEN** `taxilane multirepo add-repo docs product-docs` runs while the app is open
- **THEN** the app shows `docs` in the multirepo after its next refresh

#### Scenario: Needs review
- **WHEN** the multirepo's declaration changed outside Taxilane
- **THEN** the settings screen points to the review and saves nothing

### Requirement: New change from the app
The multirepo view SHALL offer "New change", a dialog like "New worktree" with the change id, feature or fix, fetching first, one checkbox per repository with the default repositories checked, and a selector of where to open the new worktrees. It SHALL create the group as `taxilane new <id> --repos` does, report each repository's result and then open the group in the chosen runner as "Open all" does.

#### Scenario: Create a change
- **WHEN** the user enters `TASK-20`, keeps `app` and `api` checked, sets the selector to not opening and confirms
- **THEN** both worktrees are created on `feature/TASK-20` in their projects' worktrees folders, the group appears in the multirepo view and nothing is opened

#### Scenario: Selector starts on the runner in use
- **WHEN** Orca is the runner in use and installed, and the user opens "New change"
- **THEN** the selector starts on Orca

#### Scenario: Create and open in Orca
- **WHEN** the user picks Orca in the selector and confirms
- **THEN** both worktrees are created, then opened in Orca as "Open all in Orca" does, and the dialog reports each repository's creation and opening

#### Scenario: Create and open in Herdr
- **WHEN** the user picks Herdr in the selector and confirms
- **THEN** both worktrees are created, then opened in Herdr as "Open all in Herdr" does

#### Scenario: Runner not installed
- **WHEN** Orca isn't installed and Herdr is
- **THEN** the selector offers not opening and Herdr only, and with neither installed it isn't shown

#### Scenario: Opening fails after creating
- **WHEN** the worktrees are created but opening `api` in the chosen runner fails
- **THEN** the change stays created, `app` is opened, and the dialog shows `api`'s opening error

#### Scenario: One repository fails
- **WHEN** `api`'s post-creation command fails
- **THEN** the dialog reports `api`'s failure, and `app` and `api`'s kept worktree appear in the group, and only the worktrees that exist are opened when a runner was picked

#### Scenario: Unavailable local files in one repository
- **WHEN** `api` has a missing local file and the user confirms "New change" for `app` and `api` with a runner picked
- **THEN** the dialog reports `api`'s failure with the local files summary and `app` as not created because of `api`, in the selected language, no worktree is created and nothing is opened

### Requirement: Multirepo agent in the multirepo view
The multirepo view SHALL show the multirepo agent running in the multirepo folder with the agent indicator, next to "Open multirepo agent in Herdr" and "Open multirepo agent in Orca". Only an agent whose working directory is exactly the multirepo folder SHALL count, and the sidebar entry of the multirepo SHALL reflect its activity.

#### Scenario: Agent working in the folder
- **WHEN** Claude Code runs in `~/projects/product` and is working
- **THEN** the multirepo view shows the agent with an info-colored agent icon and "Claude · working", and the multirepo's sidebar row shows activity

#### Scenario: Agent in a member repository
- **WHEN** an agent runs in `~/projects/product/product-app`
- **THEN** it shows under `app`'s worktree and not as the multirepo agent

#### Scenario: Agent managed by Herdr
- **WHEN** Herdr reports an agent whose directory is the multirepo folder
- **THEN** its state comes from Herdr as for a worktree's agent, and the indicator's tooltip says so

#### Scenario: Agent managed by Orca
- **WHEN** Orca reports an agent in its workspace whose path is the multirepo folder, a folder workspace included
- **THEN** its state comes from Orca as for a worktree's agent, with Orca's `waiting` shown as blocked

### Requirement: Folder of a multirepo isn't listed as a project
The sidebar SHALL NOT list as a loose project one whose base repository is the multirepo folder; its worktrees SHALL appear under the multirepo as the workspace repository's, and the project SHALL keep its settings. With the declaration's `"workspace": false` it SHALL be listed as an ordinary project.

#### Scenario: Registered project for the folder
- **WHEN** a project is registered for `~/projects/product`, which is a multirepo folder and a Git repository
- **THEN** the sidebar shows no project outside the multirepo for it and its worktrees appear under the multirepo as `workspace`

#### Scenario: Add project from the folder
- **WHEN** the user adds `~/projects/product` as a project
- **THEN** the app explains that it's a multirepo and adds nothing

### Requirement: Workspace repository in the multirepo settings
The multirepo settings SHALL show the workspace repository, marked as detected when the declaration doesn't state it, with a checkbox to declare it, a field for its alias, a checkbox to include it in the default repositories, an option to turn detection off and, when it is declared or turned off, "Return to detection", saving as `taxilane multirepo workspace` does.

#### Scenario: Declare a detected workspace
- **WHEN** the settings of `product` show `workspace` as detected and the user checks "Declare" and saves
- **THEN** the declaration holds `"workspace": { "alias": "workspace" }` and the row is no longer marked as detected

#### Scenario: No workspace repository
- **WHEN** the multirepo folder isn't a Git repository
- **THEN** the settings show no workspace option

#### Scenario: New change with the workspace repository
- **WHEN** the workspace repository is declared as a default repository
- **THEN** "New change" lists it with its checkbox checked

#### Scenario: Return a turned off workspace to detection
- **WHEN** the declaration holds `"workspace": false` and the user activates "Return to detection"
- **THEN** the declaration has no `workspace` field, the settings show `workspace` as detected, and the multirepo is still approved

#### Scenario: Detected workspace
- **WHEN** the workspace repository is detected
- **THEN** the settings don't offer "Return to detection"

### Requirement: Register an existing multirepo from the app
Adding a multirepo from the app with a folder that already has a declaration SHALL show its review (each declared repository with its resolved path, the worktrees root and the workspace repository) and, on confirmation, approve it and register a project for each declared repository without one, as `taxilane multirepo init` does there, leaving the declaration's repositories unchanged.

#### Scenario: Moved multirepo dropped on the sidebar
- **WHEN** the user drops `~/work/product`, whose declaration lists `app` and `api`, and the multirepo isn't known
- **THEN** the dialog says the folder already declares a multirepo and lists `app` and `api` with their paths, and confirming approves it and makes the sidebar show the folder with both projects

### Requirement: Shared variables in the multirepo settings
The multirepo settings SHALL list each shared variable with its repository, name and template, let the user edit its template, remove it and add one choosing the repository, and save them with the rest of the settings as `taxilane multirepo env` does. An invalid row SHALL be marked with its problem and SHALL keep the settings from saving.

#### Scenario: Add a variable
- **WHEN** the user adds `API_URL` for `app` with the template `http://localhost:${port:api.http}` and saves
- **THEN** `env.app.API_URL` holds that template, `taxilane multirepo env` lists it, and the multirepo is still approved

#### Scenario: Remove a variable
- **WHEN** the user removes `app`'s `API_URL`, its last shared variable, and saves
- **THEN** the declaration has no `env`

#### Scenario: Invalid row
- **WHEN** the user types `${port}` as a template
- **THEN** the row says ports a repository uses itself are declared in its own `.taxilane.json`, and "Save" stays disabled until it's fixed or removed

#### Scenario: Variables Taxilane can't rewrite
- **WHEN** the declaration's `env` holds a non-string value
- **THEN** the section names the problem, says to fix the file by hand, and doesn't offer editing

### Requirement: One representation of a multirepo in the sidebar
Every multirepo SHALL be shown as the same kind of row, approved or not and with or without repositories: a disclosure control in the row's leading slot followed by its name, styled as an item and never as a section header. Its repositories SHALL be indented one level, so their names start to the right of the multirepo's name, and top-level projects SHALL start where the views' labels start, after the leading slot.

#### Scenario: Children nested under the name
- **WHEN** the multirepo `product` is expanded with `api` and `app`, and `tools` is a top-level project
- **THEN** the names `api` and `app` start to the right of where `product` starts, and `tools` starts where `product` starts

#### Scenario: Multirepo without repositories
- **WHEN** the multirepo `product` isn't approved yet and lists no repository
- **THEN** it is shown as a collapsible row with its disclosure control and its review mark, like an approved one

### Requirement: Workspace repository labelled with its alias in the sidebar
Inside a multirepo's folder, the project of its workspace repository SHALL be labelled with its alias in the multirepo instead of its project name, so the multirepo's name never appears twice. Other repositories SHALL keep their project names. The label SHALL also decide its alphabetical place inside the folder, and reordering SHALL keep working on it.

#### Scenario: Workspace repository with the folder's name
- **WHEN** the multirepo `product` lives in `~/projects/product`, a Git repository registered as the project `product` with the alias `workspace`, and also holds `api`
- **THEN** the folder `product` lists `api` and `workspace`, and no entry inside it reads `product`

#### Scenario: Reorder the workspace repository
- **WHEN** the folder `product` lists `api` and `workspace` and the user drags `workspace` to the top
- **THEN** the folder lists `workspace` and `api`, and the order is kept after a restart

### Requirement: Agents in the group headers by change
In the multirepo view by change, each group's header SHALL show the most urgent agent running in the group's worktrees with the agent indicator, with a "+N" count of the others, and nothing when no agent runs in them.

#### Scenario: Agent in one repository of the change
- **WHEN** the change `TASK-12` has worktrees in `api` and `app`, and Claude needs the user in `app`'s
- **THEN** the `TASK-12` header shows a warning-colored agent icon with "Claude · needs you"

### Requirement: Repository rows in the multirepo settings
The multirepo settings SHALL list the repositories with the shared list row: the editable alias, the path in the data font, "Rename" only while the alias differs from the saved one, and the remove action at the row's end, labeled and with a tooltip.

#### Scenario: Rename appears when editing
- **WHEN** the user changes the alias `app` to `web` in its row
- **THEN** the row offers "Rename", and it offers no "Rename" while the alias is unchanged

### Requirement: Open the multirepo agent in Orca from the app
The multirepo view SHALL offer opening the multirepo agent in Orca in its header's "More" (⋯) menu, only when Orca is installed, as "Open multirepo agent in Orca" when Orca is the default runner or as "Orca" under "Open multirepo agent with…" otherwise, which opens the multirepo agent as `taxilane open --orca` does in the multirepo folder, and SHALL tell apart, in English and Spanish, that the agent was started or focused.

#### Scenario: Open the multirepo agent in Orca
- **WHEN** the user activates it in `product`'s view and Orca has a workspace in the multirepo folder without a live agent
- **THEN** the agent is started in a new terminal of that workspace and the notice says it was started

#### Scenario: Live agent
- **WHEN** that workspace already has a live agent
- **THEN** its terminal is focused and the notice says the running agent was focused

#### Scenario: No workspace for the folder
- **WHEN** the multirepo folder isn't a Git repository and Orca has no workspace for it
- **THEN** the view shows the error explaining how to add the folder in Orca's app, and nothing changes in Orca

#### Scenario: Agent doesn't start
- **WHEN** Orca doesn't report the multirepo agent in time
- **THEN** the view shows the error naming the terminal and the command

#### Scenario: Orca not installed
- **WHEN** Orca isn't installed
- **THEN** the view's ⋯ menu doesn't offer opening the multirepo agent in Orca

### Requirement: Repository alias column fits its aliases
The multirepo view's repository alias column SHALL be as wide as its longest alias, between a minimum and a maximum width, so the usual aliases aren't truncated. An alias longer than the maximum SHALL be truncated with its full text in a tooltip.

#### Scenario: Usual alias
- **WHEN** the multirepo's repositories are `workspace`, `app` and `api`
- **THEN** every row shows `workspace` whole in the alias column

#### Scenario: Very long alias
- **WHEN** an alias doesn't fit the maximum width
- **THEN** it is truncated and its tooltip shows it whole

### Requirement: The app never forgets a multirepo on its own
Loading or reloading the known multirepos SHALL NOT change `~/.taxilane/multirepos.json`: an entry, its approval and its local agent SHALL stay until the user removes it.

#### Scenario: Volume unmounted when the app opens
- **WHEN** `~/.taxilane/multirepos.json` lists `/Volumes/External/main-multirepo`, approved and with a local agent, and the app opens while `/Volumes/External` isn't mounted
- **THEN** `~/.taxilane/multirepos.json` is unchanged

#### Scenario: Volume mounted again
- **WHEN** the volume is mounted again and the app reloads
- **THEN** the sidebar shows the multirepo with its projects as before, approved and with its local agent

### Requirement: Unavailable multirepos in the sidebar
The sidebar SHALL list each known multirepo whose declaration can't be read, named after its folder, marked as unavailable with the reason (the folder can't be reached, the folder has no declaration, or the declaration is invalid) and with no projects nested under it.

#### Scenario: Folder unreachable
- **WHEN** the known multirepo `/Volumes/External/main-multirepo` can't be reached
- **THEN** the sidebar shows `main-multirepo` marked as unavailable, its tooltip says its folder can't be reached, and the projects of its repositories are listed at the top level

#### Scenario: Declaration deleted
- **WHEN** the known multirepo's folder exists but has no `.taxilane-multirepo.json`
- **THEN** the sidebar shows it as unavailable because the folder has no declaration

#### Scenario: Declaration invalid
- **WHEN** the known multirepo's declaration isn't valid JSON
- **THEN** the sidebar shows it as unavailable with the problem found in the declaration

### Requirement: Remove an unavailable multirepo
Selecting an unavailable multirepo SHALL show its folder, why it's unavailable and the actions "Try again", which reloads the known multirepos, and "Remove", which after a confirmation forgets the entry with its approval and local agent and touches no file in its folder.

#### Scenario: Remove after confirming
- **WHEN** the user selects the unavailable `main-multirepo`, clicks "Remove" and confirms
- **THEN** `~/.taxilane/multirepos.json` no longer lists it nor keeps its approval or local agent, it leaves the sidebar and the app shows the active worktrees

#### Scenario: Removal cancelled
- **WHEN** the user clicks "Remove" and cancels the confirmation
- **THEN** nothing changes and the multirepo stays listed as unavailable

#### Scenario: Remove from the context menu
- **WHEN** the user opens the context menu of an unavailable multirepo in the sidebar
- **THEN** it offers "Remove", with the same confirmation, and the reordering actions

#### Scenario: Try again once reachable
- **WHEN** the volume is mounted again and the user clicks "Try again"
- **THEN** the multirepo shows its worktrees as any available multirepo

### Requirement: Group actions outside the multirepo view
A group's actions SHALL work from any view that offers them, acting on the group's own multirepo: "Add repository" SHALL list the repositories of that multirepo the group lacks, and "Clean up group" SHALL clean up the group's worktrees, whichever view is shown.

#### Scenario: Add a repository from Active
- **WHEN** `product` has `app`, `api` and `docs`, the group `feature/TASK-1` has `app` and `api`, and the user opens the `TASK-1` row's menu in "Active"
- **THEN** "Add repository" offers `docs`, and picking it creates `docs`'s worktree as `taxilane new TASK-1 --repos docs` would

### Requirement: Show a folder's existing declaration when adding it
When the folder added as a multirepo already has a declaration, the app SHALL show it as `taxilane multirepo trust` shows it.

#### Scenario: Cloned declaration reviewed
- **WHEN** the user drops a cloned `~/projects/product` whose declaration lists `api` as `/srv/other/api`
- **THEN** the dialog lists `api` with `/srv/other/api` marked as outside `~/projects`, and only confirming registers and approves it

### Requirement: Where "New change" opens the worktrees
The selector of the "New change" dialog SHALL offer to open the new worktrees in Herdr or in Orca, or not to open them, starting on the runner in use when the selector offers it and on not opening them otherwise.

#### Scenario: Runner in use preselected
- **WHEN** Orca is the runner in use and installed, and the user opens "New change"
- **THEN** the selector starts on Orca

#### Scenario: No runner in use offered
- **WHEN** the runner in use isn't installed and the other runner is, and the user opens "New change"
- **THEN** the selector starts on not opening the worktrees
