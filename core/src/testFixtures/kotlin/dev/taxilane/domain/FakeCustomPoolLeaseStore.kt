package dev.taxilane.domain

import dev.taxilane.domain.io.CustomPoolLeaseStore
import dev.taxilane.domain.model.CustomPoolLeases

class FakeCustomPoolLeaseStore(var leases: CustomPoolLeases = CustomPoolLeases()) : CustomPoolLeaseStore {

    var writes = 0

    override fun read(): CustomPoolLeases = leases

    override fun write(leases: CustomPoolLeases) {
        writes++
        this.leases = leases
    }
}
