# emulator-provider Specification

## Purpose
Defines the emulator provider: an opt-in Android provider that gives each worktree its own emulator, with the AVD and window chosen per machine, a reserved console port delivered as `ANDROID_SERIAL`, and on-demand start, stop and status, without affecting repositories that don't declare it.

## Requirements

### Requirement: Opt-in emulator provider
Everything the emulator provider does SHALL apply only to repositories whose `.taxilane.json` declares `"providers": { "emulator": { … } }`. For any other repository the system SHALL NOT look for an Android SDK, list AVDs, query `adb`, reserve emulator ports, add `ANDROID_SERIAL`, nor show emulator settings, states or actions.

#### Scenario: Repository without the provider
- **WHEN** a repository doesn't declare the emulator provider and its worktree screen, configuration or environment is used
- **THEN** no emulator information or action appears, no Android tool runs, and the environment has no `ANDROID_SERIAL`

#### Scenario: Machine without an Android SDK
- **WHEN** the machine has no Android SDK and the repository doesn't declare the provider
- **THEN** Taxilane works as before with no error or warning about Android

### Requirement: Choose the AVD
The system SHALL choose the AVD for a worktree's emulator in this order: the AVD given for that start, the project's machine setting, the repository's preferred `avd` if it exists on the machine, and the first AVD the SDK lists. No AVD on the machine SHALL fail the start with an error that says how to create one.

#### Scenario: Machine setting wins over the repository's preference
- **WHEN** the repository prefers `Pixel_8_API_35` and the project's machine setting is `Medium_Phone_API_35`
- **THEN** the emulator starts `Medium_Phone_API_35`

#### Scenario: Preferred AVD missing on this machine
- **WHEN** the repository prefers an AVD that this machine doesn't have and no machine setting is set
- **THEN** the first listed AVD is used

#### Scenario: No AVD
- **WHEN** the SDK lists no AVD
- **THEN** starting fails with an error that suggests creating one in Android Studio's Device Manager

### Requirement: Find the Android SDK
The system SHALL locate the Android SDK, only when the emulator is needed, from `ANDROID_HOME`, then `ANDROID_SDK_ROOT`, then `sdk.dir` in the repository's `local.properties`, then `sdk.dir` in the `local.properties` of the Gradle builds in direct subfolders when the main folder isn't one, then the platform's default location, using its `emulator` and `platform-tools/adb` executables. A missing SDK SHALL fail with an error naming the places checked.

#### Scenario: SDK from local.properties
- **WHEN** neither variable is set and `local.properties` contains `sdk.dir=/opt/android-sdk`
- **THEN** `/opt/android-sdk/emulator/emulator` is used

#### Scenario: SDK from a nested build
- **WHEN** neither variable is set, the main folder has no `local.properties` and `android/local.properties` of the Gradle build `android/` contains `sdk.dir=/opt/android-sdk`
- **THEN** `/opt/android-sdk/emulator/emulator` is used

#### Scenario: SDK in the platform's default location
- **WHEN** neither variable is set and no `local.properties` names `sdk.dir`
- **THEN** the SDK is looked up in `~/Library/Android/sdk` on macOS, `~/Android/Sdk` on Linux and `%LOCALAPPDATA%\Android\Sdk` on Windows

#### Scenario: SDK not found
- **WHEN** no location contains the SDK and the user starts an emulator
- **THEN** the start fails with an error listing the variables and paths checked

### Requirement: Reserve an emulator port and export the serial
For a repository that declares the provider, the system SHALL reserve a worktree's console port when the worktree acquires its emulator from the emulator pool, the first time its emulator is started, not when its environment is resolved. The port SHALL be an even console port between 5554 and 5584 whose next port is also free, with the same stability and uniqueness rules as other reserved ports.

#### Scenario: New worktree
- **WHEN** a worktree of a repository with the provider is created and its environment is resolved
- **THEN** no console port is reserved and its environment has no `ANDROID_SERIAL`

#### Scenario: Serial in the environment
- **WHEN** a worktree acquired console port 5556 by starting its emulator
- **THEN** its environment contains `ANDROID_SERIAL=emulator-5556`, delivered by `taxilane env`, the `SessionStart` hook and the environment file

#### Scenario: Two worktrees
- **WHEN** two worktrees of the repository start their emulators
- **THEN** they get different console ports and different serials

