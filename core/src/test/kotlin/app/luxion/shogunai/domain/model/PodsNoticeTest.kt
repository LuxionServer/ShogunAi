package app.luxion.shogunai.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PodsNoticeTest {

    @Test
    fun `no notice when nothing was prepared`() {
        assertNull(PodsPreparation().notice)
    }

    @Test
    fun `no notice when every pod folder was cloned`() {
        assertNull(PodsPreparation(cloned = listOf("iosApp", ".")).notice)
    }

    @Test
    fun `the notice names the folders that need pod install in order and leaves out the cloned ones`() {
        val macApp = PodsInstallNeeded("macApp", PodsInstallReason.BASE_PODS_DIFFER)
        val root = PodsInstallNeeded(".", PodsInstallReason.BASE_HAS_NO_PODS)

        val notice = PodsPreparation(cloned = listOf("iosApp"), installNeeded = listOf(macApp, root)).notice

        assertEquals(PodsNotice(listOf(macApp, root), error = null), notice)
    }

    @Test
    fun `the notice carries the error alone`() {
        assertEquals(PodsNotice(emptyList(), "git failed"), PodsPreparation(error = "git failed").notice)
    }

    @Test
    fun `the notice carries the folders and the error`() {
        val iosApp = PodsInstallNeeded("iosApp", PodsInstallReason.CLONE_FAILED)

        assertEquals(PodsNotice(listOf(iosApp), "git failed"), PodsPreparation(installNeeded = listOf(iosApp), error = "git failed").notice)
    }
}
