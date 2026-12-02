package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.PodsInstallNeeded
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.ui.i18n.Strings

fun Strings.podsNotice(pods: PodsPreparation): String? = listOfNotNull(
    pods.installNeeded.takeIf { it.isNotEmpty() }?.let { needed -> podInstallNeeded(needed.map { podInstallFolder(it) }) },
    pods.error?.let(::podsPreparationFailed),
).joinToString(" · ").ifEmpty { null }

private fun Strings.podInstallFolder(needed: PodsInstallNeeded): String =
    "${if (needed.folder == ROOT_FOLDER) podInstallRoot else needed.folder} (${podInstallReason(needed.reason)})"

private const val ROOT_FOLDER = "."
