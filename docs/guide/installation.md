# Installation

Taxilane ships as a desktop app with the `taxilane` command built in. You don't need a JDK or any development tools: every installer bundles its own runtime.

## macOS (Homebrew)

```bash
brew install --cask CiroFeliu/taxilane/taxilane
```

Homebrew taps the repository, picks the installer for your Mac's architecture (Apple Silicon or Intel) automatically, and links the `taxilane` command. Homebrew only loads casks from non-official taps you trust, and installing by the full name trusts this one, so `brew upgrade --cask taxilane` works afterwards. The app is signed and notarized by Apple, so macOS opens it without warnings.

## Windows (winget)

```powershell
winget install CiroFeliu.Taxilane
```

`winget upgrade CiroFeliu.Taxilane` updates it to each new release. This installs the app only; for the `taxilane` command see below.

## Windows (Scoop)

```powershell
scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane
scoop install taxilane
```

Scoop installs the app without administrator rights, adds a Start menu shortcut and provides the `taxilane` command, which uses the runtime bundled in the app (no Java needed). `scoop update taxilane` updates both.

## Manual download

Download the installer for your operating system from the [latest release](https://github.com/CiroFeliu/Taxilane/releases/latest):

| Operating system | Installer |
|---|---|
| macOS (Apple Silicon) | `-arm64.dmg` |
| macOS (Intel) | `-x64.dmg` |
| Windows | `.msi` |
| Linux | `.deb` |

Install it like any other desktop app and open it.

## Updates

The desktop app tells you when a newer release is out and reminds you how to update it for the way you installed it; see [Updates](desktop-app.md#updates) for what it checks and how to turn it off. With Homebrew, Scoop and winget you can also update whenever you like: `brew upgrade --cask taxilane`, `scoop update taxilane` or `winget upgrade CiroFeliu.Taxilane`. A new release can reach those package managers a few minutes after it is published.

## The `taxilane` command

The desktop app can install it for you, whichever way you installed Taxilane: open Preferences, find Claude Code and activate "Install command-line tool". It uses the app's own bundled runtime, so it needs no Java and no download, and the same button appears next to the hooks' "Install" when the command is missing (the hooks can't be installed until it is available). On macOS and Linux it links the app's launcher as `taxilane` in a user-writable folder already on your `PATH`, or in `~/.local/bin` (the app shows the line to add to your shell profile if that folder isn't on your `PATH`). There, "your `PATH`" is your login shell's: an app opened from the Dock or Finder gets a minimal `PATH`, so at start-up the app asks your shell (`$SHELL -l -i`) for its own, and if the shell doesn't answer within a few seconds it uses its own `PATH` plus `/opt/homebrew/bin`, `/usr/local/bin`, `~/.local/bin` and `~/.cargo/bin`. The app reads it once, so restart it after changing your shell profile. Everything the app starts gets that same `PATH`: Git, post-creation commands, a Herdr server and its panes, so `taxilane` and your other tools are found there too. The `taxilane` command itself uses the `PATH` it was started with, followed by those same usual folders. On Windows it writes `taxilane.cmd` in `%USERPROFILE%\.taxilane\bin` and adds that folder to your user `PATH`, with no administrator rights; restart your terminal and Claude Code afterwards. "Remove command-line tool" undoes only what the app created. A development build (`./gradlew run`) has no launcher to expose and shows the manual steps instead.

By hand:

| How you installed Taxilane | How to get `taxilane` |
|---|---|
| Homebrew | Already installed with the Cask; `taxilane --version` works in a new terminal. |
| Scoop | Already installed with the app; `taxilane --version` works in a new terminal, with no Java needed. |
| Linux (`.deb`) | The app's launcher is the command. Link it once: `sudo ln -s /opt/taxilane/bin/Taxilane /usr/local/bin/taxilane`. |
| Windows (winget or `.msi`), or without installing the app | Download `taxilane-<version>.zip` from the release, unzip it and add its `bin` folder to your `PATH`. It needs Java 21 or later. |

The Windows `.msi` launcher has no console, so with winget or the `.msi` use the zip for the command, or install with Scoop instead. See the [command-line reference](cli.md) for what it does.

## Moving from ShogunAi

ShogunAi is now Taxilane. The first time Taxilane runs, it moves `~/.shogunai` to `~/.taxilane`, and until January 10, 2027 it keeps reading the old names of every file it uses. After that date the old names stop working.

- Homebrew moves the `shogunai` cask to `taxilane` once you trust the new cask: `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai`. Without the trust step, `brew upgrade` leaves ShogunAi as it is.
  If your Homebrew still lists the tap as `cirofeliu/shogunai` and the upgrade keeps skipping it, install Taxilane by its full name instead: `brew uninstall --cask shogunai && brew install --cask CiroFeliu/taxilane/taxilane`.
- Scoop needs the new manifest: `scoop uninstall shogunai; scoop install taxilane`.
- winget: `winget install CiroFeliu.Taxilane`. The `.msi` replaces ShogunAi whichever way it was installed.
- A `shogun` command keeps working during the transition: it prints a notice on standard error and runs `taxilane`.

While ShogunAi left something behind (its folder, a repository's `.shogunai.json`, hooks, the Herdr plugin, init scripts, its launcher or `ShogunAi.app`), every command and the desktop app say so. [`taxilane migrate`](cli.md#migrate), or "Migrate" in the app, cleans it up. On macOS, Taxilane is a new app for the system, so it asks again for permission to control other apps and to send notifications.

## Optional tools

Taxilane only needs Git. Some features use other tools when they're present, and are hidden or report a clear error when they aren't:

| Tool | Used for |
|---|---|
| Git LFS | Repositories that use LFS: without it, creating a worktree fails and asks you to install it. |
| `ps`, `lsof` (macOS, Linux) | Detecting the agents running in a worktree and listing Gradle daemons. |
| Android SDK (`emulator`, `adb`) | The [Android emulator provider](providers.md#android-emulator). |
| Google's [`android` CLI](https://developer.android.com/tools/agents/android-cli) | Agents in repositories with the emulator provider use it on their worktree's emulator; see [Providers › Google's Android CLI](providers.md#googles-android-cli). The installation check reports it as optional, and warns when its `android-cli` agent skill is installed. |
| Xcode and `simctl` (macOS) | The [iOS simulator](providers.md#ios-simulator) and [Xcode](providers.md#xcode) providers. |
| [Herdr](https://herdr.dev) | "Open in Herdr" and the Herdr plugin; see [Using with agents](../agents.md#herdr). |
| [Orca](https://onorca.dev) 1.4.243 or newer | "Open in Orca", Orca's agent states and the `orca.yaml` hooks; see [Using with agents](../agents.md#orca). Taxilane looks for `orca` (and, on Linux, only `orca-ide`, since `orca` there is usually GNOME's screen reader). Opening a worktree may set its repository to show non-Orca worktrees in Orca. Orca's agent states come from its own Claude Code hooks; `orca agent hooks off` removes them if you use Orca without its states, and Taxilane then falls back to Claude Code's session registry. |
