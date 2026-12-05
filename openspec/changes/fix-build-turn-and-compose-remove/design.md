# Design

## Context

- `HeavyBuildCommand.unwrappedBuilds` splits the command with `Regex("[;&|()\n`]")` and then strips quotes from each word. A separator inside a string (`"mvnw|gradle"`, a backticked `./mvnw test` in a PR body, a heredoc line) therefore starts a fake segment whose first word is a build tool. The installed `if` filters (`Bash(*mvn*)` and so on) only decide whether Claude Code spawns the hook; every denial comes from this parser.
- `RemoveWorktreeUseCase` closes Herdr, Orca, the headless app, pools and AVDs, but never touches Compose. `CleanUpWorktreesUseCase` has a private `takeDownComposeProjects` that finds the worktree's project names (the derived name plus any recorded in `ComposeProjectRegistry`), runs `TakeDownComposeProjectsUseCase` on those Docker knows, then `RemoveComposeLeftoversUseCase` on their resources. The CLI passes `downComposeProjects` only when `.taxilane.json` declares `docker-compose`; the desktop cleanup dialog has it checked by default.
- Three callers remove a single worktree: `taxilane remove`, `taxilane hook worktree-remove` and the desktop app's Remove (`ProjectWorktrees.remove`).
- `TaxilaneCli.kt` is at 3316 of its 3363-line cap.

## Goals / Non-Goals

**Goals:**
- No denial for text that only mentions a build tool; same denials as today for real invocations.
- One teardown routine shared by clean and remove, so both behave the same.
- Existing installations fixed by upgrading the binary alone.

**Non-Goals:**
- A full shell parser: variable expansion, aliases, `eval`, `bash -c "<build>"` and builds inside `"$(...)"` aren't detected (they weren't reliably before either).
- A desktop option to keep the project or remove volumes on Remove; Clean and the Compose view already cover those.
- Multirepo group removal, which goes through its own flow.

## Decisions

### A small shell lexer instead of a regex split
`HeavyBuildCommand` walks the command once, tracking single quotes, double quotes (with `\` escapes) and backslash escapes outside quotes. Outside quotes, `;`, `&`, `|`, `(`, `)`, newline, backtick and `$(` end the current simple command; inside quotes everything is text. After a newline, if the finished line had a `<<` or `<<-` redirection, the lexer skips lines until one equal to the delimiter (quotes stripped, leading tabs ignored for `<<-`). Words are built with quotes removed, so `"./gradlew" 'test'` still reads as a build. The rest of the classification (launchers, assignments, light invocations, Windows suffixes) is unchanged.

Alternatives: keep the regex and add quote stripping before it (still breaks on heredocs and escaped quotes); bring in a shell-parsing library (a new dependency for one hook, and none on the JVM is maintained for POSIX sh).

The lexer goes in its own file (`ShellCommandSplitter.kt` in `domain/model`), keeping `HeavyBuildCommand` about classification.

### Keep the `if` filters
They're cheap prefilters: removing them would spawn the hook for every Bash call, and narrowing them (e.g. `Bash(./mvnw*)`) would miss `cd app && mvn verify`. Since they don't change, `hooks status` keeps reporting existing installations as installed, and upgrading to 1.0.1 is the whole migration.

### Shared `WorktreeComposeTeardown`
Move `takeDownComposeProjects` and `composeProjectNamesOf` out of `CleanUpWorktreesUseCase` into `WorktreeComposeTeardown(config, composeProjects, composeRegistry)` in `domain/usecase`, returning `ComposeTeardown(down, unavailable, resources)`. `CleanUpWorktreesUseCase` maps it to its existing report fields, so clean's behaviour and output don't change. `RemoveWorktreeUseCase` takes the same two ports and gains `downComposeProject` and `removeComposeVolumes` parameters (both `false` by default, so callers opt in as with clean) and a `compose: ComposeTeardown?` field in `WorktreeRemoval`. The teardown runs after the folder is removed and before the branch is deleted, and only when the removal succeeded, so a refused removal never stops the stack.

Alternative: run `TakeDownComposeProjectsUseCase` from each caller. Rejected: three copies of the name lookup and the leftover pass, which is exactly how remove drifted from clean.

### Callers decide from the provider declaration
- `taxilane remove`: `downComposeProject = declaresCompose && !--keep-compose-project`, `removeComposeVolumes = --compose-volumes`. `--keep-compose-project` with `--compose-volumes` is a usage error. Output reuses clean's lines (`took down Compose project …`, the leftovers report, `Docker isn't available (…), so the Compose project was kept`). JSON adds `composeProjectsDown` and `composeResources`, `null` when nothing was attempted.
- `taxilane hook worktree-remove`: `downComposeProject = declaresCompose`, volumes kept, problems on standard error, exit code unchanged.
- Desktop Remove: `downComposeProject = isComposeRepository`. Problems are shown through the existing cleanup issues notice, by building a `CleanupReport` with the removed path and the teardown's fields, so no new strings or composables are needed.

To stay under the `TaxilaneCli.kt` cap, the shared reporting of a teardown (text lines and the Docker-unavailable note) goes into a new `ComposeTeardownText.kt` in `cli`, used by both `clean` and `remove`.

### `compose` hint
`taxilane compose` prints `Run 'taxilane compose down' to take down the projects of removed worktrees.` when any listed project's owner is a removed worktree, before the existing prune hint.

## Risks / Trade-offs

- [A user relied on a removed worktree's containers staying up] → `--keep-compose-project`, documented in the release notes as a behaviour change.
- [`docker compose down` is slow, so `remove` takes longer] → it only runs when Docker knows the project; otherwise only `docker compose ls` runs, as in clean.
- [Lexer misses an exotic form and lets a build through] → the slot is then not claimed for that one build, which is the failure mode of a hook that can't read its input, already accepted by the spec. Denying text the user wrote is worse.
- [Heredoc delimiter never found] → the rest of the command is treated as heredoc text and nothing is denied, the same lenient choice.

## Migration Plan

Ship in 1.0.1 from `develop` (release branch, notes in both languages). Users upgrade with Homebrew, Scoop or the installer; no `hooks install` needed. Rollback is reinstalling 1.0.0.
