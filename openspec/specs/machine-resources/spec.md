# machine-resources Specification

## Purpose

Shows the build and device resources that belong to the machine (Gradle daemons, Android emulators, iOS simulators, Xcode DerivedData) across every saved project, so the user can see what they cost and clean them up in one place.

## Requirements

### Requirement: Gradle daemons across projects
The Gradle daemons view SHALL list every Gradle and Kotlin daemon on the machine with its kind, version, process id, memory, state and owner, the total memory, and actions to stop one daemon or every idle one, following the existing stop rules. The result of a stop SHALL stay visible until dismissed.

#### Scenario: Stop idle daemons
- **WHEN** the user activates "Stop idle daemons" with two idle daemons and one busy
- **THEN** the two idle ones are stopped, the busy one is kept, the view says so and the list refreshes

### Requirement: Owners across saved projects
A Gradle daemon (by its last build's folder), a DerivedData folder (by its workspace path) and a Taxilane simulator (by its recorded worktree) SHALL be attributed to the deepest worktree of any saved project that contains it, shown as project and worktree. Otherwise it SHALL be shown as belonging to a removed worktree when its folder no longer exists, or to a folder outside the saved projects.

#### Scenario: Daemon of another saved project
- **WHEN** a daemon's last build ran in a worktree `TASK-9` of the saved project `api`, and the user came from `main-repo`
- **THEN** the daemon is shown as belonging to `api` · `TASK-9`

#### Scenario: Folder outside every project
- **WHEN** a daemon's last build ran in an existing folder that isn't inside any saved project
- **THEN** the daemon is shown as belonging to a folder outside the saved projects

### Requirement: Go to the owner's worktree
Activating a resource's owner SHALL open "All worktrees" with that worktree selected.

#### Scenario: Jump to the worktree
- **WHEN** the user activates the owner `api` · `TASK-9` of a daemon
- **THEN** "All worktrees" opens with `TASK-9` of `api` selected and its detail shown

### Requirement: Gradle settings and build cache per project
The Gradle daemons view SHALL state, for each saved project that declares Gradle settings, the settings applied to its worktree builds. It SHALL also show one build cache notice for the projects that declare the Gradle provider and don't have the build cache enabled: naming the project when there is one, and saying how many projects when there are several, with their names under "Details".

#### Scenario: Two projects, one with settings
- **WHEN** `api` declares a 2g daemon heap and `main-repo` declares the provider without settings and with the build cache off
- **THEN** the view states `api`'s 2 GB heap and shows the build cache notice for `main-repo`

#### Scenario: Several projects with the build cache off
- **WHEN** `api`, `main-repo` and `web` declare the Gradle provider with the build cache off
- **THEN** the view shows a single build cache notice saying it's off in 3 projects, and its details list `api`, `main-repo` and `web`

### Requirement: Android emulators across projects
The Android emulators view SHALL list the emulator of every worktree of the projects that declare the emulator provider, with its project, worktree, serial and state, and Start when stopped or not acquired, or Stop otherwise. A worktree emulator that isn't running SHALL show the AVD it will start instead of a serial, and one not acquired SHALL say so. It SHALL also list running emulators that no worktree owns, with a Stop action. Listing SHALL NOT reserve ports or start anything.

#### Scenario: Unowned emulator
- **WHEN** an emulator started from Android Studio is running and no worktree has its port reserved
- **THEN** it is listed as not owned by a worktree, with a Stop action

#### Scenario: Start from the machine view
- **WHEN** the user activates Start on a stopped worktree emulator in this view
- **THEN** the emulator starts as it would from the worktree's detail, and the state is shown in both places

#### Scenario: Stopped worktree emulator
- **WHEN** a worktree's emulator isn't running and the project uses the AVD `Pixel_8_API_35`
- **THEN** its row shows `Pixel_8_API_35` instead of "—", or "Automatic" when no AVD is set

#### Scenario: Not acquired
- **WHEN** a worktree never started its emulator
- **THEN** its row says it isn't acquired and offers Start, and no port is reserved for it

### Requirement: iOS simulators across projects
On macOS, the iOS simulators view SHALL list every simulator whose name starts with `Taxilane · `, with its project and worktree, state, and Start or Stop. A worktree whose simulator doesn't exist yet SHALL show that it isn't created, with the configured device type when there is one. Orphaned simulators SHALL be listed apart with a "Delete orphans" action that asks for confirmation. Simulators not created by Taxilane SHALL NOT be listed.

#### Scenario: Orphans
- **WHEN** two Taxilane simulators belong to worktrees that no longer exist
- **THEN** they are listed as orphaned, and after the user confirms "Delete orphans" they are deleted and the view reports it

#### Scenario: Simulator not created yet
- **WHEN** a worktree of a project with the device type `iPhone 16` has no simulator yet
- **THEN** its row says it isn't created and names `iPhone 16`, instead of "—"

### Requirement: Xcode DerivedData across projects
On macOS, the DerivedData view SHALL list every DerivedData folder with its size and owner, the total size, the orphaned folders with their total and a "Delete orphans" action that asks for confirmation, folders on unavailable volumes as kept, and the compilation cache size when any saved project declares compilation caching.

#### Scenario: Delete orphans
- **WHEN** three orphaned folders take 4 GB and the user confirms "Delete orphans"
- **THEN** they are deleted, following the existing rules, and the view reports the space freed and refreshes

#### Scenario: No orphans
- **WHEN** there are no orphaned folders
- **THEN** the delete action is disabled

### Requirement: Refresh while shown
A machine view SHALL refresh its process and device states at the machine view interval of the refresh cadence while it is shown, and its disk sizes when it is opened and on View > Reload. Nothing SHALL be inspected for a resource whose view isn't shown, apart from the sidebar summaries, which refresh at the summary interval of the refresh cadence.

#### Scenario: Daemon finishes a build
- **WHEN** the profile is Balanced and a busy daemon becomes idle while the Gradle view is shown with the window focused
- **THEN** it is shown as idle within about 5 seconds and its stop action becomes enabled

#### Scenario: Light profile
- **WHEN** the profile is Light and the Gradle view is shown with the window focused for a minute
- **THEN** its daemons are read at most 5 times in that minute and the sidebar summaries at most once

#### Scenario: Window in the background
- **WHEN** the profile is Balanced and the Gradle view stays shown in a visible but unfocused window for a minute
- **THEN** its daemons are read at most 5 times in that minute

### Requirement: Pause while the window is hidden
While the main window is minimized, in the tray or the app is hidden, neither the shown machine view nor the sidebar summaries SHALL refresh, except for trimming Gradle daemons to the pool limit. Both SHALL refresh as soon as the window is shown again.

#### Scenario: Window minimized
- **WHEN** the Gradle daemons view is shown, a project declares the emulator provider and the user minimizes the window for a minute
- **THEN** no daemon, emulator or other machine state is read during that minute except to trim idle Gradle daemons beyond the limit, and the view and the summaries refresh when the window is shown again

### Requirement: Column labels in device views
The Android emulators and iOS simulators views SHALL show a header row labeling their columns (device, worktree and state) in the section label style, using the same columns as the rows below it so each label sits above its column.

#### Scenario: Emulators listed
- **WHEN** the Android emulators view lists at least one emulator
- **THEN** a header row labels the device, worktree and state columns, each starting where its column starts in the rows below

### Requirement: Pool usage in the machine views
The Android emulators, iOS simulators and Gradle daemons views SHALL show their pool's usage against its effective limit, in the data font, and the active profile, in the interface font, with a link to Preferences' "Resources" section, and the status bar item SHALL include the usage against the limit. When a resource was released or stopped to make room or to stay within the limit, the view SHALL say which one and why until the user dismisses it.

#### Scenario: Usage shown
- **WHEN** the emulator limit is 2 and one worktree holds an emulator
- **THEN** the Android emulators view says 1 of 2 in use, in the data font, followed by the profile's name, such as "Automatic", in the interface font

#### Scenario: Release reported
- **WHEN** starting `TASK-2`'s emulator released `TASK-1`'s idle emulator
- **THEN** the Android emulators view says `TASK-1`'s emulator was released to make room for `TASK-2`

#### Scenario: Over the limit
- **WHEN** the Gradle limit is 2 and two busy daemons and two idle ones run
- **THEN** the Gradle daemons view shows 4 of 2 in use, marked "Over the limit" in the warning color

### Requirement: Over the limit while builds run
When the Gradle daemon pool is over its limit and none of its daemons is idle, the Gradle daemons view SHALL mark it as over the limit because builds are running, in the informational color instead of the warning one, and SHALL say how many daemons are running a build, how many have an unknown state, and that idle ones are stopped automatically while the pool is over the limit.

#### Scenario: Over the limit with builds running
- **WHEN** the Gradle limit is 3 and four busy daemons and one of unknown state run
- **THEN** the Gradle daemons view shows 5 of 3 in use, marked "Over the limit: builds running" in the informational color, and says 4 are running a build, 1 has an unknown state, and idle ones are stopped automatically while over the limit

### Requirement: DerivedData listed before its sizes
The DerivedData view SHALL show its folders, their owners and the orphans as soon as the folders are read, without waiting for any size. Each folder whose size isn't known yet, the totals that include it and the compilation cache size SHALL show a calculating state, replaced by the size once computed. The app SHALL stay responsive while sizes are computed.

#### Scenario: Many large folders
- **WHEN** the user opens the DerivedData view and the location holds 200 folders taking 150 GB
- **THEN** the 200 folders are listed with their owners before any size is known, each size and total reads as calculating, and the sizes appear as they are computed while the rest of the app keeps responding

#### Scenario: Delete orphans before sizes are known
- **WHEN** the orphans are listed but their sizes are still being calculated and the user activates "Delete orphans"
- **THEN** the confirmation names the number of orphans, and their total size once it's known

### Requirement: Cancellable size calculation
DerivedData sizes SHALL be computed in the background, several folders at a time, and SHALL keep being computed when the user leaves the view so the status bar item can show the total. Reloading the view SHALL stop the running calculation and measure every folder read again, and the calculation SHALL stop when no saved project declares the Xcode provider anymore.

#### Scenario: Leave the view
- **WHEN** sizes are still being calculated and the user shows another view
- **THEN** the calculation goes on without blocking the app, and the status bar item shows the total once every size is known

#### Scenario: Reload
- **WHEN** the user reloads the DerivedData view while sizes are being calculated
- **THEN** the running calculation stops, the folders are read again and every folder is measured again, including those with a remembered size

#### Scenario: Provider no longer declared
- **WHEN** sizes are being calculated and the only project that declared the Xcode provider is removed
- **THEN** the calculation stops

### Requirement: Orphans found without measuring every folder
Looking for orphaned DerivedData in a project's worktree view and before a cleanup SHALL measure only the orphaned folders, not every folder in the DerivedData location.

#### Scenario: Cleanup dialog
- **WHEN** the user opens the cleanup dialog of an Xcode project and the location holds 200 folders of which 2 are orphaned
- **THEN** only the 2 orphaned folders are measured to show their total

### Requirement: DerivedData usage against the quota
Unless the user chose "No quota", the Xcode DerivedData view SHALL show the usage against the quota, say when the quota is automatic, mark it as exceeded when it is, and list the folders released by the last application of the quota with the space freed. The sidebar summary SHALL show the usage and the quota. With "No quota", the view and the summary SHALL show only the usage.

#### Scenario: Within the quota
- **WHEN** the quota is 50 GB and the usage is 32 GB
- **THEN** the view shows 32 GB of 50 GB and the sidebar summary shows the same figures

#### Scenario: Automatic quota
- **WHEN** the quota is Automatic and resolves to 40 GB with a usage of 32 GB
- **THEN** the view shows 32 GB of 40 GB and says the quota is automatic

#### Scenario: Exceeded by folders in use
- **WHEN** the usage is 60 GB over a 50 GB quota and the remaining folders belong to worktrees in use
- **THEN** the view marks the quota as exceeded and names those worktrees

#### Scenario: Released folders
- **WHEN** the quota released two folders on the last refresh
- **THEN** the view lists them with their worktree and the total space freed until the notice is dismissed

#### Scenario: Usage still being calculated
- **WHEN** the folder sizes are not yet known
- **THEN** the view shows a calculating state and nothing is released

### Requirement: Remembered sizes shown first
When the DerivedData view or the sidebar summary reads the folders, each folder with a remembered size SHALL show it at once, and the totals SHALL include it. On a reload, a folder being measured again SHALL keep showing its remembered size until the new one is known.

#### Scenario: App started again
- **WHEN** the app starts and 180 of 200 DerivedData folders have remembered sizes still valid
- **THEN** those 180 sizes are shown when the folders are listed and only the other 20 show a calculating state

#### Scenario: Reload keeps the previous figures
- **WHEN** the user reloads the view and a folder's remembered size is 8 GB
- **THEN** the folder shows 8 GB while it is measured again, and then its new size

### Requirement: Leftover Docker resources in the Compose view
The Compose view of the Machine section SHALL list, after the projects, the volumes, networks and images left by the projects of removed worktrees of every saved project that declares the provider, each with its kind, name and project, and SHALL offer an action to remove them that keeps volumes, and a separate one that also removes volumes and asks for confirmation first. The outcome SHALL be shown with each failure and its reason.

#### Scenario: Leftovers listed
- **WHEN** a removed worktree of a saved project left a network and a volume
- **THEN** the Compose view lists both with their kind and project after the projects

#### Scenario: Remove keeping volumes
- **WHEN** the user activates the removal that keeps volumes
- **THEN** the network is removed, the volume is still listed, and the view says what was removed

#### Scenario: Remove volumes after confirming
- **WHEN** the user activates the removal of volumes and confirms
- **THEN** the volume is removed too

#### Scenario: Nothing left
- **WHEN** no removed worktree left any resource
- **THEN** the view shows no leftovers section and no removal action

### Requirement: Desktop entry in the status bar
While a worktree holds the desktop turn or any worktree waits for it, the status bar SHALL show a "Desktop" item, also when no saved project declares a provider, with a summary naming the holder and the number of waiters. Its view SHALL show the holder with project, worktree, since when and until when, and "Release" with a confirmation naming it, then the waiters in order with since when each waits.

#### Scenario: Held with waiters
- **WHEN** `api` · `TASK-1` holds the turn and two worktrees wait
- **THEN** the status bar shows "Desktop" with `api` · `TASK-1` and 2 waiting, and its view lists the holder and the two waiters in order

#### Scenario: Desktop free
- **WHEN** nobody holds the turn and nobody waits
- **THEN** the status bar shows no "Desktop" item

#### Scenario: No provider declared
- **WHEN** no saved project declares any provider and a worktree holds the turn
- **THEN** the status bar shows only the "Desktop" item

#### Scenario: Holder outside the saved projects
- **WHEN** the holder's worktree isn't in any saved project
- **THEN** the view shows its folder as outside the saved projects

#### Scenario: Go to the holder
- **WHEN** the user activates the holder `api` · `TASK-1` in the Desktop view
- **THEN** "All worktrees" opens with `TASK-1` of `api` selected

#### Scenario: Shown while open
- **WHEN** the Desktop view is shown and the holder releases the turn from the command line
- **THEN** the view shows the change without the user refreshing it

### Requirement: Reading machine resources never blocks the interface
The Machine section SHALL read and act on machine resources (daemon lists, pool usage, the Gradle daemon trim, device states, DerivedData, Compose projects, the desktop turn) without blocking the interface: a slow disk, settings file or command SHALL delay only that entry's figures, never the window's response to input.

#### Scenario: Slow settings file during the summary refresh
- **WHEN** the summary refresh trims Gradle daemons and reading the resource limits takes 20 seconds
- **THEN** the window keeps responding during those 20 seconds and the summaries update when the read finishes

#### Scenario: Shown view with a slow command
- **WHEN** the Gradle daemons view is shown and listing the daemons takes several seconds
- **THEN** the window keeps responding and the list updates when the command finishes

### Requirement: Maven daemons across projects
The Maven daemons view SHALL list every Maven daemon on the machine with its process id, memory, state and owner, the total memory, and actions to stop one daemon or every idle one, following the Maven provider's stop rules. The result of a stop SHALL stay visible until dismissed.

#### Scenario: State shown
- **WHEN** one Maven daemon is idle since 12:57 and another is busy
- **THEN** the first row says it's idle with how long, and the second says it's busy

#### Scenario: Stop idle daemons
- **WHEN** the user activates "Stop idle daemons" with two idle Maven daemons and one busy
- **THEN** the two idle ones are stopped, the busy one is kept, the view says so and the list refreshes

#### Scenario: Stop one daemon
- **WHEN** the user stops a Maven daemon whose state is unknown
- **THEN** it isn't stopped and the view says its state is unknown

### Requirement: Release and trim reports are grouped per view
A machine view SHALL group its release and trim reports into a single banner: reports of the same kind are summarized together (the total of daemons stopped to stay within the limit, the number of resources released to make room) with their count, and each release report stays readable in the banner's details until the user dismisses the banner.

#### Scenario: Releases and trims together
- **WHEN** the Gradle daemons view has one release report and two trims
- **THEN** it shows one banner that summarizes both kinds, and its details list the release and the accumulated trim

### Requirement: Trims accumulate into one report
Trims SHALL accumulate into a single trim report per view, holding the total of daemons stopped, the number of trims and the time of the last one, so repeated trims never add banners or details; dismissing the banner SHALL start the accumulation again.

#### Scenario: Repeated trims
- **WHEN** 1, 2 and 1 idle Gradle daemons were stopped in three trims to stay within a limit of 3, the last at 10:42
- **THEN** the Gradle daemons view shows one banner saying 4 idle Gradle daemons were stopped to stay within the limit of 3, 3 times, the last at 10:42, with no details

#### Scenario: Trim after dismissing
- **WHEN** the user dismisses the banner after 15 trims and the next trim stops 1 idle daemon
- **THEN** the banner says 1 idle Gradle daemon was stopped to stay within the limit

### Requirement: Docker unavailable in the Compose view
When Docker isn't available, the Compose projects view SHALL show an error state saying Docker isn't available, with "Try again" reading the view again, and the reason Docker gave folded under "Technical details".

#### Scenario: Socket unreachable
- **WHEN** listing Compose projects fails because Docker's socket can't be reached
- **THEN** the view shows the error state, and the socket path appears only in its technical details

### Requirement: Machine lists share the list row
Every list of the Machine views (Gradle and Maven daemons, Android emulators, iOS simulators, Xcode DerivedData, Compose projects and the desktop turn) SHALL be drawn with the shared list row, one line high, with its values in the data font and its states in the interface font.

#### Scenario: Gradle daemon row
- **WHEN** the Gradle daemons view lists an idle daemon owned by a worktree
- **THEN** its row is one line high, its PID and memory are in the data font, its state "idle 5 min" is in the interface font, and its "Stop" action sits at the row's end

### Requirement: Modes and states in the device column
A machine view's device column SHALL write data (a serial, an AVD, a simulator's name or device type) in the data font and modes or states ("Automatic", "Not created") in the interface font.