#### Scenario: Ports exhausted
- **WHEN** all 16 console ports are reserved or busy and none of the reserving worktrees has a releasable emulator
- **THEN** starting fails with an error saying no emulator port is left and naming the worktrees that hold them

#### Scenario: Port released by the pool
- **WHEN** the pool releases a worktree's emulator to make room for another
- **THEN** that worktree's console port reservation is removed and its environment no longer contains `ANDROID_SERIAL`

#### Scenario: Released port is not reused at once
- **WHEN** port 5554 was just released and ports 5556 and 5558 are free
- **THEN** the next worktree to acquire gets 5556, not 5554

#### Scenario: Only a recently released port is free
- **WHEN** port 5554 was just released and every other port is reserved or busy
- **THEN** the next worktree to acquire gets 5554

#### Scenario: Affinity
- **WHEN** a worktree whose emulator was released starts it again and its previous port is free
- **THEN** it gets its previous port back

### Requirement: Start a worktree's emulator
Starting SHALL first acquire the worktree's emulator from the pool when the worktree doesn't hold one, then launch the worktree's own AVD on its console port, without audio unless asked, without a window when the machine setting or the start asks for it, detached from the caller, and wait until the device reports it has booted or a timeout passes. Starting an emulator that is already running SHALL succeed without launching another.

#### Scenario: Start and wait
- **WHEN** the user starts the emulator of a worktree whose serial is `emulator-5556`
- **THEN** the worktree's own AVD runs on port 5556, not in read-only mode, and the start returns once `emulator-5556` has booted

#### Scenario: First start acquires the port
- **WHEN** the user starts the emulator of a worktree that holds no console port and the pool has room
- **THEN** a console port is reserved, the emulator starts on it and the result names its serial

#### Scenario: Pool full
- **WHEN** the user starts the emulator of a worktree that holds no console port and no emulator in the full pool is releasable
- **THEN** nothing is reserved or launched and the start fails with the pool's error

#### Scenario: Already running
- **WHEN** `emulator-5556` is already online
- **THEN** starting reports it as running, launches nothing and renews the lease

#### Scenario: Without a window
- **WHEN** the project's machine setting asks for no window
- **THEN** the emulator is started with no window

#### Scenario: Without audio by default
- **WHEN** the user runs `taxilane emulator start` in a worktree of a repository that doesn't declare `"audio": true`
- **THEN** the emulator's command line contains `-no-audio`

#### Scenario: Boot timeout
- **WHEN** the device doesn't report a completed boot within the timeout
- **THEN** the start fails with an error, leaving the emulator running so it can finish booting

#### Scenario: Another worktree's emulator doesn't answer
- **WHEN** a worktree whose serial is `emulator-5560` starts its emulator while `emulator-5554`, held by another worktree, doesn't answer its boot property query
- **THEN** the start of `emulator-5560` succeeds once it has booted, and no error names `emulator-5554`

### Requirement: Stop and report a worktree's emulator
The system SHALL report a worktree's emulator as not acquired when the worktree holds no console port, and otherwise as stopped, booting, running or unresponsive from `adb`'s device list and boot property, unresponsive when it is listed but its boot property query gets no answer. It SHALL stop it by asking that emulator to exit through `adb -s <serial> emu kill`, keeping the worktree's reservation. Stopping an emulator that isn't running or isn't acquired SHALL succeed and change nothing.

#### Scenario: Status
- **WHEN** `adb` lists `emulator-5556` as a device whose boot has completed
- **THEN** the worktree's emulator is reported as running

#### Scenario: Status of an emulator that doesn't answer
- **WHEN** `adb` lists the worktree's `emulator-5556` as a device but its boot property query gets no answer
- **THEN** the status succeeds and reports `emulator-5556` as unresponsive, together with the advice to wait and check again, or stop it and start it again

#### Scenario: Not acquired
- **WHEN** a worktree never started its emulator
- **THEN** its emulator is reported as not acquired and no `adb` query is made for it

#### Scenario: Stop
- **WHEN** the user stops a running worktree emulator
- **THEN** that emulator exits, the others keep running, and the worktree keeps its serial

#### Scenario: Stop when stopped
- **WHEN** the worktree's emulator isn't running
- **THEN** stopping succeeds and nothing else happens

### Requirement: Query adb sparingly for emulator states
The desktop app SHALL read the emulator device list with a single `adb devices` call for all the reads made within the same 2 seconds, whichever projects or views ask for it. It SHALL query an emulator's boot property only until it has seen that emulator's boot completed, and again only after that emulator leaves the device list, stops being reported as `device`, or is stopped through Taxilane.

