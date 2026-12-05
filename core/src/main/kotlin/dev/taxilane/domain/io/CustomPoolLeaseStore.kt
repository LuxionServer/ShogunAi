package dev.taxilane.domain.io

import dev.taxilane.domain.model.CustomPoolLeases

interface CustomPoolLeaseStore {

    fun read(): CustomPoolLeases

    fun write(leases: CustomPoolLeases)
}