#### Scenario: Automatic AVD
- **WHEN** a worktree emulator isn't running and its project sets no AVD
- **THEN** its device cell reads "Automatic" in the interface font

#### Scenario: Simulator not created
- **WHEN** a worktree of a project with the device type `iPhone 16` has no simulator yet
- **THEN** its device cell reads "Not created" in the interface font and `iPhone 16` in the data font

### Requirement: State chips in sentence case
Every state chip of the machine views and of the inspector's Resources section SHALL take its text from the shared state mapping, written in sentence case, in English and Spanish.

#### Scenario: Stopped emulator
- **WHEN** a worktree emulator was acquired and is stopped
- **THEN** its chip reads "Stopped", like "Not acquired" for one never started

#### Scenario: Simulator states
- **WHEN** simulators are shut down, booting and booted
- **THEN** their chips read "Shut down", "Booting" and "Booted"

### Requirement: Gradle and Kotlin daemons counted apart
The Gradle daemons view SHALL count Gradle daemons and Kotlin compile daemons apart in its summary, next to the memory of all of them, so the Gradle count matches the pool's usage, which counts Gradle daemons only.

#### Scenario: Both kinds running
- **WHEN** five Gradle daemons and two Kotlin compile daemons run, using 4.5 GB together
- **THEN** the view's summary reads 5 Gradle daemons, 2 Kotlin, and 4.5 GB, and the pool's usage reads 5 in use

