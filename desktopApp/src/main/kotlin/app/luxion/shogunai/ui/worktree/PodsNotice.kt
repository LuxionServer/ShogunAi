package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.PodsInstallNeeded
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.ui.i18n.Strings

fun Strings.podsNotice(pods: PodsPreparation): String? = pods.notice?.let { notice ->
    listOfNotNull(
        notice.installNeeded.takeIf { it.isNotEmpty() }?.let { needed -> podInstallNeeded(needed.map { podInstallFolder(it) }) },
        notice.error?.let(::podsPreparationFailed),
    ).joinToString(" · ")
}

private fun Strings.podInstallFolder(needed: PodsInstallNeeded): String =
    "${if (needed.folder == ROOT_FOLDER) podInstallRoot else needed.folder} (${podInstallReason(needed.reason)})"

private const val ROOT_FOLDER = "."
