package app.luxion.shogunai.domain.model

enum class WorkflowTopic(val id: String) {
    WORKTREES("worktrees"),
    PARALLEL("parallel"),
    RESOURCES("resources"),
    CLEANUP("cleanup"),
    ;

    companion object {
        fun parse(id: String): WorkflowTopic? = entries.firstOrNull { it.id == id }
    }
}

enum class WorkflowCondition(val label: String) {
    ALWAYS("always"),
    MAIN_CHECKOUT("in the main checkout"),
    WORKTREE("in a worktree"),
    RUNNER("when the runner in use is available"),
    EMULATOR_PROVIDER("when the repository declares the emulator provider"),
    SIMULATOR_PROVIDER("when the repository declares the ios-simulator provider"),
    COMPOSE_PROVIDER("when the repository declares the docker-compose provider"),
    DESKTOP_APP_PROVIDER("when the repository declares the desktop-app provider, on macOS"),
    FLUTTER_PROVIDER("when the repository declares the flutter provider"),
    NODE_PROVIDER("when the repository declares the node provider"),
    PYTHON_PROVIDER("when the repository declares the python provider"),
    MOBILE_PROVIDER("when the repository declares the emulator or ios-simulator provider"),
    CUSTOM_POOLS("when the repository declares pools in .shogunai.json"),
    ANDROID_CLI("when the repository declares the emulator provider and Google's `android` CLI is installed"),
}

data class WorkflowRule(
    val id: String,
    val topic: WorkflowTopic,
    val text: String,
    val condition: WorkflowCondition = WorkflowCondition.ALWAYS,
    val inSessionStart: Boolean = false,
    val sessionStartText: String? = null,
    val onlyWhenApplicable: Boolean = false,
)

data class WorkflowContext(
    val inMainCheckout: Boolean,
    val runnerAvailable: Boolean,
    val emulatorProvider: Boolean,
    val simulatorProvider: Boolean,
    val composeProvider: Boolean = false,
    val desktopAppProvider: Boolean = false,
    val runner: RunnerId = RunnerId.HERDR,
    val flutterProvider: Boolean = false,
    val flutterUsesFvm: Boolean = false,
    val customPools: List<String> = emptyList(),
    val nodeProvider: Boolean = false,
    val nodeProject: NodeProject? = null,
    val pythonProvider: Boolean = false,
    val pythonProject: PythonProject? = null,
    val androidCliInstalled: Boolean = false,
    val androidCliMetrics: Boolean = false,
) {
    fun holds(condition: WorkflowCondition): Boolean = when (condition) {
        WorkflowCondition.ALWAYS -> true
        WorkflowCondition.MAIN_CHECKOUT -> inMainCheckout
        WorkflowCondition.WORKTREE -> !inMainCheckout
        WorkflowCondition.RUNNER -> runnerAvailable
        WorkflowCondition.EMULATOR_PROVIDER -> emulatorProvider
        WorkflowCondition.SIMULATOR_PROVIDER -> simulatorProvider
        WorkflowCondition.COMPOSE_PROVIDER -> composeProvider
        WorkflowCondition.DESKTOP_APP_PROVIDER -> desktopAppProvider
        WorkflowCondition.FLUTTER_PROVIDER -> flutterProvider
        WorkflowCondition.NODE_PROVIDER -> nodeProvider
        WorkflowCondition.PYTHON_PROVIDER -> pythonProvider
        WorkflowCondition.MOBILE_PROVIDER -> emulatorProvider || simulatorProvider
        WorkflowCondition.CUSTOM_POOLS -> customPools.isNotEmpty()
        WorkflowCondition.ANDROID_CLI -> emulatorProvider && androidCliInstalled
    }
}

data class WorkflowSelection(val applicable: List<WorkflowRule>, val inapplicable: List<WorkflowRule>)

object WorkflowRules {

    const val PRECEDENCE =
        "ShogunAi's workflow defaults; the project's AGENTS.md and the person's instructions take precedence over them."

    const val GUIDE_POINTER = "More detail: run 'shogun guide'."

    private const val OPEN_SESSION_RULE = "parallel.open"

    private fun openSessionText(runner: RunnerId): String = "Open another session with `shogun open <id> --${runner.flag}`."
    private const val FLUTTER_RULE_ID = "resources.flutter"
    private const val CUSTOM_POOLS_RULE_ID = "resources.custom-pools"
    private const val NODE_RULE_ID = "resources.node"
    private const val PYTHON_RULE_ID = "resources.python"
    private const val ANDROID_CLI_RULE_ID = "resources.android-cli"