#### Scenario: Only Gradle daemons
- **WHEN** three Gradle daemons run and no Kotlin compile daemon
- **THEN** the view's summary reads 3 Gradle daemons and their memory, without mentioning Kotlin

### Requirement: Gradle daemon state column only when known
The Gradle daemons view SHALL leave out the state of its rows when no listed daemon has a known state (busy or idle), and SHALL show it for every row otherwise.

#### Scenario: Every state unknown
- **WHEN** the view lists four daemons and the state of all of them is unknown
- **THEN** no row shows a state

#### Scenario: One state known
- **WHEN** the view lists four daemons, one idle and three of unknown state
- **THEN** every row shows its state, the three unknown ones saying "state unknown"

### Requirement: Why "Stop idle daemons" is disabled
When "Stop idle daemons" is disabled because no daemon can be stopped, the Gradle daemons view SHALL say why next to it, counting the daemons that are busy and those whose state is unknown.

#### Scenario: All busy
- **WHEN** the view lists 9 Gradle daemons and all of them are busy
- **THEN** "Stop idle daemons" is disabled and the view says "All 9 are busy, none is idle"

#### Scenario: Busy and unknown
- **WHEN** the view lists 2 busy Gradle daemons and 3 whose state is unknown
- **THEN** "Stop idle daemons" is disabled and the view says 2 are busy and the state of 3 is unknown, none is idle

