package dev.taxilane

import dev.taxilane.domain.model.XcodeProvider
import dev.taxilane.domain.usecase.DeleteOrphanedDerivedDataUseCase
import dev.taxilane.domain.usecase.ListDerivedDataUseCase

data class XcodeUseCases(
    val provider: suspend () -> XcodeProvider?,
    val supported: suspend () -> Boolean,
    val list: ListDerivedDataUseCase,
    val deleteOrphans: DeleteOrphanedDerivedDataUseCase,
)
