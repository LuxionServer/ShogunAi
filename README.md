# Taxilane

**English** · [Español](./README.es.md)

ShogunAi is now Taxilane.

Run several AI coding agents in parallel on the same machine without them stepping on each other.

A Git worktree isolates an agent's code, but an agent needs more than code to work: the local files the build expects, its own ports, its own emulator or simulator, and build daemons and caches that don't collide with its neighbour's. Taxilane gives every worktree that whole environment, ready the moment the agent starts.

![Taxilane's Active view: two worktrees whose agent is waiting for you, two with an agent working and two with unfinished work, across two projects](docs/assets/control-tower.png)

Watch the 2-minute video and read the write-up in [Parallel agents without collisions](https://cirofeliu.es/blog/parallel-agents-without-collisions/), or reproduce it yourself with the [demo repository](https://github.com/CiroFeliu/taxilane-demo).

It's built in two parts:

- **The `taxilane` command and hooks**, where the work happens. Claude Code, Codex, Cursor, Herdr or a plain script create, provision and clean their worktrees through it.
- **The desktop app, a control tower**, to see it all. Across every project, it shows which agent is working where, which one is waiting for you, and the state of each worktree, including the ones other tools created.

## What each agent gets

- **Its own worktree and branch**: a new `feature/` or `fix/` branch, or one that already exists.
- **The local files it needs to build**, such as Android's `local.properties` or `.env` files, declared in a `.taxilane.json` versioned in the repository or in Claude Code's `.worktreeinclude`.
- **Its own ports and variables**, declared once in `.taxilane.json` and delivered to the agent's shell by `taxilane env` or the session hook.
- **Its own devices and bounded build resources**, through providers: an Android emulator, an iOS simulator, capped Gradle daemons and a shared Xcode compilation cache. Repositories that don't need them never see them.
- **A clean exit**: merged or missing worktrees are listed and removed with `taxilane clean`.

## The control tower

- An "Active" view, across all your projects, of the worktrees with an agent working, with work waiting for you or still in progress.
- A catalog of projects, each with its own base repository, worktrees folder and agent command.
- One click to open a worktree in the terminal, the IDE, the file manager or Herdr, or to copy the command that starts your agent there.
- If you move a repository, update its path and the app re-links its worktrees (`git worktree repair`).

## Installation

### macOS (Homebrew)

```bash
brew tap CiroFeliu/taxilane
brew trust --tap CiroFeliu/taxilane
brew install --cask taxilane
```

> [!IMPORTANT]
> Recent Homebrew versions only load casks from non-official taps you trust. Run `brew trust --tap CiroFeliu/taxilane` after `brew tap` and before `brew install`, or Homebrew refuses to load the cask.

> [!NOTE]
> Homebrew picks the installer for your Mac's architecture (Apple Silicon or Intel) automatically. The app is signed and notarized by Apple, so macOS opens it without warnings.

### Windows (winget or Scoop)

The `CiroFeliu.Taxilane` package isn't in winget yet; until it is, download `Taxilane-<version>.msi` from the [latest release](https://github.com/CiroFeliu/Taxilane/releases/latest), or use Scoop.

```powershell
winget install CiroFeliu.Taxilane
```

```powershell
scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane
scoop install taxilane
```

> [!NOTE]
> Scoop also provides the `taxilane` command, without needing Java.

### Manual download

Download the installer for your operating system from the [latest release](https://github.com/CiroFeliu/Taxilane/releases/latest):

| Operating system | Installer |
|---|---|
| macOS (Apple Silicon) | `-arm64.dmg` |
| macOS (Intel) | `-x64.dmg` |
| Windows | `.msi` |
| Linux | `.deb` |

Install it like any other desktop app and open it. You don't need a JDK or any development tools: the installer bundles its own runtime.

### The `taxilane` command

Whatever way you installed Taxilane, the app can set the command up for you: Preferences > Claude Code shows whether `taxilane` is available and offers "Install command-line tool" when it isn't. It needs no Java and no download, and it's what Claude Code's hooks run. On Windows it adds one folder of your profile to your user `PATH`; restart your terminal and Claude Code afterwards. The manual options:

- **Homebrew**: installed with the Cask; `taxilane --version` works in a new terminal.
- **Scoop**: installed with the app; `taxilane --version` works in a new terminal, with no Java needed.
- **Linux (`.deb`)**: the app's launcher is the command. Link it once: `sudo ln -s /opt/taxilane/bin/Taxilane /usr/local/bin/taxilane`.
- **Windows (winget or `.msi`), or without installing the app**: download `taxilane-<version>.zip` from the release, unzip it and add its `bin` folder to your `PATH`. It needs Java 21 or later.

## Basic usage

1. **Create a project** — the first time you open the app it offers to add one. Click "Add project" (also in the sidebar and in File, Shift+Cmd/Ctrl+N) and choose the repository folder with the picker, or drop the folder on the window. The name, the worktrees folder next to the repository and the main branch are filled in from it, and you can edit them before adding the project. Optionally add local files that must be copied to each new worktree on this machine.
2. **See what's going on** — the app opens on "Active": the worktrees, across all your projects, with an agent working, with work waiting for you or still in progress, grouped by state. "All worktrees" lists everything, and selecting a project in the sidebar shows its worktrees. Right-click it to edit or remove it; removing a project never touches its repository or worktrees.
3. **Create a worktree** — enter the task id and the branch type (`feature` or `fix`); the app creates the worktree and the branch, and copies the files the repository and the project declare. To work on a branch you already have, switch to "Existing branch" and pick it from the list.
   To share what a worktree needs with everyone who clones the repository, add a `.taxilane.json` at its root with gitignore-style patterns; every file Git doesn't track that matches one is copied into each new worktree, at the same path. A `.worktreeinclude` (Claude Code's file) is read the same way. The "Move to .taxilane.json" button in the project configuration writes your local files into it, and its "Repository configuration" section turns providers on and edits the per-worktree environment without writing the JSON by hand.

   ```json
   { "copy": ["/local.properties", ".env*", ".idea/runConfigurations/"] }
   ```

4. **Start working** — click "Copy command" on a worktree and paste it in your terminal to open your AI agent there.
5. **Remove a worktree** — when you finish a task, remove it from the list, optionally deleting the local branch too. The main worktree can't be removed.

The app is in English by default; you can switch to Spanish in Preferences (Settings… in the Taxilane menu on macOS, File > Preferences elsewhere, Cmd/Ctrl+Comma), next to the theme. Your choice is remembered between restarts, as are the last project you had open, the window's size and position, and whether the sidebar is collapsed (View > Toggle sidebar, Cmd/Ctrl+Backslash).

### Keyboard shortcuts

Use Cmd on macOS and Ctrl elsewhere.

| Shortcut | Action |
|---|---|
| Cmd/Ctrl+K | Command palette: jump to any view, project, worktree or action |
| Cmd/Ctrl+1, Cmd/Ctrl+2 | Show Active, show All worktrees |
| Cmd/Ctrl+N | New worktree |
| Shift+Cmd/Ctrl+N | Add project |
| Cmd/Ctrl+S | Save the project's settings |
| Cmd/Ctrl+F | Find in the worktree list |
| Shift+Cmd/Ctrl+C | Copy the selected worktree's launch command |
| Cmd/Ctrl+Backspace | Delete the selected worktree (asks first) |
| Cmd/Ctrl+R | Reload |
| Cmd/Ctrl+Backslash | Toggle the sidebar |
| Cmd/Ctrl+Comma | Preferences |

In the command palette, the arrows move through the results, Enter runs the highlighted one and Cmd/Ctrl+Enter copies a worktree's launch command.

## Command line

`taxilane` works on the Git repository that contains the current directory, using its project from the desktop app if there is one:

```bash
taxilane new TASK-123                # new feature/TASK-123 worktree, provisioned; prints its path
taxilane new --branch hotfix/login   # worktree for an existing branch
taxilane provision ../other-worktree # copy the declared files into a worktree made by another tool
taxilane status                      # every worktree with its changes, divergence and merged state
taxilane clean --yes                 # remove merged or missing worktrees (without --yes it only lists them)
eval "$(taxilane env)"               # load this worktree's variables from .taxilane.json "env" (ports, …)
```

Run `taxilane help` for every option, or see the [command-line reference](./docs/guide/cli.md). Without a project in the app, `taxilane new` needs `--worktrees-root <dir>`. Everything `.taxilane.json` accepts is in [Configuration](./docs/guide/configuration.md).

### With AI agents

Make `claude --worktree` create its worktrees through Taxilane by adding the hooks to `.claude/settings.json`:

```json
{
  "hooks": {
    "WorktreeCreate": [{ "hooks": [{ "type": "command", "command": "taxilane hook worktree-create" }] }],
    "WorktreeRemove": [{ "hooks": [{ "type": "command", "command": "taxilane hook worktree-remove" }] }],
    "SessionStart": [{ "hooks": [{ "type": "command", "command": "taxilane hook session-start" }] }]
  }
}
```

`SessionStart` gives each session its worktree's own variables, such as a dev server port, declared in `.taxilane.json` (`"env": { "PORT": "${port}" }`). Recipes for Herdr, Cursor, Codex, direnv and any other tool are in [Using with agents](./docs/agents.md).

## Providers

A repository turns on providers in its `.taxilane.json` to give each worktree what its stack needs:

```json
{ "providers": { "gradle": { "daemonMaxHeap": "2g" }, "emulator": {}, "ios-simulator": {}, "xcode": { "compilationCache": true } } }
```

- **Gradle**: see and stop the Gradle and Kotlin daemons every worktree build leaves behind, and bound their memory and lifetime.
- **Android emulator**: each worktree gets its own emulator and `ANDROID_SERIAL` the first time it starts one, so parallel agents don't install on each other's devices.
- **iOS simulator** (macOS): each worktree gets its own simulator and `IOS_SIMULATOR_UDID` the first time it starts one, for `xcodebuild` and KMP tests.
- **Xcode** (macOS): see and delete orphaned DerivedData, and share compilations between worktrees.

Emulators, simulators and Gradle daemons share machine-wide pools whose limits follow a capacity profile chosen in Preferences (Automatic from the machine's memory and cores by default): when a pool is full, the least recently used idle device is released to make room.

How to set up each one is in [Providers](./docs/guide/providers.md). Repositories without a provider never see any of this.

## Reporting a problem

Found a bug or want to suggest a change? [Open an issue](https://github.com/CiroFeliu/Taxilane/issues/new/choose) with the bug report or the feature request form.
The repository is public, so replace real paths, private repository names, company names and secrets with generic placeholders.

## Development

Want to build the project from source or contribute? Start with [`docs/getting-started.md`](./docs/getting-started.md).

## Documentation

The documentation is published at [taxilane.dev/docs](https://taxilane.dev/docs/).

The user guide, architecture and design decisions are in [`/docs`](./docs) (English and Spanish), served with MkDocs:

```bash
pip install -r requirements-docs.txt
mkdocs serve
```

## License

[Apache License 2.0](./LICENSE)
