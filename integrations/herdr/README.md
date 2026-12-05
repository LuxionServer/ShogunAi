# Taxilane plugin for Herdr

A rescue path for worktrees [Herdr](https://herdr.dev) creates in repositories managed by [Taxilane](https://github.com/CiroFeliu/Taxilane). The recommended flow is to create worktrees from Taxilane and open them with its "Open in Herdr" action; this plugin covers the ones created from Herdr's "New worktree", `herdr worktree create` or its API anyway.

## Install

The plugin calls the `taxilane` command, so install Taxilane first and check that `taxilane` is on the `PATH` of the shell you start Herdr from (Herdr's server keeps that shell's environment; restart it with `herdr server stop` after installing `taxilane`). Then:

```bash
herdr plugin install CiroFeliu/Taxilane/integrations/herdr
```

## What it does

On Herdr's `worktree.created` event it runs `taxilane hook herdr`, which provisions the new worktree exactly like `taxilane provision <path>`: the files declared in the repository's `.taxilane.json` and `.worktreeinclude`, the local files of its Taxilane project, its reserved ports and its environment file. When the repository has a Taxilane project and the worktree is outside its worktrees folder, it also shows a Herdr notification recommending creating worktrees from Taxilane.

On Herdr's `worktree.removed` event (removing a worktree from Herdr's UI or `herdr worktree remove`) it runs the same command, which deletes the removed worktree's branch if Git considers it merged and keeps it otherwise, only in repositories with a Taxilane project. Existing installs get this with `herdr plugin update`.

Each run, with the files it copied or its error, shows up in:

```bash
herdr plugin log
```

See [Using with agents](https://github.com/CiroFeliu/Taxilane/blob/main/docs/agents.md#herdr) for the recommended flow and how the per-worktree environment reaches agents running in Herdr.