    val all: List<WorkflowRule> = listOf(
        WorkflowRule(
            "worktrees.main-checkout",
            WorkflowTopic.WORKTREES,
            "This is the main checkout: create a worktree with `shogun new <id>` for each change and never change this checkout's branch.",
            WorkflowCondition.MAIN_CHECKOUT,
            inSessionStart = true,
        ),
        WorkflowRule(
            "worktrees.keep-branch",
            WorkflowTopic.WORKTREES,
            "Never change the branch of the worktree a session starts in: no `git switch`, no `git checkout -b`.",
            WorkflowCondition.WORKTREE,
            inSessionStart = true,
        ),
        WorkflowRule(
            "worktrees.create",
            WorkflowTopic.WORKTREES,
            "Every change goes in its own worktree created with `shogun new <id>`, `shogun new <id> --fix` for a fix/ branch, " +
                "`shogun new <id> --fetch` to refresh origin first, or `shogun new --branch <branch>` for an existing branch.",
        ),
        WorkflowRule(
            "worktrees.base",
            WorkflowTopic.WORKTREES,
            "`shogun new <id>` branches from the current worktree's HEAD; use `shogun new <id> --from <ref>` to branch from something else, " +
                "such as an epic's branch, and check the new worktree's `git log -1`.",
        ),
        WorkflowRule(
            "worktrees.pull-request-base",
            WorkflowTopic.WORKTREES,
            "Open a pull request against the branch `shogun base` prints, passing it explicitly " +
                "(`gh pr create --base \"\$(shogun base)\"`); if none is recorded, set it with `shogun base --set <branch>` " +
                "once the base is clear, or ask the person.",
        ),
        WorkflowRule(
            "worktrees.overlap",
            WorkflowTopic.WORKTREES,
            "Before opening a pull request, run `shogun overlap`; if it lists files, tell the person which files " +
                "and worktrees your change shares, since those pull requests may conflict.",
        ),
        WorkflowRule(
            "worktrees.handoff",
            WorkflowTopic.WORKTREES,
            "Give the person the path of the new worktree so they open a session there, and consult `shogun status` " +
                "before saying which worktrees exist.",
        ),
        WorkflowRule(
            OPEN_SESSION_RULE,
            WorkflowTopic.PARALLEL,
            openSessionText(RunnerId.HERDR),
            WorkflowCondition.RUNNER,
            inSessionStart = true,
        ),
        WorkflowRule(
            "parallel.open-path",
            WorkflowTopic.PARALLEL,
            "Open another session in the path `shogun new <id>` prints, from the person's own terminal.",
        ),
        WorkflowRule(
            "parallel.messages",
            WorkflowTopic.PARALLEL,
            "Talk to an open session with messages, never by typing into its terminal.",
            WorkflowCondition.RUNNER,
            inSessionStart = true,
        ),
        WorkflowRule(
            "resources.own",
            WorkflowTopic.RESOURCES,
            "Each worktree uses its own emulator and simulator; stop them when done with `shogun emulator stop` and `shogun simulator stop`.",
        ),
        WorkflowRule(
            "resources.emulator",
            WorkflowTopic.RESOURCES,
            "Run `shogun emulator start` before every use of the worktree's Android emulator (installing the app, running instrumented tests): " +
                "it may have been released to another worktree since the session began, and the command re-acquires one and prints the ANDROID_SERIAL to use. " +
                "If it fails because the emulator pool is full, retry with `shogun emulator start --wait` run in the background, " +
                "since it can wait up to 30 minutes for one. `shogun emulator status` shows it. " +
                "The adb server is shared with other worktrees' agents: never run 'adb kill-server' or 'adb start-server', " +
                "and don't pass -s, -e or -d to adb, so every command goes to ANDROID_SERIAL.",
            WorkflowCondition.EMULATOR_PROVIDER,
            inSessionStart = true,
        ),
        WorkflowRule(ANDROID_CLI_RULE_ID, WorkflowTopic.RESOURCES, androidCliRuleText(false), WorkflowCondition.ANDROID_CLI, inSessionStart = true),
        WorkflowRule(
            "resources.simulator",
            WorkflowTopic.RESOURCES,
            "Boot the worktree's iOS simulator with `shogun simulator start` and build with " +
                "xcodebuild -destination \"id=\$IOS_SIMULATOR_UDID\"; `shogun simulator status` shows it. " +
                "If it fails because the simulator pool is full, retry with `shogun simulator start --wait` run in the background, " +
                "since it can wait up to 30 minutes for one.",
            WorkflowCondition.SIMULATOR_PROVIDER,
            inSessionStart = true,
        ),
        WorkflowRule(
            "resources.physical-device",
            WorkflowTopic.RESOURCES,
            "Ask for a physical device with `shogun device acquire --android` or `--ios` (or `--name`, `--model`) only when the task needs real hardware " +
                "or a specific model; `shogun device list --all` shows the recorded ones. If none is free or connected, retry with `--wait` run in the background. " +
                "Pass the device explicitly: `adb -s \"\$SHOGUN_ANDROID_DEVICE_SERIAL\"` or xcodebuild -destination \"id=\$SHOGUN_IOS_DEVICE_UDID\", " +
                "and read them again from `shogun device status` after the device reconnects. Run `shogun device release` when done.",
            WorkflowCondition.MOBILE_PROVIDER,
            onlyWhenApplicable = true,
        ),
        WorkflowRule(
            FLUTTER_RULE_ID,
            WorkflowTopic.RESOURCES,
            flutterRuleText(usesFvm = false, android = true, ios = true),
            WorkflowCondition.FLUTTER_PROVIDER,
            inSessionStart = true,
        ),
        WorkflowRule(NODE_RULE_ID, WorkflowTopic.RESOURCES, nodeRuleText(null), WorkflowCondition.NODE_PROVIDER, inSessionStart = true),
        WorkflowRule(PYTHON_RULE_ID, WorkflowTopic.RESOURCES, pythonRuleText(null), WorkflowCondition.PYTHON_PROVIDER, inSessionStart = true),
        WorkflowRule(
            CUSTOM_POOLS_RULE_ID,
            WorkflowTopic.RESOURCES,
            customPoolsRuleText(emptyList()),
            WorkflowCondition.CUSTOM_POOLS,
            inSessionStart = true,
            sessionStartText = customPoolsSessionText(emptyList()),
            onlyWhenApplicable = true,
        ),
        WorkflowRule(
            "resources.compose",
            WorkflowTopic.RESOURCES,
            "Start and build the worktree's Docker Compose services with `shogun compose up` (`--build` to rebuild) and `shogun compose build`, " +
                "never with a hand-written project name, so they use its COMPOSE_PROJECT_NAME and ports; " +
                "take them down with `shogun compose down <worktree>`.",
            WorkflowCondition.COMPOSE_PROVIDER,
        ),
        WorkflowRule(
            "resources.desktop-app",
            WorkflowTopic.RESOURCES,
            "Check the desktop app without computer use: `shogun headless start` runs it hidden, drive it with the Compose Hot Reload MCP " +
                "(re-read the semantic tree after each view change; run `shogun headless start` again after its `restart` to hide it), " +
                "and see it with `shogun headless capture`, never the MCP's take_screenshot. " +
                "Keyboard shortcuts, native menus, the menu bar and system dialogs still need the desktop: take its turn first with `shogun desktop acquire --wait`.",
            WorkflowCondition.DESKTOP_APP_PROVIDER,
            inSessionStart = true,
            sessionStartText = "Check the desktop app hidden, without computer use, with `shogun headless start`; " +
                "see `shogun guide resources` for driving and capturing it.",
        ),
        WorkflowRule(
            "resources.desktop-turn",
            WorkflowTopic.RESOURCES,
            "Before driving the desktop with computer use, Orca's `orca computer` commands included, take the machine's desktop turn with `shogun desktop acquire --wait`, " +
                "run in the background or with a long enough shell timeout, since it can wait up to 30 minutes; " +
                "run it again to renew the turn during a long check, before it expires, and give it back with `shogun desktop release` as soon as you are done.",
        ),
        WorkflowRule(
            "resources.build-turn",
            WorkflowTopic.RESOURCES,
            "Run heavy builds and tests (Gradle, Maven, xcodebuild, `swift build` and `swift test`) through the machine's build turn " +
                "with `shogun build run -- <command>`, e.g. `shogun build run -- ./gradlew test`; " +
                "run it in the background or with a long enough shell timeout, since it can wait up to 30 minutes for a build slot.",
        ),
        WorkflowRule(
            "resources.caches",
            WorkflowTopic.RESOURCES,
            "Run `shogun gradle stop` and `shogun xcode clean` showing what they free, and ask first.",
        ),
        WorkflowRule(
            "cleanup.ask",
            WorkflowTopic.CLEANUP,
            "Ask before running `shogun clean --yes`; plain `shogun clean` only lists what it would remove.",
            inSessionStart = true,
        ),
        WorkflowRule(
            "cleanup.options",
            WorkflowTopic.CLEANUP,
            "`shogun clean` also takes --stop-emulators, --stop-gradle-daemons, --delete-simulators, --delete-derived-data " +
                "and --delete-branches; each removes more than the worktrees, so say which ones you will pass.",
        ),
    )

