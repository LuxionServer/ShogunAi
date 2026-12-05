package dev.taxilane.domain.io

import dev.taxilane.domain.model.PackageCacheSizes

fun interface PackageCacheSource {
    suspend fun sizes(): PackageCacheSizes

    companion object {
        val NONE = PackageCacheSource { PackageCacheSizes() }
    }
}
