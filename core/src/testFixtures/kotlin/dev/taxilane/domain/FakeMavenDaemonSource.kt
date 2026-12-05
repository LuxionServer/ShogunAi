package dev.taxilane.domain

import dev.taxilane.domain.io.MavenDaemonSource
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.WorktreeError

class FakeMavenDaemonSource(
    var daemons: List<MavenDaemonProcess> = emptyList(),
    var failure: WorktreeError? = null,
    var laterFailure: WorktreeError? = null,
) : MavenDaemonSource {

    var listings = 0

    override suspend fun list(): List<MavenDaemonProcess> {
        listings++
        failure?.let { throw it }
        if (listings > 1) laterFailure?.let { throw it }
        return daemons
    }
}
