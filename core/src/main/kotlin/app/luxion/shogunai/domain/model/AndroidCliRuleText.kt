package app.luxion.shogunai.domain.model

internal fun androidCliRuleText(metricsAllowed: Boolean): String = listOfNotNull(
    "Google's `android` CLI is installed. Start the worktree's emulator with `shogun emulator start` and pass `--device \"\$ANDROID_SERIAL\"` " +
        "to `android run`, `android install`, `android layout`, `android screen` and `android input`: " +
        "`android` doesn't read ANDROID_SERIAL and other worktrees' emulators are online too.",
    "Never start or stop emulators with `android emulator start` or `android emulator stop`, which run outside ShogunAi's pool.",
    "Pass `--no-metrics` to every `android` command, before the subcommand.".takeUnless { metricsAllowed },
    "For emulators and devices these rules take precedence over the `android-cli` skill.",
    "Don't run `android init` or `android skills add` unless the person asks.",
).joinToString(" ")
