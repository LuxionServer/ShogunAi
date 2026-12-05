package dev.taxilane.domain.io

interface BackgroundCommandLauncher {
    fun startInBackground(arguments: List<String>)
}