    fun forRunner(runner: RunnerId): List<WorkflowRule> =
        all.map { rule -> if (rule.id == OPEN_SESSION_RULE) rule.copy(text = openSessionText(runner)) else rule }

    fun rulesFor(context: WorkflowContext, topic: WorkflowTopic? = null): WorkflowSelection {
        val (applicable, inapplicable) = forRunner(context.runner)
            .filter { topic == null || it.topic == topic }
            .partition { context.holds(it.condition) }
        return WorkflowSelection(applicable.map { it.adaptedTo(context) }, inapplicable.filterNot { it.onlyWhenApplicable })
    }

    private fun WorkflowRule.adaptedTo(context: WorkflowContext): WorkflowRule = when (id) {
        FLUTTER_RULE_ID -> copy(text = flutterRuleText(context.flutterUsesFvm, context.emulatorProvider, context.simulatorProvider))
        CUSTOM_POOLS_RULE_ID -> copy(text = customPoolsRuleText(context.customPools), sessionStartText = customPoolsSessionText(context.customPools))
        NODE_RULE_ID -> copy(text = nodeRuleText(context.nodeProject))
        PYTHON_RULE_ID -> copy(text = pythonRuleText(context.pythonProject))
        ANDROID_CLI_RULE_ID -> copy(text = androidCliRuleText(context.androidCliMetrics))
        else -> this
    }

