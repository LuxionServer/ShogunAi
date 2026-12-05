package dev.taxilane.cli

import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.DetectInstallChannelUseCase
import dev.taxilane.domain.usecase.MigrateUserFolderUseCase
import dev.taxilane.engine.LegacyLeftovers
import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.infrastructure.ExecutableLocator
import dev.taxilane.infrastructure.HostNotificationSetup
import dev.taxilane.infrastructure.JsonSettingsFile
import dev.taxilane.infrastructure.NioLauncherFiles
import dev.taxilane.infrastructure.NioTrash
import dev.taxilane.infrastructure.NioUserFolderStore
import dev.taxilane.infrastructure.PowerShellUserPath
import dev.taxilane.infrastructure.TaxilaneFiles
import dev.taxilane.infrastructure.SystemHostEnvironment
import dev.taxilane.infrastructure.hostEnginePorts
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    exitProcess(runTaxilane(args))
}

fun runTaxilane(args: Array<String>): Int {
    val environment = SystemHostEnvironment.forCommandLine()
    val err = utf8Stream(FileDescriptor.err)
    MigrateUserFolderUseCase(environment.home, NioUserFolderStore())().onFailure {
        err.println("taxilane: ${it.message}")
        return TaxilaneCli.EXIT_FAILURE
    }
    val files = TaxilaneFiles(environment.home)
    val workingDirectory = System.getProperty("user.dir")
    val ports = hostEnginePorts(
        environment,
        files,
        JsonSettingsFile(files.settings),
        sdkRepository = { workingDirectory },
        shareDeviceStates = false,
    )
    val out = utf8Stream(FileDescriptor.out)
    val readAnswer = { System.console()?.readLine() }
    val resources = System.getProperty("compose.application.resources.dir")
    val commandLineTool = CommandLineTool(
        os = environment.os,
        appLauncher = System.getProperty("jpackage.app-path"),
        home = environment.home,
        pathFolders = { environment.path.folders },
        userBinFolders = ExecutableLocator(environment).userBinFolders(),
        findTaxilane = { ExecutableLocator(environment).find("taxilane") },
        files = NioLauncherFiles(),
        userPath = PowerShellUserPath(ports.executor),
        transitionCommand = resources?.let { if (environment.os == HostOs.WINDOWS) "$it\\shogun.cmd" else "$it/shogun" },
    )
    val leftovers = LegacyLeftovers(
        ports,
        environment.variable("CLAUDE_CONFIG_DIR"),
        environment.applicationFolders,
        commandLineTool,
        DetectInstallChannelUseCase(
            environment.os,
            System.getProperty("java.home").orEmpty(),
            { Files.exists(Path.of(it)) },
            ports.executor,
            environment.homebrewCaskrooms,
        ),
        NioUserFolderStore(),
        NioTrash(environment.home)::move,
    )
    val legacy = LegacyCli(leftovers, workingDirectory, environment.variable(LegacyNames.INVOKED_AS_VARIABLE), out, err, readAnswer)
    val exitCode = TaxilaneCli(
        engine = TaxilaneEngine(ports),
        workingDirectory = workingDirectory,
        out = out,
        err = err,
        readInput = { System.`in`.bufferedReader().readText() },
        readAnswer = readAnswer,
        environment = environment,
        files = files,
        notificationSetup = HostNotificationSetup(environment, files, ports.executor),
        legacy = legacy,
    ).run(args.toList())
    out.flush()
    err.flush()
    return exitCode
}

private fun utf8Stream(descriptor: FileDescriptor): PrintStream =
    PrintStream(FileOutputStream(descriptor), true, Charsets.UTF_8)
