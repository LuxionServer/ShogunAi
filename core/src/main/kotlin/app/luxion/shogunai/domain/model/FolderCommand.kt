package app.luxion.shogunai.domain.model

object FolderCommand {

    fun posix(folder: String, command: String): String = "cd -- ${ShellQuoting.posix(folder)} && $command"

    fun powershell(folder: String, command: String): String =
        "Set-Location -LiteralPath ${ShellQuoting.powershell(folder)} -ErrorAction Stop; $command"
}
