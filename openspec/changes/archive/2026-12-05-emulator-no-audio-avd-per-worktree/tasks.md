# Tasks

## 1. No audio by default

- [x] 1.1 Add `audio: Boolean = false` to `EmulatorProvider`; parse it with `optionalBoolean` in `ProviderDeclarations.kt`, add it to the emulator's owned option fields and write it in `emulatorOptions` only when `true`; tests for parsing, the invalid value and the round trip
- [x] 1.2 `emulatorCommand` drops `-read-only` and adds `-no-audio` unless `audio`; `AndroidSdk.startEmulator` takes `audio`; update `SharedDeviceStatesAndroidSdk` and the test fakes
- [x] 1.3 `StartWorktreeEmulatorUseCase` takes `audio: Boolean? = null` and passes `audio ?: provider.audio`; tests for the default, the repository option and the per-start override
- [x] 1.4 `taxilane emulator start --audio` (parsing, start-only check, help text); CLI tests
- [x] 1.5 Keep `audio` when the desktop app saves the repository settings (check `RepositoryConfigDraft`); test

## 2. One AVD per worktree

- [x] 2.1 `AvdFolders` in `infrastructure/AvdFolders.kt`: AVD folder resolution, clone names and worktree keys, `clone` (copy with `cp -c -R` on macOS or a Java copy, lock cleanup, `config.ini` and `.ini` rewrite, leftover cleanup, failures), `worktreeAvds`, `delete`, `isWorktreeAvd`; tests with temporary folders and a fake executor
- [x] 2.2 New `AvdFailure` error carrying an `AvdProblem` (`CloneFailed`, `FolderMissing`, `DeleteFailed`) in `domain/model/AvdErrors.kt`, with their English and Spanish descriptions in the desktop app
- [x] 2.3 `AndroidSdk` gains `cloneAvd`, `worktreeAvds`, `deleteAvd`; `LocalAndroidSdk` delegates to `AvdFolders` and `listAvds` filters out worktree AVDs; `SharedDeviceStatesAndroidSdk` and fakes delegate; tests
- [x] 2.4 `StartWorktreeEmulatorUseCase` clones the chosen AVD and launches the clone; tests for the first start, reuse and a failed clone launching nothing

## 3. Delete a worktree's AVDs on removal

- [x] 3.1 `WorktreeAvdRemoval` (before: find clones and stop a running emulator; after: delete clones); tests
- [x] 3.2 Plug it into `WorktreeFolderRemoval` and carry `deletedAvds`/`avdFailures` through `HolderClosing`, `CleanupReport` and the removal report; wire it in `TaxilaneEngine`; tests for clean, remove and a failed folder removal keeping the clones
- [x] 3.3 CLI: `deleted AVD …` and failures in `clean` and `remove`, `would delete AVD …` in the dry run, `avdsDeleted` in their JSON; tests
- [x] 3.4 Desktop app: the cleanup result counts deleted AVDs (English and Spanish); test

## 4. Docs and validation

- [x] 4.1 Document `audio`, `--audio`, the per-worktree AVD and its deletion in `docs/guide/configuration.md`, `docs/guide/cli.md`, `docs/guide/providers.md` and their `.es.md` translations
- [x] 4.2 `./gradlew test koverVerify` passes
- [x] 4.3 Code review (`code-review high`), fixes, tests again
- [x] 4.4 Check with real emulators, in an isolated AVD folder, that two worktrees started at once keep separate data across a restart (see design's Risks)

