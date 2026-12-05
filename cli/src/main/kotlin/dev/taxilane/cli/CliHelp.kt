package dev.taxilane.cli

internal object CliHelp {

    private val sections: Map<String, String> = linkedMapOf(
        "new" to """
  new <task-id> [--fix] [--from <ref>] [--fetch] [--json]
                              Create a worktree on a new feature/ (or fix/) branch and print its path;
                              the branch starts at the current worktree's HEAD unless --from is given
  new --branch <branch> [--fetch]
                              Create a worktree for an existing branch and print its path; a branch that
                              exists only on origin gets a local branch tracking it
      --fetch                 Fetch from origin first, so the start point or branch is current
      --worktrees-root <dir>  Folder for the worktree when the repository has no Taxilane project
      --json                  Print one JSON object instead of the path; never asks about post-creation commands
  new <task-id> [--repos <alias>[,<alias>...]] [--fix] [--fetch] [--json]
                              In a multirepo: create the group's worktrees, one per repository, each on the
                              same feature/ (or fix/) branch from its repository's origin/<base> and in its
                              project's worktrees folder; without --repos, from the multirepo folder, the
                              default repositories; repositories already on the branch are left as they are
""".trimIndent(),
        "provision" to """
  provision [<path>] [--json] Copy or link the declared files into an existing worktree and run its
                              post-creation commands (default: current directory)
  provision --check [<path>]  List the declared files a worktree is missing, has stale or doesn't link;
                              exit code 3 when there are any, and nothing is changed
                              --json prints one JSON object instead of text and never asks a question
""".trimIndent(),
        "trust" to """
  trust [<path>] [--yes] [--revoke] [--json]
                              Show the post-creation commands the repository declares and whether they are
                              approved on this machine; approve them (--yes skips the question) or revoke;
                              --json prints one JSON object and approves only with --yes
""".trimIndent(),
        "status" to """
  status [--json]             List the repository's worktrees with their state; in a multirepo folder, its
                              groups (the same branch in several repositories) and the ungrouped worktrees
""".trimIndent(),
        "base" to """
  base [<task id | path | branch>] [--set <branch>] [--json]
                              Print the branch the worktree's branch was created from, the base for its pull
                              request (default: the current worktree); exit code 1 when none is recorded;
                              --set records it, for worktrees created by other tools or to correct it;
                              stored as branch.<branch>.gh-merge-base, which gh pr create also reads
""".trimIndent(),
        "overlap" to """
  overlap [<task id | path | branch>] [--all] [--json]
                              List the files that more than one worktree of the repository changes against
                              its own base (commits, uncommitted and untracked changes), with each worktree's
                              branch and base; inside a worktree or with a target, only the files it shares;
                              --all includes the files .taxilane.json declares in overlap.ignore
""".trimIndent(),
        "remove" to """
  remove <task id | path | branch> [--force] [--delete-branch | --force-delete-branch] [--json]
                              Remove one worktree and stop its emulator, simulator and idle Gradle daemons;
                              refused while it has changes, is locked or has an agent running unless --force;
                              --delete-branch also deletes its branch when it is merged into its base or the main branch,
                              --force-delete-branch deletes it even if it is not merged;
                              --json prints one JSON object instead of text
""".trimIndent(),
        "open" to """
  open <task id | path | branch> --herdr [--agent <name>] [--json]
                              Open the worktree in Herdr with its environment and the project's agent
                              (--agent picks another of the project's agents by name), or focus its
                              workspace when Herdr already has it open;
                              --json prints one JSON object instead of text
  open <task id | branch> --herdr [--json]
                              In a multirepo folder: open every worktree of the group, each under its
                              repository's space with its environment and its project's agent
  open --herdr [--json]       In a multirepo folder: open the multirepo's agent in a workspace of its own
  open <task id | path | branch> --orca [--agent <name>] [--json]
                              Open the worktree in Orca under its repository, in a focused terminal with its
                              environment and the project's agent, or focus the terminal of its live agent;
                              starts Orca when it isn't running
  open <task id | branch> --orca [--json]
                              In a multirepo folder: open every worktree of the group in Orca, each under
                              its repository with its environment and its project's agent
  open --orca [--json]        In a multirepo folder: open the multirepo's agent in Orca's workspace for the
                              folder; a folder that isn't a Git repository must be added in Orca's app first
  open <task id | path | branch> [--agent <name>] [--json]
                              Without --herdr or --orca: open in the runner chosen in the desktop app's
                              Settings, or the first installed of Herdr and Orca
""".trimIndent(),
        "orca" to """
  orca sync [<task id | path | branch>] [--json]
                              Update the worktree's board status, comment and pull request or issue links
                              in Orca (default: every worktree of the repository); never starts Orca, and
                              exit code 1 when Orca isn't running or an update failed
""".trimIndent(),
        "repair" to """
  repair [--json]             Re-link the worktrees after the repository or the worktrees folder moved
""".trimIndent(),
        "clean" to """
  clean [--yes] [--delete-branches] [--stop-gradle-daemons] [--stop-maven-daemons] [--stop-emulators]
        [--delete-simulators] [--delete-derived-data] [--down-compose-projects [--compose-volumes]] [--json]
                              List merged or missing worktrees; remove them with --yes
                              (--stop-gradle-daemons / --stop-maven-daemons / --stop-emulators: also
                              stop their idle Gradle daemons / their idle Maven daemons / their
                              emulators; --delete-simulators: also delete
                              their iOS simulators and orphaned Taxilane simulators;
                              --delete-derived-data: also delete orphaned Xcode DerivedData;
                              --down-compose-projects: also take down the Docker Compose projects of
                              the removed worktrees and remove their networks and built images,
                              keeping their volumes unless --compose-volumes is given;
                              --json: print one JSON object instead of text);
                              in a multirepo folder, the groups whose worktrees are all merged and have no
                              agent, with the same options
""".trimIndent(),
        "multirepo" to """
  multirepo init [--worktrees-root <dir>] [--name <name>] [--use-worktrees-root | --keep-worktrees-folder] [--yes] [--json]
                              Make the current folder a multirepo (outside any repository or at the top of a
                              workspace repository); new worktrees folders are proposed under --worktrees-root
                              (default: ../<folder>-worktrees). In a folder that already has a declaration
                              (e.g. one that moved), review and approve it as 'trust' does (--yes skips the
                              question) and register its repositories' projects instead. Either way, forget
                              the known multirepos whose folder no longer exists
  multirepo show [--json]     Show the multirepo's name, repositories, projects, bases, defaults and agent
  multirepo trust [<folder>] [--yes | --revoke] [--json]
                              Review a declaration's name, repositories, paths and worktrees root and approve
                              it on this machine; only approved multirepos apply. --revoke forgets it,
                              also when the folder is a known multirepo whose declaration can't be read
  multirepo name <name> | --clear [--json]
                              Set the name the multirepo is shown with (default: its folder's name)
  multirepo add-repo <alias> <path> [--use-worktrees-root | --keep-worktrees-folder] [--json]
                              Add a repository, reusing its project or registering one, and propose
                              <worktrees-root>/<alias> as its project's worktrees folder (asked unless given)
  multirepo remove-repo <alias> [--json]
                              Remove a repository from the multirepo; its project and worktrees stay
  multirepo defaults <alias>[,<alias>...] | --clear [--json]
                              Set the repositories 'taxilane new <id>' covers in the multirepo folder
  multirepo agent <command> [--name <name>] [--headroom] [--json]
                              Set the agent 'taxilane open --herdr' runs in the multirepo folder, kept on
                              this machine and never in the declaration; --headroom wraps it with
                              'headroom wrap'
  multirepo workspace set [--alias <alias>] [--default] | clear | detect [--json]
                              Declare the workspace repository (the multirepo folder, when it's a Git
                              repository), turn it off, or remove the setting so it's detected again
  multirepo env [--json]      List the variables the multirepo shares with its repositories' worktrees
  multirepo env set <alias> <name> <template> [--json]
                              Add or replace a shared variable of a repository, e.g.
                              env set app API_URL 'http://localhost:${'$'}{port:api.http}'
  multirepo env unset <alias> <name> [--json]
                              Remove a shared variable
  multirepo worktrees-root <dir> [--json]
                              Set the folder under which worktrees folders are proposed
  multirepo delete [--json]   Remove the declaration; projects, worktrees and branches are left as they are
""".trimIndent(),
        "project" to """
  project add [<path>] [--json]
                              Register the repository as a project of the desktop app, with the app's
                              defaults, unless it already is (default: the current directory)
  project list [--json]       List the registered projects with their repository
  project remove [<path>] [--json]
                              Unregister the repository's project; the repository and its worktrees stay
""".trimIndent(),
        "app" to """
  app [<path>] [--settings]   Open the desktop app on the repository's project, registering it first if needed
                              (--settings: open its settings); outside a repository it just opens the app
""".trimIndent(),
        "gradle" to """
  gradle [--json]             List the Gradle and Kotlin daemons with their memory, state and worktree
  gradle stop [<pid>...] [--json]
                              Stop idle daemons (all of them, or only the given ones); busy ones are kept
""".trimIndent(),
        "stacks" to """
  stacks [--json]             Show the stacks detected in the repository (Gradle, Android, Xcode, Maven,
                              Docker Compose) and the providers they suggest; nothing is changed
""".trimIndent(),
        "maven" to """
  maven [--json]              List the Maven daemons (mvnd) with their memory, state and worktree
  maven stop [<pid>...] [--json]
                              Stop idle Maven daemons (all of them, or only the given ones); busy ones and
                              ones whose state is unknown are kept
""".trimIndent(),
        "compose" to """
  compose [--json]            List the Docker Compose projects of the worktrees with their status, and
                              the volumes, networks and images left by removed worktrees
  compose up [<worktree>] [--build] [--json] [-- <args>...]
                              Start the services of the worktree (or the current one) detached, with its
                              COMPOSE_PROJECT_NAME and ports; arguments after -- go to docker compose
  compose build [<worktree>] [--json] [-- <args>...]
                              Build the services of the worktree with its environment
  compose down [<worktree>] [--volumes] [--json]
                              Take down the projects of removed worktrees (or of the given worktree);
                              volumes are kept unless --volumes is given
  compose prune [--volumes] [--yes] [--json]
                              List the networks and built images left by removed worktrees; remove them
                              with --yes (volumes too with --volumes; pulled images are never removed)
                              (repositories with "providers": { "docker-compose": {} } in .taxilane.json)
""".trimIndent(),
        "pool" to """
  pool status [--json]        Show the emulator, iOS simulator and Gradle daemon pools: the limit of the
                              machine's capacity profile, how many are in use and which worktree holds each
  pool trim [--json]          Stop idle Gradle daemons, longest idle first, until they are within the limit
  pool acquire <name> [<path>] [--wait] [--wait-timeout <minutes>] [--json]
                              Take a slot of a pool declared under "pools" in .taxilane.json and run its
                              acquire command; running it again renews the lease. When the pool is full and
                              no slot has an expired lease, wait in line with --wait (30 minutes at most, or
                              --wait-timeout); `pool status` also lists the repository's pools
  pool release <name> [<path>] [--json]
                              Run the pool's release command and free the worktree's slot
""".trimIndent(),
        "xcode" to """
  xcode [--json]              List Xcode DerivedData and Swift .build folders of the worktrees, orphans and compilation cache
  xcode clean [--json]        Delete orphaned Xcode DerivedData folders on the machine
  xcode clean --swift-build [--json]
                              Delete the .build folders of the worktrees not in use instead
  xcode trim [--dry-run] [--json]
                              Release DerivedData and .build folders until they are within the quota in Preferences (automatic by default)
""".trimIndent(),
        "hook" to """
  hook worktree-create        Claude Code WorktreeCreate hook: create and provision the worktree, print its path
  hook worktree-remove        Claude Code WorktreeRemove hook: remove the worktree, delete its branch if merged
  hook session-start          Claude Code SessionStart hook: export the worktree's environment and give the session Taxilane's workflow rules
  hook agent-state            Claude Code UserPromptSubmit, Notification, Stop and SessionEnd hook: record the session's state
                              and update the worktree's card in Orca in the background
  hook desktop-turn           Claude Code PreToolUse hook: take the desktop turn before Claude's computer use or Orca's orca computer
                              acts on the desktop, or block the call while another worktree holds it
  hook build-turn             Claude Code PreToolUse hook: block a Gradle, Maven, xcodebuild or swift build|test command run
                              outside the build turn and tell the agent to run it with taxilane build run --
  hook herdr                  Herdr plugin hook: provision worktrees on worktree.created, delete merged branches on worktree.removed
  hook orca setup|archive     Orca orca.yaml scripts: provision the worktree at ORCA_WORKTREE_PATH on setup,
                              free its emulator, simulator and idle Gradle daemons on archive
""".trimIndent(),
        "hooks" to """
  hooks install|uninstall [--project] [--yes] [--json]
                              Add or remove every Taxilane hook in Claude Code's user settings
                              (--project: the repository's .claude/settings.json); shows what changes
                              and asks first unless --yes is given
  hooks install --herdr [--yes] [--json]
                              Reinstall Taxilane's Herdr plugin from the repository when it is broken
                              or missing; shows the Herdr commands and asks first unless --yes is given
  hooks status [--json]
                              Say whether the hooks are installed, outdated or missing, in the user
                              settings and in the current repository's, and whether Herdr's plugin is
                              installed, disabled, broken or missing
""".trimIndent(),
        "doctor" to """
  doctor [--json]             Check Git, the PATH, the taxilane command, Claude Code's hooks, Claude Code, Herdr,
                              Orca and every project's local files, with the fix for each problem; nothing
                              is changed; exit code 1 when a check failed
""".trimIndent(),
        "android" to """
  android [--json]            Show Google's android CLI: where it is, its version, whether its usage metrics
                              are on and which agents have its android-cli skill
  android metrics on|off [--json]
                              Allow its metrics, or keep them off (default): agents are told to pass --no-metrics
""".trimIndent(),
        "guide" to """
  guide [<topic>] [--plain]   Print Taxilane's workflow rules for agents that apply here (topics: worktrees,
                              parallel, resources, cleanup); the others are listed after them, marked with
                              what they need; --plain prints every rule without looking at the directory
  guide --migrate [--file <path>]
                              Print every rule with its id and an instruction for an agent to propose,
                              without applying, the lines of an AGENTS.md that repeat them
  guide install|uninstall [--agent codex|gemini | --project | --file <path>] [--yes] [--json]
                              Add or remove a block that points to 'taxilane guide' in an agent's user-level
                              instructions file, the repository's AGENTS.md or another file; shows what
                              changes and asks first unless --yes is given
  guide status [--file <path>] [--json]
                              Say whether the block is installed, outdated or missing in each known file
""".trimIndent(),
        "simulator" to """
  simulator start|stop|status [<path>] [--device <type>] [--runtime <runtime>] [--json]
                              Boot (and wait for), shut down or show the worktree's iOS simulator; the first
                              start creates it, releasing the least recently used idle one if the pool is full
  simulator start [--wait] [--wait-timeout <minutes>]
                              When the pool is full and none can be released, wait in line for one
                              (30 minutes at most by default) instead of failing
                              (repositories with "providers": { "ios-simulator": {} } in .taxilane.json)
  simulator gradle-init install|uninstall [--yes]
                              Make every project's KMP iOS simulator tests use IOS_SIMULATOR_UDID
  simulator storage [--json]  List the machine's simulator runtimes with their size, last use and users, the
                              unavailable devices and the dyld caches (macOS)
  simulator runtime delete <runtime> [--yes] [--json]
                              Delete one runtime, named by its identifier, name or version; without --yes, say
                              what would be deleted. Runtimes in use, bundled with Xcode or with a booted
                              simulator are refused
  simulator clean-unavailable [--yes] [--json]
                              Delete the simulator devices whose runtime is gone; without --yes, list them
""".trimIndent(),
        "emulator" to """
  emulator start|stop|status [<path>] [--avd <name>] [--no-window] [--audio] [--json]
                              Start (and wait for), stop or show the worktree's Android emulator; the first
                              start reserves its console port, releasing the least recently used idle one if
                              the pool is full, and copies the AVD into one of the worktree's own; emulators
                              start without audio unless --audio or "audio": true in .taxilane.json; when the
                              worktree is open in Orca, the start also shows the emulator in its emulator view
  emulator start [--wait] [--wait-timeout <minutes>]
                              When the pool is full and none can be released, wait in line for one
                              (30 minutes at most by default) instead of failing
                              (repositories with "providers": { "emulator": {} } in .taxilane.json)
""".trimIndent(),
        "headless" to """
  headless start [<path>] [--visible] [--fresh] [--json]
                              Launch the worktree's Compose Desktop app in the background on macOS, without
                              taking focus, and hide it (--visible leaves its window shown); --fresh empties
                              its isolated home first; starting a running app hides it again
  headless capture [<path>] [--output <file>] [--json]
                              Save a PNG of the app's window, even while it's hidden or covered
  headless stop|status [<path>] [--json]
                              Stop the app, or show its state, log and the macOS permissions it needs
                              (repositories with "providers": { "desktop-app": { "module": ":desktopApp" } })
""".trimIndent(),
        "desktop" to """
  desktop acquire [<path>] [--wait] [--wait-timeout <minutes>] [--json]
                              Take the machine's desktop turn before driving the desktop with computer use;
                              acquiring again renews it; it expires on its own after the turn duration
                              (10 minutes by default); --wait waits in line while another worktree holds it
                              (30 minutes at most by default) instead of failing
  desktop release [<path>] [--json]
                              Give the turn back; Claude Code's Stop and SessionEnd hooks also release it
  desktop status [--json]     Show who holds the desktop, until when, and who waits for it
""".trimIndent(),
        "build" to """
  build run [--wait-timeout <minutes>] -- <command> [<arguments>]
                              Run a heavy build in one of the machine's build slots: wait in line while they are
                              all taken (30 minutes at most by default), run the command here, free the slot when
                              it ends and exit with its exit code; the slots follow the capacity profile
  build status [--json]       Show the build slots in use, the command each runs, and who waits for one
""".trimIndent(),
        "device" to """
  device list [--all] [--json]
                              List the connected Android devices, iPhones and iPads with their connection,
                              whether they are lent to agents and who holds them; --all adds the recorded
                              devices that aren't connected, with when they were last seen
  device acquire [<path>] [--android|--ios] [--name <alias-or-name>] [--model <text>] [--json]
                              Give the worktree a lent, connected physical device no other worktree holds,
                              and print its TAXILANE_ANDROID_DEVICE_SERIAL or TAXILANE_IOS_DEVICE_UDID to export;
                              acquiring again renews its lease; a device whose lease expired is taken over
  device acquire [--wait] [--wait-timeout <minutes>]
                              Wait in line until a matching device is connected and free
                              (30 minutes at most by default) instead of failing
  device release [<path>] [--android|--ios] [--json]
                              Give the worktree's physical devices back, without changing anything on them
  device status [<path>] [--json]
                              Show the worktree's physical devices, their serial or UDID and lease, why it
                              lost the last one, and its place in line
  device lend|withdraw|forget <device> [--json]
                              Lend a recorded device to agents, withdraw it (releasing it if held) or
                              forget it; <device> is its id, alias or name
  device rename <device> <alias> [--json]
                              Give a recorded device an alias, unique among the recorded devices
""".trimIndent(),
        "env" to """
  env [<path>] [--format sh|dotenv|json]
                              Print the worktree's environment from .taxilane.json "env"
                              (sh prints export lines for: eval "$(taxilane env)")
""".trimIndent(),
        "migrate" to """
  migrate [--check] [--yes] [--json]
                              Clean what ShogunAi left on this machine and in the current repository: the
                              old user folder, files, hooks, Herdr plugin, init scripts, launcher and app;
                              asks first unless --yes; --check only lists them (exit code 1 when any is
                              left); --json asks nothing and changes nothing without --yes
""".trimIndent(),
        "help" to """
  help                        Show this help
""".trimIndent(),
        "version" to """
  --version                   Show the version
""".trimIndent(),
    )

    fun forCommand(name: String): String =
        "Usage: taxilane $name [options]\n\n" + sections.getValue(name).lines().joinToString("\n") { "  $it".trimEnd() } + "\n"

    val commandNames: Set<String> = sections.keys - setOf("help", "version")

    val USAGE: String = """
Usage: taxilane <command> [options]

Commands:
""".trimIndent() + "\n" + sections.values.joinToString("\n") { section -> section.lines().joinToString("\n") { "  $it".trimEnd() } } + "\n\n" + """
Works on the Git repository containing the current directory. Files to copy come from the
repository's .taxilane.json and .worktreeinclude, and from the desktop app's project if there is one.
""".trimIndent() + "\n"
}