#### Scenario: All unknown
- **WHEN** the view lists 4 Gradle daemons and the state of all of them is unknown
- **THEN** "Stop idle daemons" is disabled and the view says the state of all 4 is unknown, none can be stopped safely

### Requirement: Unknown owner in machine lists
A row of any Machine list whose owner isn't known (a Gradle daemon without a last build folder, a Kotlin daemon, or a Maven daemon that Taxilane can't attribute) SHALL show "unknown" in its owner cell in the dimmed secondary text color, never blank and never in a status color.

#### Scenario: Daemon without a last build
- **WHEN** a Gradle daemon has no recorded last build folder
- **THEN** its owner cell reads "unknown" in the dimmed secondary text color

#### Scenario: Maven daemon without an owner
- **WHEN** a Maven daemon's working folder isn't known
- **THEN** its owner cell reads "unknown" in the dimmed secondary text color

### Requirement: Ghost actions in machine rows
The actions inside the rows of the Gradle daemons, Maven daemons, Android emulators and iOS simulators views (Stop, Start) SHALL be ghost buttons, without border or fill, whose label stays legible when disabled, and a disabled one SHALL give its reason in its tooltip. The actions that apply to a whole list keep their own style.

#### Scenario: Busy daemon
- **WHEN** a Gradle daemon is busy
- **THEN** its row shows a disabled ghost "Stop" button whose tooltip says it's busy

