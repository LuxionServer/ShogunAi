package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.PodsInstallNeeded
import app.luxion.shogunai.domain.model.PodsInstallReason
import app.luxion.shogunai.domain.model.PodsPreparation
import kotlin.test.Test
import kotlin.test.assertEquals

class PodsTextTest {

    @Test
    fun `nothing is said when every pod folder was cloned`() {
        assertEquals(emptyList(), podsLines(PodsPreparation(cloned = listOf("iosApp", "."))))
        assertEquals(emptyList(), podsLines(PodsPreparation()))
    }

    @Test
    fun `each folder that needs pod install is named with its reason and the cloned ones are left out`() {
        val pods = PodsPreparation(
            cloned = listOf("watchApp"),
            installNeeded = listOf(
                PodsInstallNeeded("iosApp", PodsInstallReason.BASE_PODS_DIFFER),
                PodsInstallNeeded("macApp", PodsInstallReason.CLONE_FAILED),
                PodsInstallNeeded(".", PodsInstallReason.BASE_HAS_NO_PODS),
            ),
        )

        assertEquals(
            listOf(
                "iosApp/Pods: pod install needed (the base's pods differ from Podfile.lock)",
                "macApp/Pods: pod install needed (the base's pods couldn't be cloned)",
                "Pods: pod install needed (the base has no pods)",
            ),
            podsLines(pods),
        )
    }

    @Test
    fun `the preparation error follows the folders`() {
        val pods = PodsPreparation(installNeeded = listOf(PodsInstallNeeded("iosApp", PodsInstallReason.BASE_HAS_NO_PODS)), error = "git failed")

        assertEquals(
            listOf("iosApp/Pods: pod install needed (the base has no pods)", "couldn't prepare the pods: git failed"),
            podsLines(pods),
        )
    }
}