#### Scenario: Several Android projects checked together
- **WHEN** three projects that declare the emulator provider are checked in the same auto-refresh cycle
- **THEN** `adb devices` runs once for that cycle and all three projects report states from its output

#### Scenario: Booted emulator stays online
- **WHEN** `emulator-5556` has been reported as running and later device lists still show it as `device`
- **THEN** it keeps being reported as running without querying its boot property again

#### Scenario: Emulator restarted
- **WHEN** a running `emulator-5556` disappears from the device list and later shows up again as `device`
- **THEN** its boot property is queried again, and it's reported as booting until the boot completes

#### Scenario: Stopped through Taxilane
- **WHEN** the user stops `emulator-5556` from Taxilane and starts it again
- **THEN** its state is read fresh after the stop, and it's reported as booting until its boot property says the boot completed

### Requirement: Fail early when the emulator exits
While waiting for a started emulator to boot, the system SHALL notice when the emulator process exits and fail at once with an error that includes the last lines of its log, instead of waiting for the boot timeout.

#### Scenario: Broken AVD
- **WHEN** the chosen AVD's emulator process exits two seconds after starting
- **THEN** starting fails within a few seconds with the emulator's last log lines, and no timeout is waited

### Requirement: Tell the agent to start the emulator before using it
The `SessionStart` hint for a repository that declares the provider SHALL state that the agent must run `taxilane emulator start` before using the device, every time, because the device may have been released to another worktree since the session began, that the command prints the serial to use, and that when the pool is full it can be retried with `--wait`, run in the background.

#### Scenario: Hint after a session starts
- **WHEN** a session starts in a worktree of a repository with the provider
- **THEN** the hint says to run `taxilane emulator start` before installing the app or running instrumented tests, that the device may have been released, and that `taxilane emulator start --wait` in the background waits for a full pool

#### Scenario: Start after a release
- **WHEN** an agent's device was released and another worktree took its port, and the agent runs `taxilane emulator start`
- **THEN** the worktree acquires a device again and the output names the serial to use

### Requirement: Explain a released emulator
Reporting a worktree's emulator that was released to make room for another SHALL say that it was released, when, and for which worktree, until the worktree acquires an emulator again.

#### Scenario: Status after a release
- **WHEN** `TASK-1`'s emulator was released for `TASK-2` and `taxilane emulator status` runs in `TASK-1`
- **THEN** it reports the emulator as not acquired and says it was released for `TASK-2` and when

### Requirement: Choose which free console port to reserve
A worktree that held a console port before SHALL get the same one back when it is free. Otherwise the system SHALL prefer a free port that wasn't released recently over any recently released one, and use a recently released port only when no other is free.

#### Scenario: Previous port back
- **WHEN** a worktree whose emulator was released starts it again and its previous port is free
- **THEN** it gets its previous port back

#### Scenario: Recently released port avoided
- **WHEN** port 5554 was just released and ports 5556 and 5558 are free
- **THEN** the next worktree to acquire gets 5556, not 5554

#### Scenario: Recently released port as the last option
- **WHEN** port 5554 was just released and every other port is reserved or busy
- **THEN** the next worktree to acquire gets 5554

### Requirement: Export the emulator's serial
Once a worktree's console port is reserved, its environment SHALL contain `ANDROID_SERIAL=emulator-<port>`; before that it SHALL NOT contain `ANDROID_SERIAL`. A variable named `ANDROID_SERIAL` declared in `env` SHALL take precedence.

#### Scenario: Serial after the port is reserved
- **WHEN** a worktree acquired console port 5556 by starting its emulator
- **THEN** its environment contains `ANDROID_SERIAL=emulator-5556`

#### Scenario: No serial before the port is reserved
- **WHEN** a worktree of a repository with the provider is created and its environment is resolved
- **THEN** its environment has no `ANDROID_SERIAL`

#### Scenario: Declared serial wins
- **WHEN** the repository declares `ANDROID_SERIAL` in `env` and the worktree reserved console port 5556
- **THEN** the worktree's environment has the declared value of `ANDROID_SERIAL`

### Requirement: Every emulator start renews the lease
Every start of a worktree's emulator SHALL renew the worktree's lease, record the time as the emulator's last use, and print the serial to use.

