# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
