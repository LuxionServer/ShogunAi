package dev.taxilane.domain.model

object LegacyNames {
    const val TRANSITION_END = "January 10, 2027"
    const val PRODUCT = "ShogunAi"
    const val COMMAND = "shogun"
    const val USER_FOLDER = ".shogunai"
    const val REPOSITORY_CONFIG = ".shogunai.json"
    const val MULTIREPO_DECLARATION = ".shogunai-multirepo.json"
    const val ENVIRONMENT_STATE = "shogunai-env.json"
    const val PROVISIONING_RECORD = "shogunai-provisioning.json"
    const val GIT_FOLDER = "shogunai"
    const val IOS_SIMULATOR_INIT_SCRIPT = "shogunai-ios-simulator.init.gradle.kts"
    const val WINDOWS_SCRIPT = "shogunai-windows.js"
    const val HEADLESS_INIT_SCRIPT = "shogunai-headless.init.gradle.kts"
    const val HOOK_PREFIX = "shogun hook "
    const val HERDR_PLUGIN_ID = "shogunai.worktrees"
    const val MAC_APP = "ShogunAi.app"
    const val MAC_APP_LAUNCHER = "ShogunAi"
    const val WINDOWS_SHIM_MARKER = "app.luxion.shogunai.MainKt"
    const val HOMEBREW_CASK = "shogunai"
    const val SCOOP_APP = "shogunai"
    const val WINGET_ID = "CiroFeliu.ShogunAi"
    const val NOTES_MARKER = "shogunai:notes"
    const val SIMULATOR_NAME_PREFIX = "ShogunAi · "
    const val ANDROID_DEVICE_SERIAL = "SHOGUN_ANDROID_DEVICE_SERIAL"
    const val IOS_DEVICE_UDID = "SHOGUN_IOS_DEVICE_UDID"
    const val RESERVED_VARIABLE_PREFIX = "SHOGUNAI_"
    const val INVOKED_AS_VARIABLE = "TAXILANE_INVOKED_AS"

    val INIT_SCRIPTS: Map<String, String> = mapOf(
        IOS_SIMULATOR_INIT_SCRIPT to "taxilane-ios-simulator.init.gradle.kts",
        HEADLESS_INIT_SCRIPT to "taxilane-headless.init.gradle.kts",
    )

    val DEVICE_VARIABLES: Map<String, String> = mapOf(
        TAXILANE_ANDROID_DEVICE_SERIAL to ANDROID_DEVICE_SERIAL,
        TAXILANE_IOS_DEVICE_UDID to IOS_DEVICE_UDID,
    )

    fun withLegacyDeviceVariables(variables: List<Pair<String, String>>): List<Pair<String, String>> =
        variables + variables.mapNotNull { (name, value) -> DEVICE_VARIABLES[name]?.let { it to value } }

    fun isLegacyHookCommand(command: String): Boolean = command.startsWith(HOOK_PREFIX)

    fun currentHookCommand(command: String): String =
        if (isLegacyHookCommand(command)) "taxilane hook " + command.removePrefix(HOOK_PREFIX) else command

    fun invokedAsLegacyCommand(invokedAs: String?): Boolean = invokedAs == COMMAND
}
