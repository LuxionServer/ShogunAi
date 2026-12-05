package dev.taxilane.domain.io

import dev.taxilane.domain.model.PublishedRelease

interface ReleaseSource {
    suspend fun published(): Result<List<PublishedRelease>>
}
