package app.luxion.shogunai.domain.io

interface BackgroundCommandLauncher {
    fun startInBackground(arguments: List<String>)
}