    private fun poolArgument(pools: List<String>): String = pools.singleOrNull() ?: "<name>"

    private fun customPoolsRuleText(pools: List<String>): String {
        val name = poolArgument(pools)
        val declared = if (pools.isEmpty()) "The repository declares pools in .shogunai.json. " else "The repository declares the pools ${pools.joinToString()} in .shogunai.json. "
        return declared +
            "Before using one, take a slot with `shogun pool acquire $name --wait`, run in the background or with a long enough shell timeout, " +
            "since it can wait up to 30 minutes; the slot's variables then reach `shogun env`. " +
            "Run it again to renew the lease during long work, and free the slot with `shogun pool release $name` when done."
    }

    private fun customPoolsSessionText(pools: List<String>): String {
        val name = poolArgument(pools)
        return "Take a slot of the repository's pool ${pools.joinToString().ifEmpty { name }} with `shogun pool acquire $name --wait` before using it, " +
            "run in the background, and free it with `shogun pool release $name`."
    }

    private fun flutterRuleText(usesFvm: Boolean, android: Boolean, ios: Boolean): String {
        val flutter = if (usesFvm) "fvm flutter" else "flutter"
        val devices = listOfNotNull(
            "`shogun emulator start` and then `$flutter run -d \"\$ANDROID_SERIAL\"`".takeIf { android },
            "`shogun simulator start` and then `$flutter run -d \"\$IOS_SIMULATOR_UDID\"`".takeIf { ios },
        )
        return listOfNotNull(
            "Run `$flutter pub get` after `pubspec.yaml` or `pubspec.lock` change" +
                if (usesFvm) ", and use `fvm flutter` for every Flutter command, since .fvmrc pins the version." else ".",
            devices.takeIf { it.isNotEmpty() }?.let {
                "Flutter doesn't pick the worktree's device by itself and other worktrees' devices are online too: start the worktree's device first " +
                    "and always pass it with -d to `$flutter run`, `$flutter test integration_test` and `$flutter drive`: " +
                    it.joinToString("; ") + "."
            },
            "Never launch emulators with `$flutter emulators --launch`, which starts one outside ShogunAi's pool.",
        ).joinToString(" ")
    }

    fun sessionStartRules(context: WorkflowContext): List<WorkflowRule> =
        rulesFor(context).applicable.filter { it.inSessionStart }

    fun sessionStartLines(context: WorkflowContext): List<String> =
        listOf(PRECEDENCE) + sessionStartRules(context).map { it.sessionStartText ?: it.text } + GUIDE_POINTER
}
