package dev.taxilane.domain.io

import dev.taxilane.domain.model.ResourceSettings

interface ResourceLimitsRepository {

    fun load(): ResourceSettings

    fun save(settings: ResourceSettings)
}
