package dev.taxilane.domain.io

interface MachineCapacity {

    fun totalMemoryBytes(): Long?

    fun cores(): Int
}
