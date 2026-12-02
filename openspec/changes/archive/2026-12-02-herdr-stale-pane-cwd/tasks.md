# Tasks

## 1. Core

- [x] 1.1 Write failing tests first: the launch command starts with `cd -- '<folder>' &&` (POSIX) or `Set-Location -LiteralPath '<folder>' -ErrorAction Stop;` (Windows) with paths containing spaces and quotes; an idle pane whose shell is `Lost` or `At` another folder is replaced (new pane split, stale pane closed) and one `At` the worktree is reused; the timeout error carries the lost folder when the pane output contains Claude Code's message
- [x] 1.2 Add `HerdrShellDirectory` to `HerdrPaneProcesses`, `readPane` to the `HerdrClient` port, and parse them in `CliHerdrClient` with `CliHerdrClientTest` cases from the captured JSON (healthy shell, shell without `cwd`, shell not listed, unreadable pane)
- [x] 1.3 Implement the `cd` prefix, `paneForAgent` and the lost-folder hint in `HerdrAgentLauncher`, and the replacement in `OpenWorktreeInHerdrUseCase` and `OpenMultirepoAgentInHerdrUseCase`; `FakeHerdrClient` supports lost and other-folder shells and pane output

## 2. Command line and desktop app

- [x] 2.1 Make the end-to-end fake `herdr` read the agent after the `cd` prefix and assert the prefix in `RunnerEndToEndTest`; `./gradlew :cli:e2eTest` passes
- [x] 2.2 Explain a lost folder in the desktop app's English and Spanish error texts and technical details; `StringsTest` covers it

## 3. Verification

- [x] 3.1 Run `./gradlew test koverVerify` with 100% of lines and branches in `core` and `cli`
- [x] 3.2 With the user's permission, open a throwaway worktree with `shogun open --herdr`, quit the agent, delete and recreate its folder, open it again and check the agent starts

