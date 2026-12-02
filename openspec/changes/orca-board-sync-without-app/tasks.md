## 1. Store and use case (core)

- [ ] 1.1 Replace `OrcaWorkspaceStore.boardStatuses`/`rememberBoardStatuses` with `OrcaBoardMemory`, `boardMemory()` and `rememberBoard(changes, keepOnly)`; implement the merge under the lock and the new `boardLookups` key in `JsonOrcaWorkspaceStore`, with tests for merging, pruning, unchanged writes and an old file without the key
- [ ] 1.2 `OrcaWorktreeSync`: read and record lookup times through the store instead of memory, record only the entries changed, and return `OrcaSyncResult(updated, failures)`; adapt `OrcaWorktreeSyncTest` and add tests for the limit across two sync instances and for `updated`
- [ ] 1.3 Add the `BackgroundCommandLauncher` port and make `NotificationSetup` extend it (`start` replacing `startInBackground`), adapting `HostNotificationSetup`, `AgentNotificationHook` and their fakes

## 2. Command line (cli)

- [ ] 2.1 Move the single-worktree sync out of `ShogunCli.kt` into `OrcaBoardCommands.kt`, keeping `open --orca` and `hook orca setup` behaviour and output
- [ ] 2.2 Parse `shogun orca sync [<target>] [--json]` (`CliCommand.OrcaSync`), with help text and usage errors
- [ ] 2.3 Run `orca sync`: resolve the target or every worktree, read agents and statuses, sync, print updated paths, warnings and the Orca-not-running message, exit codes, and the JSON output; tests with `FakeOrcaClient`
- [ ] 2.4 `hook agent-state` starts `orca sync <worktree>` in the background through the launcher when Orca is installed and the worktree isn't main or a multirepo folder; tests for each case with a fake launcher

## 3. Desktop app

- [ ] 3.1 Adapt `AppContainer.syncOrca` to the new result and keep the full sync's pruning

## 4. Docs and validation

- [ ] 4.1 Update `docs/agents.md`/`.es.md` (Orca's board section), `docs/guide/cli.md`/`.es.md` (`orca sync` and the `agent-state` hook) and `docs/architecture/infrastructure.md`/`.es.md` (`orca.json`)
- [ ] 4.2 Run `./gradlew test koverVerify` and fix any coverage gap
