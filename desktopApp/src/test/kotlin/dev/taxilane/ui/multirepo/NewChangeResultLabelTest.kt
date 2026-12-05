package dev.taxilane.ui.multirepo

import dev.taxilane.domain.model.PodsInstallNeeded
import dev.taxilane.domain.model.PodsInstallReason
import dev.taxilane.domain.model.PodsPreparation
import dev.taxilane.domain.usecase.GroupRepositoryOutcome
import dev.taxilane.domain.usecase.GroupRepositoryResult
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.worktree.podsNotice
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
