package dev.taxilane.cli

import dev.taxilane.domain.model.FolderCommand
import dev.taxilane.domain.model.HostOs
import dev.taxilane.infrastructure.SystemHostEnvironment

fun hostEnvironment(home: String = "/home/dev", variables: Map<String, String> = emptyMap()) =
    SystemHostEnvironment(HostOs.current(), variables, home, loginShell = null)

fun typedInHerdr(folder: String, command: String): String =
    if (HostOs.current().isWindows) FolderCommand.powershell(folder, command) else FolderCommand.posix(folder, command)