#### Scenario: Start of a running emulator
- **WHEN** `emulator-5556` is already online and the user starts it
- **THEN** the lease is renewed, its last use is now and `emulator-5556` is printed

#### Scenario: Start of a stopped emulator
- **WHEN** the user starts the stopped emulator of a worktree whose serial is `emulator-5556`
- **THEN** the lease is renewed, its last use is now and `emulator-5556` is printed

### Requirement: One emulator that doesn't answer doesn't hold up the others
Reading emulator states SHALL query the boot property of each emulator it needs concurrently, each within a 5-second limit, and SHALL report an emulator whose query doesn't answer in time as unresponsive instead of failing the read. A read about one worktree's emulator SHALL query only that emulator.

#### Scenario: One hung emulator among healthy ones
- **WHEN** the emulator states are read while `emulator-5554` doesn't answer its boot property query and `emulator-5556` has booted
- **THEN** the read succeeds within about 5 seconds, reporting `emulator-5554` as unresponsive and `emulator-5556` as running

#### Scenario: Several hung emulators
- **WHEN** three listed emulators don't answer their boot property query
- **THEN** the read takes about 5 seconds, not 5 seconds per emulator, and reports all three as unresponsive

#### Scenario: Status of one worktree
- **WHEN** the worktree whose serial is `emulator-5560` asks for its emulator's status while `emulator-5556` doesn't answer
- **THEN** only `emulator-5560`'s boot property is queried, and the status answers without waiting for `emulator-5556`

#### Scenario: Unresponsive emulator asked again
- **WHEN** an emulator reported as unresponsive answers its boot property query on a later read
- **THEN** it is reported as booting or running from that answer

### Requirement: Explain an emulator that doesn't answer after starting
When the worktree's own emulator is still not answering `adb` at the end of the start's wait, the start SHALL fail with an error that names the emulator, says it is running but not answering `adb`, and tells the agent it can wait and start again, or stop it and start it again, without showing the internal `adb` command.

#### Scenario: The worktree's own emulator doesn't answer
- **WHEN** the worktree's `emulator-5560` is listed by `adb` but its boot property query keeps getting no answer until the boot timeout
- **THEN** the start fails with an error saying `emulator-5560` is running but not answering `adb`, that the agent can wait and run the start again, or stop it and start it again, and the error doesn't contain the `adb` command line

### Requirement: Explain a stop that gets no answer
When the emulator doesn't answer the request to exit, the stop SHALL fail with an error that names the emulator and its console port and tells the agent to end that emulator's process and start it again, without showing the internal `adb` command.

#### Scenario: Stop gets no answer
- **WHEN** the user stops the worktree's `emulator-5556` and `adb -s emulator-5556 emu kill` doesn't finish within its time limit
- **THEN** the stop fails with an error saying `emulator-5556` didn't answer the request to exit and that its emulator process, the one started on port 5556, has to be ended before starting it again

### Requirement: Keep the emulator's audio when asked
The emulator provider's declaration in `.taxilane.json` SHALL accept a boolean `audio` option, `false` by default, and `taxilane emulator start` SHALL accept `--audio`. Either one SHALL start the emulator without `-no-audio`. A non-boolean `audio` SHALL make the repository configuration invalid, and saving the repository settings SHALL keep the option.

#### Scenario: Repository keeps audio
- **WHEN** the repository declares `"providers": { "emulator": { "audio": true } }` and the user starts the emulator
- **THEN** the emulator's command line has no `-no-audio`

#### Scenario: One start with audio
- **WHEN** the repository doesn't declare `audio` and the user runs `taxilane emulator start --audio`
- **THEN** that emulator's command line has no `-no-audio`

#### Scenario: Invalid audio option
- **WHEN** the repository declares `"emulator": { "audio": "yes" }`
- **THEN** reading the repository configuration fails with an error saying `audio` must be `true` or `false`

#### Scenario: Option kept on save
- **WHEN** the repository declares `"emulator": { "audio": true }` and the user saves the repository settings in the desktop app
- **THEN** `.taxilane.json` still declares `"audio": true`

### Requirement: One AVD per worktree
The first time a worktree's emulator starts with a chosen AVD, the system SHALL clone that AVD into one owned by the worktree, named after the chosen AVD and the worktree, by copying its folder and its `.ini` file with their paths and the AVD's name changed to the clone's, and start the clone from then on. The clone's data SHALL survive the emulator's restarts and SHALL NOT be shared with other worktrees.

