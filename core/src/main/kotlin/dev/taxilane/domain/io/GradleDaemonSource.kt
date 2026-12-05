package dev.taxilane.domain.io

import dev.taxilane.domain.model.DaemonProcess

interface GradleDaemonSource {

    suspend fun list(): List<DaemonProcess>
}
