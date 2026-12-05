# Tasks

## 1. Build-turn hook reads the command as a shell does

- [ ] 1.1 Add regression tests to `HeavyBuildCommandTest` for the reported cases (quoted `mvnw|gradle` pattern, backticked build in a quoted PR body, heredoc body, quoted separators before a real build, escaped quotes, `<<-` heredocs) and see them fail against the current parser
- [ ] 1.2 Add `ShellCommandSplitter` in `core/.../domain/model` (quotes, escapes, `$(`, backticks, heredocs) and use it from `HeavyBuildCommand`; verify the new and existing `HeavyBuildCommandTest` cases and `BuildCommandsTest` pass
- [ ] 1.3 Add a CLI test in `BuildCommandsTest` showing `hook build-turn` prints nothing for a `gh pr create` body that mentions `./mvnw test`, and verify it passes
- [ ] 1.4 Document in `docs/guide/cli.md` (`hook build-turn`) and its Spanish translation that quoted text and heredoc bodies aren't read as commands, and that upgrading is enough for installed hooks

## 2. Shared Compose teardown

- [ ] 2.1 Extract `WorktreeComposeTeardown` and `ComposeTeardown` from `CleanUpWorktreesUseCase`; verify the existing cleanup tests pass unchanged
- [ ] 2.2 Give `RemoveWorktreeUseCase` the Compose ports and `downComposeProject`/`removeComposeVolumes`, wire them in `ProjectEngine`, and add use case tests (taken down with volumes kept, volumes removed, not requested, Docker unavailable, removal refused leaves the project alone)

## 3. CLI remove, hook and compose hint

- [ ] 3.1 Parse `--keep-compose-project` and `--compose-volumes` in `parseRemove` (conflict is a usage error) with `ParseArgumentsTest` cases
- [ ] 3.2 Take the project down in `taxilane remove` and `hook worktree-remove` when the repository declares `docker-compose`, sharing the report text with `clean` in a new `ComposeTeardownText.kt`; add JSON fields `composeProjectsDown` and `composeResources`; cover with `TaxilaneCliTest` cases (taken down, kept, volumes, no provider, Docker unavailable, JSON, hook)
- [ ] 3.3 Print the `taxilane compose down` hint in `taxilane compose` when a removed worktree's project exists, with a test
- [ ] 3.4 Update the CLI help (`CliHelp.kt`) and `docs/guide/cli.md`, `docs/guide/providers.md` and their Spanish translations for remove's Compose behaviour, its options and JSON fields, the hook and the new hint

## 4. Desktop Remove

- [ ] 4.1 Pass `downComposeProject = isComposeRepository` from `ProjectWorktrees.remove` and show teardown problems through the cleanup issues notice, with a test in the desktop app's worktree tests
- [ ] 4.2 Mention in `docs/guide/desktop-app.md` and its Spanish translation that Remove takes the Compose project down

## 5. Verification

- [ ] 5.1 Run `./gradlew test koverVerify` and fix any rule that fails
- [ ] 5.2 Check the built CLI end to end on a scratch repository with the docker-compose provider: `new`, `compose up`, `remove --force` leaves no running project; and pipe the reported commands into `hook build-turn` to see no denial

## Workflow follow-up

- Run `code-review high`, fix what holds up.
- Archive the change and update `docs/roadmap.md`/`.es.md` if affected.
- Implementation commit, push, PR to `develop` assigned to CiroFeliu.
- After merge: `release/1.0.1` with `.github/release-title` and release notes in both languages, PR to `main`.
