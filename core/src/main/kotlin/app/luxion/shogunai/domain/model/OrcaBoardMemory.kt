package app.luxion.shogunai.domain.model

data class OrcaBoardMemory(
    val statuses: Map<String, String> = emptyMap(),
    val lookups: Map<String, Long> = emptyMap(),
) {
    fun merged(changes: OrcaBoardMemory, keepOnly: Set<String>?): OrcaBoardMemory {
        val statuses = statuses + changes.statuses
        val lookups = lookups + changes.lookups
        if (keepOnly == null) return OrcaBoardMemory(statuses, lookups)
        return OrcaBoardMemory(statuses.filterKeys { it in keepOnly }, lookups.filterKeys { it in keepOnly })
    }
}