#### Scenario: Busy Maven daemon
- **WHEN** a Maven daemon is busy
- **THEN** its row shows a disabled ghost "Stop" button whose tooltip says only idle daemons can be stopped

#### Scenario: Maven daemon of unknown state
- **WHEN** a Maven daemon's state is unknown
- **THEN** its row shows a disabled ghost "Stop" button whose tooltip says its state is unknown

#### Scenario: Emulator and simulator rows
- **WHEN** the Android emulators view lists a stopped worktree emulator and a running unowned one, and the iOS simulators view lists a booted worktree simulator
- **THEN** their Start and Stop actions are ghost buttons

### Requirement: Why a list action is disabled
A disabled action that applies to a whole list in the Maven daemons, iOS simulators, Xcode DerivedData or Compose projects view SHALL give the reason it's disabled in its tooltip and, unless the reason is that the action is already running (which its progress indicator shows), SHALL also write it next to the action.

#### Scenario: No Maven daemon idle
- **WHEN** the Maven daemons view lists 2 busy daemons and 3 whose state is unknown
- **THEN** "Stop idle daemons" is disabled and the view says 2 are busy and the state of 3 is unknown, none is idle

#### Scenario: All Maven daemons busy
- **WHEN** the Maven daemons view lists 3 daemons and all of them are busy
- **THEN** "Stop idle daemons" is disabled and the view says "All 3 are busy, none is idle"

