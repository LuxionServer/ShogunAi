package dev.taxilane.domain.model

object HostFolders {
    val HOMEBREW_CASKROOMS: List<String> = listOf("/opt/homebrew/Caskroom", "/usr/local/Caskroom")

    fun applications(os: HostOs, home: String): List<String> =
        if (os == HostOs.MACOS) listOf("/Applications", "$home/Applications") else emptyList()

    fun homebrewCaskrooms(os: HostOs): List<String> = if (os == HostOs.MACOS) HOMEBREW_CASKROOMS else emptyList()
}
