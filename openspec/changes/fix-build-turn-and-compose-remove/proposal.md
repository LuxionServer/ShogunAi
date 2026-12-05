# Proposal

## Why

Testing a Spring Boot + Maven + Compose demo from scratch with 1.0.0 turned up two bugs that break the launch story:

- `taxilane hook build-turn` denies commands that only mention a build tool inside quoted text or a heredoc, such as `grep -nE "mvnw|gradle" README.md` or a `gh pr create` whose body says "Run `./mvnw test`". It splits the command on `|`, `(`, backticks and newlines without looking at quotes, so text inside a string becomes a fake command.
- `taxilane remove` leaves the worktree's Compose stack running, and the WorktreeRemove hook and the desktop app's Remove do too, while the published post says removing the worktree takes its Compose down. Afterwards `taxilane compose` lists the project as `worktree=removed` and points to `taxilane compose prune`, which doesn't touch running containers.

Both ship as 1.0.1 before the public launch.

## What Changes

- The build-turn hook reads the shell command the way a shell splits it: separators inside single or double quotes and the body of a heredoc are text, not commands. Only real invocations of `mvn`/`mvnw`, `gradle`/`gradlew`, `xcodebuild` and `swift build`/`swift test` claim a build slot, also after `cd` or inside `&&`, `||`, `;`, `|` chains and subshells. The installed `if` filters stay as they are: they only decide when Claude Code runs the hook, and the hook decides. Existing installations get the fix by upgrading, with no settings change.
- Removing a worktree takes its Compose project down by default when the repository declares the `docker-compose` provider: `taxilane remove`, `taxilane hook worktree-remove` and the desktop app's Remove run `docker compose down` for it after the folder is gone and remove the networks and built images it leaves, keeping its volumes, as `clean --down-compose-projects` does. **BREAKING** (behaviour): a removed worktree's containers no longer keep running.
- `taxilane remove` gains `--keep-compose-project` to leave the project as it is, and `--compose-volumes` to remove its volumes too.
- `taxilane compose` points to `taxilane compose down` when a removed worktree's project still exists, and keeps the `compose prune` hint for leftovers.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `build-turn`: the hook ignores tool names inside quoted text and heredocs.
- `command-line-tool`: `remove` and `hook worktree-remove` take the worktree's Compose project down; `compose` hints `compose down` for projects of removed worktrees.
- `worktree-workspace`: the desktop app's Remove takes the worktree's Compose project down.

## Impact

- `core`: `HeavyBuildCommand` (shell-aware splitting), `RemoveWorktreeUseCase` and `CleanUpWorktreesUseCase` (shared Compose teardown), engine wiring.
- `cli`: `remove` options, output and JSON, `hook worktree-remove`, `compose` hint, help text.
- `desktopApp`: Remove passes the Compose option and reports a failed teardown.
- Docs: `docs/guide/cli.md`, `docs/guide/providers.md` and their Spanish translations.
- Release 1.0.1 from `develop` once merged.
