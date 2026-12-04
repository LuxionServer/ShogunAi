package app.luxion.shogunai.ui.machine

import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.ui.i18n.Strings
import app.luxion.shogunai.ui.i18n.describe
import app.luxion.shogunai.ui.theme.Status
import app.luxion.shogunai.ui.worktree.formatSize

data class MachineStatusItem(
    val resource: MachineResource,
    val name: String,
    val title: String,
    val figure: String?,
    val summary: String,
    val attention: Status?,
) {
    val tooltip: String get() = "$title: $summary"
}

val MachineStatusOrder: List<MachineResource> = listOf(
    MachineResource.DESKTOP_TURN,
    MachineResource.PHYSICAL_DEVICES,
    MachineResource.GRADLE_DAEMONS,
    MachineResource.ANDROID_EMULATORS,
    MachineResource.IOS_SIMULATORS,
    MachineResource.XCODE_DERIVED_DATA,
    MachineResource.MAVEN_DAEMONS,
    MachineResource.COMPOSE_PROJECTS,
)

fun machineStatusItems(
    resources: Collection<MachineResource>,
    summaries: Map<MachineResource, MachineSummary>,
    failures: Map<MachineResource, Throwable>,
    strings: Strings,
): List<MachineStatusItem> =
    MachineStatusOrder.filter { it in resources }.map { resource ->
        val summary = summaries[resource]
        val failure = failures[resource]
        val warning = summary?.warning(resource, strings)
        val measured = summary?.takeUnless { it.calculating }
        val details = listOfNotNull(
            if (measured != null) measured.text(resource, strings) else strings.notMeasuredYet.takeIf { failure == null },
            warning,
            strings.overLimitBuildsRunning.takeIf { summary?.poolHeldByBuilds == true },
            failure?.reason(strings),
        )
        MachineStatusItem(
            resource = resource,
            name = resource.statusName(strings),
            title = resource.title(strings),
            figure = summary?.figure(resource, strings),
            summary = details.joinToString(" · "),
            attention = when {
                failure != null && !failure.isMissingTool() -> Status.DANGER
                warning != null -> Status.WARNING
                else -> null
            },
        )
    }

fun Throwable.isMissingTool(): Boolean =
    this is WorktreeError.AndroidSdkNotFound || this is WorktreeError.DockerUnavailable || this is WorktreeError.IosSimulatorsNotSupported

private fun Throwable.reason(strings: Strings): String {
    val described = strings.describe(this)
    val summary = if (this is WorktreeError.DockerUnavailable) strings.composeDockerUnavailable else described.summary.lines().first()
    return "${summary.trimEnd('.')}. ${described.nextStep}"
}

private fun MachineResource.statusName(strings: Strings): String = when (this) {
    MachineResource.GRADLE_DAEMONS -> strings.machineStatusGradle
    MachineResource.ANDROID_EMULATORS -> strings.machineStatusEmulators
    MachineResource.IOS_SIMULATORS -> strings.machineStatusSimulators
    MachineResource.XCODE_DERIVED_DATA -> strings.machineStatusDerivedData
    MachineResource.MAVEN_DAEMONS -> strings.machineStatusMaven
    MachineResource.COMPOSE_PROJECTS -> strings.machineStatusCompose
    MachineResource.DESKTOP_TURN -> strings.machineStatusDesktop
    MachineResource.PHYSICAL_DEVICES -> strings.machineStatusDevices
}

private fun MachineSummary.figure(resource: MachineResource, strings: Strings): String? = when (resource) {
    MachineResource.GRADLE_DAEMONS, MachineResource.ANDROID_EMULATORS, MachineResource.IOS_SIMULATORS ->
        if (poolInUse != null && poolLimit != null) strings.poolSummary(poolInUse, poolLimit) else count.toString()
    MachineResource.XCODE_DERIVED_DATA -> bytes?.takeUnless { calculating }?.let { used ->
        if (quotaBytes == null) formatSize(used) else "${formatSize(used)} / ${formatSize(quotaBytes)}"
    }
    MachineResource.MAVEN_DAEMONS, MachineResource.COMPOSE_PROJECTS -> count.toString()
    MachineResource.DESKTOP_TURN -> strings.desktopTurnSummary(holder, count)
    MachineResource.PHYSICAL_DEVICES -> count.toString()
}

private fun MachineSummary.warning(resource: MachineResource, strings: Strings): String? = when {
    poolKindOf(resource) != null && poolInUse != null && poolLimit != null && poolInUse > poolLimit && !poolHeldByBuilds -> strings.overLimit
    resource == MachineResource.XCODE_DERIVED_DATA && !calculating && bytes != null && quotaBytes != null && bytes > quotaBytes -> strings.overQuota
    else -> null
}
