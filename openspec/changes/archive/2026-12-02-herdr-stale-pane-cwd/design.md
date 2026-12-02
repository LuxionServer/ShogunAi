# Design

## Context

`HerdrAgentLauncher` types the agent command into a pane with `herdr pane run` and waits for Herdr to detect an agent. `reusablePane` reuses a workspace's single pane when it has no live agent, `herdr pane list` places it in the worktree (`foreground_cwd`, else `cwd`) and `herdr pane process-info` shows its shell at the prompt. Neither check notices a shell whose current directory was deleted or remounted: the path in `pane list` is unchanged.

Read-only output captured from Herdr on macOS (paths replaced by placeholders):

```json
{"id":"cli:pane:process_info","result":{"process_info":{"foreground_process_group_id":8540,"foreground_processes":[{"argv":["-zsh"],"argv0":"zsh","cmdline":"-zsh","cwd":"/home/dev/projects/TASK-123","name":"zsh","pid":8540}],"pane_id":"w3F:p1","shell_pid":8540},"type":"pane_process_info"}}
```

For a shell whose current directory no longer exists, the bug report shows Herdr omits `cwd` from that process entry (`lsof` prints `cwd info error: No such file or directory` for the same pid). `herdr pane read <pane> --source recent --lines <n> --format text` prints the pane's recent text as plain text, not JSON, and exits with 1 and a JSON error for an unknown pane.

## Decisions

### Change into the folder in the typed command

The typed line becomes `cd -- '<folder>' && <command>` with the folder quoted by `ShellQuoting.posix`, and `Set-Location -LiteralPath '<folder>' -ErrorAction Stop; <command>` on Windows, where the pane's shell is PowerShell (the same split `OpenWorktreeInOrcaUseCase` makes with `HostOs.current().isWindows`, taken as a launcher parameter so tests cover both). `-ErrorAction Stop` makes a failed `Set-Location` end the line, like `&&`. fish 3 accepts the POSIX form too; its single quotes only differ for backslashes, which macOS and Linux worktree paths don't contain in practice.

This alone fixes the reported failure, since a `cd` to an absolute path resolves it against the current mount. The error keeps naming the agent command, not the typed line, because that is what the user reruns.

### Replace a pane whose shell lost its folder

`HerdrPaneProcesses` gains `shellDirectory`: `At(path)` when the foreground process whose pid is `shell_pid` has a `cwd`, `Lost` when that entry is listed without `cwd`, and `Unknown` when the shell isn't listed (an older Herdr, or no `foreground_processes`). Only `Lost` and `At` a different folder mean the shell is stale; `Unknown` keeps today's behaviour, so a Herdr without the field never makes ShogunAi close panes.

`HerdrAgentLauncher.paneForAgent` replaces `reusablePane` and returns `Reuse(pane)`, `Replace(pane)` or `Split`. On `Replace`, the use cases split a new pane in the worktree (with its environment) from the existing one and close the stale pane before launching. Closing it is safe: it is the workspace's only pane, it has no live agent and its shell is at its prompt, and a shell without its folder is useless anyway. A pane `pane list` places in another folder is still kept, as today.

### Explain a lost folder on timeout

`HerdrClient.readPane` returns the pane's recent text, or `null` when Herdr can't read it (default `null` for test doubles). On timeout the launcher reads the last 50 lines and, when they contain "current directory no longer exists" (Claude Code's message, matched ignoring case), sets `lostFolder` on `HerdrAgentNotStarted`. The message function lives in `domain/model/Herdr.kt` because `WorktreeError.kt` is at its length cap; the class keeps its two lines.

## Manual check

On macOS with Herdr 0.9.5, a throwaway worktree was opened with `shogun open --herdr`, its agent quit, and its folder copied, deleted and moved back, so the pane's shell kept a current directory on the deleted folder (its inode differed from the new folder's). Herdr and `lsof` still reported the old path for that shell, so the pane was reused rather than replaced, and the `cd` prefix is what made the agent start. Herdr only omits `cwd` when the system can't name the directory at all, as after the remount in the bug report; the replacement covers that case and the prefix covers both.

## Risks

- Herdr changes `process-info` and starts omitting `cwd` for healthy shells: ShogunAi would replace an idle pane at each reopen. The pane is idle, so nothing is lost but its scrollback.
- Typing `cd` into a shell that isn't POSIX or PowerShell (e.g. nushell) may fail; the timeout error still reports it.
