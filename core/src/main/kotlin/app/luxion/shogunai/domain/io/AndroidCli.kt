package app.luxion.shogunai.domain.io

interface AndroidCli {

    fun location(): String?

    suspend fun version(location: String): String?
}
