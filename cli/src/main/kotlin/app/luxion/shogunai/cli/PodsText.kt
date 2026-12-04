package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.PodsInstallReason
import app.luxion.shogunai.domain.model.PodsPreparation

fun podsLines(pods: PodsPreparation): List<String> {
    val notice = pods.notice ?: return emptyList()
    return notice.installNeeded.map { "${podsFolder(it.folder)}: pod install needed (${podsReason(it.reason)})" } +
        listOfNotNull(notice.error?.let { "couldn't prepare the pods: $it" })
}

private fun podsFolder(folder: String): String = if (folder == ".") "Pods" else "$folder/Pods"

private fun podsReason(reason: PodsInstallReason): String = when (reason) {
    PodsInstallReason.BASE_HAS_NO_PODS -> "the base has no pods"
    PodsInstallReason.BASE_PODS_DIFFER -> "the base's pods differ from Podfile.lock"
    PodsInstallReason.CLONE_FAILED -> "the base's pods couldn't be cloned"
}