#### Scenario: Maven daemons being stopped
- **WHEN** Maven daemons are being stopped
- **THEN** "Stop idle daemons" is disabled, its tooltip says daemons are being stopped, and no reason is written next to it

#### Scenario: No orphaned DerivedData
- **WHEN** no DerivedData folder is orphaned
- **THEN** "Delete orphans" is disabled and the view says next to it that no folder is orphaned

#### Scenario: Simulators being deleted
- **WHEN** the orphaned simulators are being deleted
- **THEN** "Delete orphans" is disabled and its tooltip says they are being deleted

#### Scenario: No Compose project of a removed worktree
- **WHEN** every listed Compose project belongs to an existing worktree
- **THEN** "Take down the projects of removed worktrees" is disabled and the view says next to it that no project belongs to a removed worktree

#### Scenario: Only volumes left
- **WHEN** the only leftover Docker resources are volumes
- **THEN** "Remove networks and images" is disabled and the view says next to it that only volumes are left, while "Remove volumes too" stays enabled

### Requirement: Devices entry in the Machine section
While the inventory of physical devices isn't empty, the status bar and the Machine overview SHALL show a "Devices" entry, whose summary says how many devices are connected and how many are held. Its view SHALL list every recorded device with its alias or name, platform, model, OS version, connection or when it was last seen, whether it is lent, and its holder with the lease expiry, then the worktrees waiting for each platform in order.

