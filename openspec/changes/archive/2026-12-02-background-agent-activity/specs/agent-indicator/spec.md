## MODIFIED Requirements

### Requirement: One vocabulary for the agent's state
An agent's state SHALL be shown with one of six words, whatever tool reported it: "working", "needs you" (the agent is blocked or waiting for the user), "done", "in background" (a Claude Code agent whose turn ended while commands it launched in the background are still running), "idle", and "running" when the agent's process is found but its state isn't known. A label specific to a source SHALL NOT be shown.

#### Scenario: Blocked in Herdr
- **WHEN** Herdr reports Claude as blocked
- **THEN** the agent is shown as "Claude · needs you"

#### Scenario: Waiting in Orca
- **WHEN** Orca reports Codex as waiting
- **THEN** the agent is shown as "Codex · needs you"

#### Scenario: State unknown
- **WHEN** Claude runs in a worktree without Herdr, Orca or Claude Code hooks reporting its state
- **THEN** the agent is shown as "Claude · running"

#### Scenario: Build left in the background
- **WHEN** Claude Code's hooks report Claude as done in a worktree while a `./gradlew test` it launched in the background is still running
- **THEN** the agent is shown as "Claude · in background"

#### Scenario: Background overrides Herdr's done
- **WHEN** Herdr reports Claude as done and the Claude process in that worktree still has a command running in the background
- **THEN** the agent is shown as "Claude · in background"

#### Scenario: Background command ends
- **WHEN** the last command Claude launched in the background ends and Claude stays done
- **THEN** the agent is shown as "Claude · done"

#### Scenario: Long-lived background server
- **WHEN** Claude ends its turn while a development server it launched in the background keeps running for hours
- **THEN** the agent is shown as "Claude · in background" for as long as the server runs

#### Scenario: Other children don't count
- **WHEN** Claude is done and its only child processes are MCP servers and `caffeinate`
- **THEN** the agent is shown as "Claude · done"

### Requirement: Dot, name and state
An agent SHALL be shown as the agent icon in its state's status color (warning for needs you, info for working, in background and running, success for done, neutral for idle), followed by its name and its state in the interface font, not the monospaced font. The same icon SHALL be used for every agent and every state. In a compact place only the icon SHALL be shown, at the same size and in the same color, and the name and state SHALL stay in its tooltip and accessible name.

#### Scenario: Compact row
- **WHEN** the worktree list is narrow and Claude needs the user
- **THEN** the row shows only the agent icon in the warning color, and hovering it says Claude needs you

#### Scenario: Same icon for every agent
- **WHEN** Claude is working in one worktree and Codex is done in another
- **THEN** both rows show the same agent icon, Claude's in the info color and Codex's in the success color

#### Scenario: In background in the info color
- **WHEN** Claude runs in background in a worktree
- **THEN** the row shows the agent icon in the info color, as for a working agent

#### Scenario: Icon legible on its surfaces
- **WHEN** the agent icon is shown in any state color on a worktree row, a selected worktree row, the sidebar, a selected sidebar entry or the inspector, in the light or the dark theme
- **THEN** the icon's color has a contrast of at least 3:1 against that surface

### Requirement: Several agents
When several agents run in the same place, the most urgent one SHALL be shown (needs you, then done, working, in background, running and idle), followed by a "+N" count of the others.

#### Scenario: Two agents
- **WHEN** Codex is working and Claude needs the user in the same worktree
- **THEN** the indicator shows "Claude · needs you" with "+1"

#### Scenario: Done before in background
- **WHEN** Codex is done and Claude runs in background in the same worktree
- **THEN** the indicator shows "Codex · done" with "+1"

### Requirement: Source and last update in the tooltip
Hovering an agent indicator SHALL list every agent with its state, say which tool reported the state (Herdr, Orca or Claude Code hooks), or that only its process was found, and say how long ago the agents were last read. For an agent in background it SHALL also list the commands running in the background, one per line, each shortened to 80 characters, and say that the state comes from its background processes.

#### Scenario: State from Orca
- **WHEN** Orca reported Claude as waiting and the agents were read 40 seconds ago
- **THEN** the tooltip says Claude needs you, that the state comes from Orca, and that it was updated less than a minute ago

#### Scenario: Runner of each agent
- **WHEN** Claude needs the user in a Herdr pane and Codex works in a terminal Orca reports
- **THEN** the tooltip lists "Claude · needs you · in Herdr" and "Codex · working · in Orca"

#### Scenario: Runner unknown
- **WHEN** only Claude's process was found in a worktree
- **THEN** the tooltip lists "Claude · running" without saying where it runs

#### Scenario: Background commands
- **WHEN** Claude runs in background with `./gradlew test` and `npm run build` running
- **THEN** the tooltip lists "Claude · in background", then `./gradlew test` and `npm run build`, and says the state comes from Claude Code's background processes

#### Scenario: Command not readable
- **WHEN** Claude runs in background and the command line of its background shell has no readable command
- **THEN** the tooltip lists "Claude · in background" without a command line
