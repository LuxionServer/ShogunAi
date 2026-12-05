package dev.taxilane.domain.io

import dev.taxilane.domain.model.MavenDaemonProcess

interface MavenDaemonSource {

    suspend fun list(): List<MavenDaemonProcess>
}