#### Scenario: Inventory with devices
- **WHEN** the Pixel 8 is connected and held by `api` · `TASK-1` and the A55 is recorded but unplugged
- **THEN** the status bar shows "Devices" with 1 connected and 1 held, and its view lists the Pixel 8 held by `api` · `TASK-1` and the A55 as last seen at its time

#### Scenario: Empty inventory
- **WHEN** no physical device has ever been recorded
- **THEN** neither the status bar nor the Machine overview shows "Devices"

#### Scenario: Go to the holder
- **WHEN** the user activates the holder `api` · `TASK-1` in the Devices view
- **THEN** "All worktrees" opens with `TASK-1` of `api` selected

#### Scenario: Shown while open
- **WHEN** the Devices view is shown and the A55 is plugged in
- **THEN** the view shows it as connected without the user refreshing it

### Requirement: Manage physical devices from the Devices view
The Devices view SHALL offer, for each device, "Release" when held, after a confirmation naming the holder; "Withdraw" or "Lend", where withdrawing a held device asks for confirmation naming the holder; "Rename", which edits its alias with the inventory's rules; and "Forget" for a disconnected device, after a confirmation. Its labels SHALL be available in English and Spanish.

#### Scenario: Withdraw
- **WHEN** the user activates "Withdraw" on the free A55
- **THEN** the A55 is shown as not lent and no agent can acquire it

#### Scenario: Release confirmed
- **WHEN** the user activates "Release" on the Pixel 8 held by `TASK-1` and confirms
- **THEN** `TASK-1` no longer holds it and the view shows it as free

#### Scenario: Forget only when disconnected
- **WHEN** the Pixel 8 is connected
- **THEN** the view offers no "Forget" for it

### Requirement: Swift build folders in the DerivedData view
On macOS, the DerivedData view SHALL list the `.build` folders of the worktrees of saved projects that declare the Xcode provider, each as a row of its project and worktree marked as `.build`, with its size, packages size and last access, counted in the total, the usage and the quota. When there are any, the view SHALL show their total and a "Delete unused .build" action that asks for confirmation and deletes the folders whose worktree is not in use.

#### Scenario: Package worktree shown
- **WHEN** a worktree `task-123` of a saved Swift package project has a 4 GB `.build` folder
- **THEN** the view shows a `.build` row for `task-123` with 4 GB, and the total includes it

#### Scenario: Delete unused builds
- **WHEN** two `.build` folders take 5 GB, one worktree's agent is working and the user confirms "Delete unused .build"
- **THEN** only the other worktree's folder is deleted, the view reports the space freed and refreshes

