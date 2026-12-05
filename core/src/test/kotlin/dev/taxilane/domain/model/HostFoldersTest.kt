package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class HostFoldersTest {

    @Test
    fun `only macOS has applications folders and Homebrew Caskrooms`() {
        assertEquals(listOf("/Applications", "/home/dev/Applications"), HostFolders.applications(HostOs.MACOS, "/home/dev"))
        assertEquals(HostFolders.HOMEBREW_CASKROOMS, HostFolders.homebrewCaskrooms(HostOs.MACOS))
        assertEquals(emptyList(), HostFolders.applications(HostOs.LINUX, "/home/dev"))
        assertEquals(emptyList(), HostFolders.homebrewCaskrooms(HostOs.WINDOWS))
    }
}
