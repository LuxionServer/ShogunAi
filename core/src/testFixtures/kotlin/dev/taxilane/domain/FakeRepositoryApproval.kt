package dev.taxilane.domain

import dev.taxilane.domain.io.ApprovalDecision
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.model.RepositoryApprovalSubject

class FakeRepositoryApproval(private val decision: ApprovalDecision) : RepositoryApproval {

    val asked = mutableListOf<Pair<String, RepositoryApprovalSubject>>()

    override suspend fun decide(repository: String, subject: RepositoryApprovalSubject): ApprovalDecision {
        asked += repository to subject
        return decision
    }
}