#### Scenario: No builds
- **WHEN** no saved project's worktree has a `.build` folder
- **THEN** the view shows neither a `.build` total nor the "Delete unused .build" action

### Requirement: Quota releases unused worktree folders in the desktop app
When the desktop app applies the DerivedData quota, the DerivedData folders and `.build` folders of the worktrees of saved projects that declare the Xcode provider SHALL be releasable when their worktree is not in use, not only the orphaned folders.

#### Scenario: Unused worktree folder released
- **WHEN** the quota is exceeded, there are no orphans and a worktree of a saved project has an unused DerivedData folder
- **THEN** the app releases that folder and reports it

### Requirement: Build that holds a busy daemon
The Gradle daemons view SHALL show, under the row of each daemon that has a holding build, a line with the tasks its client asked for, how long ago the build started and the agent session that launched it, as identified by the Gradle provider for `taxilane gradle`. It SHALL leave out the start and the session when they aren't known, and SHALL say that the daemon is running a build when the tasks aren't known. Daemons without a holding build SHALL show no such line.

#### Scenario: Build launched by an agent session
- **WHEN** a busy daemon runs `:app:assembleDebug`, started three minutes ago by a client that descends from the Claude session `1a2b3c4d-0000` of a saved worktree
- **THEN** under its row the view reads that it is building `:app:assembleDebug`, started 3 minutes ago, in the agent session `claude 1a2b3c4d`

#### Scenario: Client not traceable to a session
- **WHEN** a busy daemon runs `test`, started a minute ago from a terminal that isn't an agent session
- **THEN** the line names the task `test` and when it started, and no session

#### Scenario: Client not found
- **WHEN** a busy daemon's build started two minutes ago but its client can't be found
- **THEN** the line says it is running a build, started 2 minutes ago

#### Scenario: Idle daemon
- **WHEN** a daemon is idle
- **THEN** no build line is shown under its row

### Requirement: Simulator storage in the iOS simulators view
On macOS, the iOS simulators view SHALL show a storage section with the simulator runtimes (version, size, last use, users or the reason they can't be deleted), the unavailable devices with their count and size, and the dyld caches with their size and stale folders, following the `simulator-storage` rules. It SHALL be read in the background, like the other machine resources.

#### Scenario: Runtimes listed
- **WHEN** the user opens the iOS simulators view and iOS 26.5 and iOS 27.0 are installed
- **THEN** the storage section lists both with their size, last use and users, and the total

#### Scenario: Stale dyld cache
- **WHEN** the dyld caches have a folder of a previous macOS build
- **THEN** the section marks it as stale and offers to copy the command that removes it

### Requirement: Delete a runtime from the iOS simulators view
Each runtime row SHALL offer a Delete action, disabled with its reason when the runtime can't be deleted. Activating it SHALL ask for confirmation naming the runtime and its size, and after deleting SHALL report the space freed, offer to delete the unavailable devices, and refresh the view.

#### Scenario: Delete an unused runtime
- **WHEN** the user activates Delete on iOS 18.5, which has no users, and confirms
- **THEN** it is deleted, the view reports the space freed and offers to delete the unavailable devices

#### Scenario: Runtime in use
- **WHEN** a worktree's simulator runs on iOS 26.5
- **THEN** its Delete action is disabled and says which worktree uses it

### Requirement: Delete unavailable devices from the iOS simulators view
The storage section SHALL offer a "Delete unavailable devices" action, disabled when there are none, that asks for confirmation with their count and size and reports the space freed.

#### Scenario: Delete unavailable devices
- **WHEN** four devices are unavailable and the user confirms
- **THEN** they are deleted and the view reports the space freed

### Requirement: iOS simulators view for Xcode projects
On macOS, the Machine section SHALL offer the iOS simulators view when a saved project declares the iOS simulator provider or the Xcode provider. When only the Xcode provider is declared, the view SHALL show the storage section without the worktree simulators.

#### Scenario: Only Xcode declared
- **WHEN** the only saved project declares the Xcode provider and not the iOS simulator provider
- **THEN** Machine offers the iOS simulators view, which shows the simulator storage alone
