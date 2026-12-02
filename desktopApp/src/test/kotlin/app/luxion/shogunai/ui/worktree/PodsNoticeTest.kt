package app.luxion.shogunai.ui.worktree

import app.luxion.shogunai.domain.model.PodsInstallNeeded
import app.luxion.shogunai.domain.model.PodsInstallReason
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.i18n.SpanishStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PodsNoticeTest {

    @Test
    fun `nothing to say when no folder needs pod install`() {
        assertNull(EnglishStrings.podsNotice(PodsPreparation()))
        assertNull(EnglishStrings.podsNotice(PodsPreparation(cloned = listOf("iosApp", "."))))
    }

    @Test
    fun `a subfolder is named with its reason`() {
        val pods = PodsPreparation(installNeeded = listOf(PodsInstallNeeded("iosApp", PodsInstallReason.BASE_PODS_DIFFER)))

        assertEquals("pod install needed in iosApp (the base's pods differ from Podfile.lock)", EnglishStrings.podsNotice(pods))
    }

    @Test
    fun `the root folder is named as the worktree's root`() {
        val pods = PodsPreparation(installNeeded = listOf(PodsInstallNeeded(".", PodsInstallReason.BASE_HAS_NO_PODS)))

        assertEquals("pod install needed in the worktree's root (the base has no pods)", EnglishStrings.podsNotice(pods))
    }

    @Test
    fun `several folders are listed and cloned ones left out`() {
        val pods = PodsPreparation(
            cloned = listOf("watchApp"),
            installNeeded = listOf(
                PodsInstallNeeded("iosApp", PodsInstallReason.CLONE_FAILED),
                PodsInstallNeeded("macApp", PodsInstallReason.BASE_HAS_NO_PODS),
            ),
        )

        assertEquals(
            "pod install needed in iosApp (the base's pods couldn't be cloned), macApp (the base has no pods)",
            EnglishStrings.podsNotice(pods),
        )
    }

    @Test
    fun `an error says the pods couldn't be prepared`() {
        assertEquals("couldn't prepare the pods: fatal: bad index", EnglishStrings.podsNotice(PodsPreparation(error = "fatal: bad index")))
    }

    @Test
    fun `the notice is translated`() {
        val pods = PodsPreparation(
            installNeeded = listOf(
                PodsInstallNeeded(".", PodsInstallReason.BASE_HAS_NO_PODS),
                PodsInstallNeeded("iosApp", PodsInstallReason.BASE_PODS_DIFFER),
                PodsInstallNeeded("macApp", PodsInstallReason.CLONE_FAILED),
            ),
            error = "fatal: bad index",
        )

        assertEquals(
            "hace falta pod install en la raíz del worktree (la base no tiene pods), " +
                "iosApp (los pods de la base no coinciden con Podfile.lock), macApp (no se pudieron clonar los pods de la base)" +
                " · no se pudieron preparar los pods: fatal: bad index",
            SpanishStrings.podsNotice(pods),
        )
    }
}
