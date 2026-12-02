## MODIFIED Requirements

### Requirement: Notify only when an agent stops working
The system SHALL show a system notification when an agent it knew as working or in background becomes blocked or done. An agent in background SHALL NOT count as stopped: a change from working to in background SHALL NOT notify. Any other change of state, an agent seen for the first time, and an agent reporting the same state again SHALL NOT notify.

#### Scenario: Agent needs the user
- **WHEN** Claude was working in `feature/login` and becomes blocked waiting for a permission
- **THEN** a notification says Claude needs the user

#### Scenario: Repeated events
- **WHEN** Claude stays blocked and its hooks report the same state three more times
- **THEN** only one notification is shown

#### Scenario: App starts with a blocked agent
- **WHEN** the desktop app starts while Claude is already blocked in a worktree
- **THEN** no notification is shown for it

#### Scenario: Blocked then done
- **WHEN** Claude was blocked and becomes done without working in between
- **THEN** no new notification is shown

#### Scenario: Turn ends with a build in the background
- **WHEN** Claude was working, ends its turn while a `./gradlew test` it launched in the background keeps running, and the "When an agent is done" switch is on
- **THEN** no notification is shown while the build runs

#### Scenario: Background build ends and the agent stays done
- **WHEN** Claude was in background and becomes done when its last background command ends, without working in between, and stays done
- **THEN** a notification says Claude is done

#### Scenario: Background build ends and the agent resumes
- **WHEN** Claude's background build ends, Claude works on its result and then becomes done
- **THEN** one notification says Claude is done, after the turn that followed the build

#### Scenario: App starts with an agent in background
- **WHEN** the desktop app starts while Claude runs in background, and later Claude becomes done
- **THEN** a notification says Claude is done

### Requirement: Grace period before notifying
A change from working or in background to blocked or done SHALL only notify once the agent has stayed blocked or done for 8 seconds, confirmed by reading its state again after that time. An agent that is working or in background again, or no longer found, by then SHALL NOT notify.

#### Scenario: Chained turns
- **WHEN** Claude becomes done and starts working again 2 seconds later on a queued prompt
- **THEN** no notification is shown

#### Scenario: Agent stays blocked
- **WHEN** Claude becomes blocked and is still blocked 8 seconds later
- **THEN** the notification is shown, without waiting for the next regular check

#### Scenario: Background command found during the grace period
- **WHEN** Claude becomes done and, read again 8 seconds later, has a command running in the background
- **THEN** no notification is shown

## ADDED Requirements

### Requirement: Background sessions through the command line
While the desktop app isn't running, a Claude session whose Claude process has a command running in the background when its change is confirmed SHALL count as in background and SHALL NOT notify. Its next change to blocked or done SHALL notify as a change from in background.

#### Scenario: App closed, turn ends with a background build
- **WHEN** the desktop app isn't running and a Claude session goes from working to done while a command it launched in the background keeps running
- **THEN** the command line shows nothing for that change

#### Scenario: App closed, background build ends
- **WHEN** the desktop app isn't running, a Claude session's change to done was confirmed while a build ran in the background, the build ends and Claude's next turn ends done
- **THEN** a notification says Claude is done about 8 seconds after that turn ended
