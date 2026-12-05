package dev.taxilane.domain.io

import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.WaitQueueName
import dev.taxilane.domain.model.WaitTicket
import dev.taxilane.domain.model.queueName

interface DeviceWaitQueue {

    fun read(queue: WaitQueueName): List<WaitTicket>

    fun write(queue: WaitQueueName, tickets: List<WaitTicket>)

    fun read(kind: ResourceKind): List<WaitTicket> = read(kind.queueName)

    fun write(kind: ResourceKind, tickets: List<WaitTicket>) = write(kind.queueName, tickets)
}

interface ProcessLiveness {

    fun current(): ProcessIdentity

    fun isAlive(process: ProcessIdentity): Boolean
}
