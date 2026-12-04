package app.luxion.shogunai.ui.multirepo

import app.luxion.shogunai.domain.model.PodsInstallNeeded
import app.luxion.shogunai.domain.model.PodsInstallReason
import app.luxion.shogunai.domain.model.PodsPreparation
import app.luxion.shogunai.domain.usecase.GroupRepositoryOutcome
import app.luxion.shogunai.domain.usecase.GroupRepositoryResult
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.worktree.podsNotice
import kotlin.test.Test
import kotlin.test.assertEquals

class NewChangeResultLabelTest {

    private val strings = EnglishStrings

    @Test
    fun `a created repository whose worktree needs pod install says where`() {
        val pods = PodsPreparation(installNeeded = listOf(PodsInstallNeeded("ios", PodsInstallReason.BASE_HAS_NO_PODS)))

        assertEquals(
            "${strings.groupRepositoryCreated} · ${strings.podsNotice(pods)}",
            GroupRepositoryResult("app", GroupRepositoryOutcome.CREATED, "/home/dev/worktrees/app/TASK-12", pods = pods).label(strings),
        )
    }

    @Test
    fun `a created repository without pods to install only says it was created`() {
        assertEquals(
            strings.groupRepositoryCreated,
            GroupRepositoryResult("api", GroupRepositoryOutcome.CREATED, "/home/dev/worktrees/api/TASK-12", pods = PodsPreparation(cloned = listOf("ios"))).label(strings),
        )
    }
}