#### Scenario: First start clones the AVD
- **WHEN** a worktree's emulator starts for the first time with `Pixel_8_API_35`
- **THEN** a copy of `Pixel_8_API_35`'s folder and `.ini` is made for that worktree, its `.ini` points to the copied folder, and the emulator runs the copy

#### Scenario: Later starts reuse the clone
- **WHEN** a worktree whose `Pixel_8_API_35` clone exists starts its emulator again
- **THEN** nothing is copied and the emulator runs the existing clone, with the data it kept

#### Scenario: Two worktrees don't share data
- **WHEN** two worktrees start their emulators at the same time with `Pixel_8_API_35`
- **THEN** each one runs its own clone, in a different folder

#### Scenario: Interrupted clone
- **WHEN** a previous clone left the worktree's AVD folder without its `.ini` file
- **THEN** the next start deletes that folder and clones the AVD again

#### Scenario: Clone fails
- **WHEN** copying the chosen AVD fails, for example because the disk is full
- **THEN** the start fails with an error naming the AVD and the cause, nothing is launched, and no partial clone is left

#### Scenario: Chosen AVD without a folder
- **WHEN** the chosen AVD's `.ini` file names a folder that doesn't exist
- **THEN** the start fails with an error naming the AVD and the missing folder

### Requirement: Find the AVD folder
The system SHALL look for AVDs in `ANDROID_AVD_HOME`, then `avd` inside `ANDROID_EMULATOR_HOME`, then `avd` inside `ANDROID_USER_HOME`, then `.android/avd` in the user's home folder, using the first of them that is set.

#### Scenario: Default AVD folder
- **WHEN** none of the variables is set
- **THEN** AVDs are read from and cloned into `.android/avd` in the user's home folder

#### Scenario: AVD folder from a variable
- **WHEN** `ANDROID_AVD_HOME` is `/opt/avds`
- **THEN** AVDs are read from and cloned into `/opt/avds`

### Requirement: Hide worktree AVDs from AVD choices
The AVDs cloned for worktrees SHALL NOT be offered or counted as AVDs to choose from: not when choosing the AVD for a start, not in the project's AVD setting, and not in the installation check's AVD count.

#### Scenario: Clone not chosen as base
- **WHEN** the machine has `Pixel_8_API_35` and a worktree's clone of it, and no AVD is requested or set
- **THEN** the AVD chosen for a start is `Pixel_8_API_35`

#### Scenario: Clone not listed in the setting
- **WHEN** the user opens the project's AVD setting on a machine with `Pixel_8_API_35` and two worktree clones of it
- **THEN** only `Pixel_8_API_35` is offered

### Requirement: Delete a worktree's AVDs with the worktree
Removing a worktree, by `taxilane clean`, `taxilane remove` or the desktop app, SHALL stop the worktree's emulator when it is running and delete every AVD cloned for that worktree once its folder is removed, and report each deleted AVD. A worktree whose folder couldn't be removed SHALL keep its AVDs. An AVD that can't be deleted SHALL be reported without failing the removal.

#### Scenario: Cleaned worktree loses its AVD
- **WHEN** `taxilane clean --yes` removes a worktree that has a clone of `Pixel_8_API_35`
- **THEN** the clone's folder and `.ini` are deleted and the output says `deleted AVD <clone name>`

#### Scenario: Running emulator stopped first
- **WHEN** a worktree with a clone is removed while its emulator is running
- **THEN** once the folder is removed, its emulator is asked to exit, and the clone is deleted after the emulator has left `adb`'s device list

#### Scenario: Emulator doesn't exit
- **WHEN** the removed worktree's emulator is still listed by `adb` 30 seconds after being asked to exit
- **THEN** its clones are kept and the removal reports that the emulator didn't exit

#### Scenario: Removal fails
- **WHEN** Git can't remove the worktree's folder
- **THEN** the worktree's clones are kept and its emulator keeps running

#### Scenario: Worktree folder already missing
- **WHEN** `taxilane clean --yes` prunes a worktree whose folder was deleted and which has a clone
- **THEN** the clone is deleted

#### Scenario: Dry run
- **WHEN** `taxilane clean` without `--yes` lists a worktree that has a clone
- **THEN** it prints `would delete AVD <clone name>` and deletes nothing

#### Scenario: Other worktrees keep theirs
- **WHEN** one of two worktrees with clones of `Pixel_8_API_35` is removed
- **THEN** only the removed worktree's clone is deleted
