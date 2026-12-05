package dev.taxilane.domain.io

import dev.taxilane.domain.model.RepositoryConfigEdit
import dev.taxilane.domain.model.RepositoryProvisioning

interface RepositoryProvisioningSource {

    fun read(repositoryPath: String): RepositoryProvisioning

    fun fingerprint(repositoryPath: String): String

    fun addPatterns(
        repositoryPath: String,
        copyPatterns: List<String>,
        linkPatterns: List<String> = emptyList(),
        expectedFingerprint: String? = null,
    )

    fun preview(repositoryPath: String, edit: RepositoryConfigEdit): String

    fun write(repositoryPath: String, edit: RepositoryConfigEdit, expectedFingerprint: String)

    fun readsLegacyName(repositoryPath: String): Boolean
}
