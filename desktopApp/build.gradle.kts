import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kover)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

@OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
dependencies {
    implementation(project(":core"))
    implementation(project(":cli"))

    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(libs.compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.kotlinx.coroutinesCore)
    implementation(libs.kotlinx.serializationJson)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.filekit.dialogs)

    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.kotlin.reflect)
    testImplementation(compose.uiTest)
    testImplementation(libs.kotlinx.coroutinesTest)
    testImplementation(libs.kotlinx.serializationJson)
}

val e2ePackage = "dev/taxilane/e2e/**"
val e2eRoot = layout.buildDirectory.dir("e2e")
val isWindows = System.getProperty("os.name").startsWith("Windows")
val taxilaneLaunchers = if (isWindows) listOf("taxilane.exe", "taxilane.cmd", "taxilane.bat") else listOf("taxilane")
val pathWithoutTaxilane = System.getenv("PATH").orEmpty().split(File.pathSeparator)
    .filter { it.isNotBlank() && taxilaneLaunchers.none { name -> File(it, name).exists() } }

val desktopE2eTest by tasks.registering(Test::class) {
    description = "Runs the desktop app's end-to-end tests in an isolated home."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    include(e2ePackage)
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    val root = e2eRoot.get().asFile
    val home = root.resolve("home")
    val temporary = root.resolve("tmp")
    val bin = root.resolve("bin")
    doFirst {
        root.deleteRecursively()
        listOf(home, temporary, bin).forEach { it.mkdirs() }
    }
    systemProperty("user.home", home.absolutePath)
    systemProperty("java.io.tmpdir", temporary.absolutePath)
    systemProperty("taxilane.e2e.home", home.absolutePath)
    systemProperty("taxilane.e2e.bin", bin.absolutePath)
    val isolatedVariables = listOf("CLAUDE_CONFIG_DIR", "HOME", "USERPROFILE", "SHELL", "PATH", "GIT_CONFIG_NOSYSTEM", "GRADLE_USER_HOME")
    val isolatedPrefixes = listOf("HERDR_", "ORCA_")
    environment = environment.filterKeys { key ->
        isolatedVariables.none { it.equals(key, ignoreCase = true) } && isolatedPrefixes.none { key.uppercase().startsWith(it) }
    } + mapOf(
        "HOME" to home.absolutePath,
        "USERPROFILE" to home.absolutePath,
        "SHELL" to "",
        "PATH" to (listOf(bin.absolutePath) + pathWithoutTaxilane).joinToString(File.pathSeparator),
        "GIT_CONFIG_NOSYSTEM" to "1",
    )
}

tasks.test {
    exclude(e2ePackage)
    dependsOn(desktopE2eTest)
}

fun macBundleVersion(version: String): String {
    val (major, minor, patch) = version.split(".")
    return "${major.toInt() + 1}.$minor.$patch"
}

val isMacOs = System.getProperty("os.name").startsWith("Mac")
val notifierSources = layout.projectDirectory.dir("macos/notifier")
val appResourcesRoot = layout.buildDirectory.dir("app-resources")

val buildNotifier by tasks.registering {
    description = "Builds and signs the macOS helper app that posts Taxilane's notifications."
    val sources = notifierSources
    val icon = layout.projectDirectory.file("icons/icon.icns")
    val resourcesRoot = appResourcesRoot
    val version = (findProperty("appVersion") as String?) ?: "0.0.0"
    val identity = findProperty("macSigningIdentity") as String?
    val keychain = findProperty("macSigningKeychain") as String?
    val onMac = isMacOs
    val architecture = if (System.getProperty("os.arch") in setOf("aarch64", "arm64")) "arm64" else "x86_64"
    inputs.dir(sources)
    inputs.file(icon)
    inputs.property("version", version)
    inputs.property("identity", identity.orEmpty())
    outputs.dir(resourcesRoot.map { it.dir("macos") })
    onlyIf { onMac }
    doLast {
        fun run(vararg command: String) {
            val exitCode = ProcessBuilder(*command).inheritIO().start().waitFor()
            check(exitCode == 0) { "${command.joinToString(" ")} exited with $exitCode" }
        }
        val root = resourcesRoot.get().asFile.resolve("macos")
        root.deleteRecursively()
        val bundle = root.resolve("Taxilane Notifications.app/Contents")
        bundle.resolve("MacOS").mkdirs()
        bundle.resolve("Resources").mkdirs()
        bundle.resolve("Info.plist").writeText(sources.file("Info.plist").asFile.readText().replace("@VERSION@", version))
        icon.asFile.copyTo(bundle.resolve("Resources/icon.icns"))
        run(
            "swiftc", "-O", "-target", "$architecture-apple-macos12.0",
            "-o", bundle.resolve("MacOS/taxilane-notifier").path,
            sources.file("main.swift").asFile.path,
        )
        val signing = if (identity != null) {
            listOf("--options", "runtime", "--timestamp", "--sign", "Developer ID Application: $identity") +
                (keychain?.let { listOf("--keychain", it) } ?: emptyList())
        } else {
            listOf("--sign", "-")
        }
        run(*(listOf("codesign", "--force") + signing + bundle.parentFile.path).toTypedArray())
    }
}

val exportBrandAssets by tasks.registering(JavaExec::class) {
    description = "Regenerates Taxilane's app icons and docs logo from the mark drawn in code."
    group = "build"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "dev.taxilane.ui.brand.BrandAssetExportKt"
    val iconset = layout.buildDirectory.dir("brand/icon.iconset").get().asFile
    val icns = layout.projectDirectory.file("icons/icon.icns").asFile
    val onMac = isMacOs
    args(rootProject.layout.projectDirectory.asFile.absolutePath, iconset.absolutePath)
    systemProperty("java.awt.headless", "true")
    doLast {
        if (onMac) {
            val command = listOf("iconutil", "-c", "icns", "-o", icns.path, iconset.path)
            val exitCode = ProcessBuilder(command).inheritIO().start().waitFor()
            check(exitCode == 0) { "${command.joinToString(" ")} exited with $exitCode" }
        } else {
            logger.warn("icons/icon.icns was not regenerated: iconutil needs macOS, so run this task on a Mac before committing a change to the mark.")
        }
    }
}

val copyTransitionLaunchers by tasks.registering(Sync::class) {
    description = "Copies the transition shogun command into the app's resources."
    from(rootProject.layout.projectDirectory.dir("cli/src/launchers"))
    into(appResourcesRoot.map { it.dir("common") })
    filePermissions { unix("rwxr-xr-x") }
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(buildNotifier, copyTransitionLaunchers) }

tasks.matching { it.name == "createDistributable" || it.name == "createReleaseDistributable" }.configureEach {
    doLast {
        outputs.files.asFileTree.matching { include("**/resources/shogun") }.forEach { it.setExecutable(true, false) }
    }
}

tasks.withType<JavaExec>().matching { it.name.startsWith("hotRun") }.configureEach {
    dependsOn(buildNotifier)
    systemProperty("compose.application.resources.dir", appResourcesRoot.get().dir("macos").asFile.absolutePath)
}

compose.desktop {
    application {
        mainClass = "dev.taxilane.MainKt"

        buildTypes.release.proguard {
            configurationFiles.from(project.file("proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Taxilane"
            vendor = "CiroFeliu"
            val appVersion = (findProperty("appVersion") as String?) ?: "0.0.0"
            packageVersion = appVersion

            modules("java.net.http", "java.management", "jdk.management", "jdk.net", "jdk.security.auth")
            appResourcesRootDir.set(appResourcesRoot)

            macOS {
                packageVersion = macBundleVersion(appVersion)
                iconFile.set(project.file("icons/icon.icns"))
                bundleID = "dev.taxilane"
                entitlementsFile.set(project.file("macos/entitlements.plist"))
                runtimeEntitlementsFile.set(project.file("macos/entitlements.plist"))
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSAppleEventsUsageDescription</key>
                        <string>Taxilane opens worktrees in your terminal and brings app windows forward.</string>
                    """.trimIndent()
                }
                val signingIdentity = findProperty("macSigningIdentity") as String?
                if (signingIdentity != null) {
                    signing {
                        sign.set(true)
                        identity.set(signingIdentity)
                        (findProperty("macSigningKeychain") as String?)?.let { keychain.set(it) }
                    }
                }
            }
            windows {
                iconFile.set(project.file("icons/icon.ico"))
                upgradeUuid = "964E9CC7-8B48-3DF7-8C9E-946E463F038D"
            }
            linux {
                iconFile.set(project.file("icons/icon.png"))
            }
        }
    }
}

tasks.withType<org.jetbrains.compose.desktop.application.tasks.AbstractJLinkTask>().configureEach {
    doLast {
        val javaExecutable = File(javaHome.get(), "bin/java.exe")
        if (javaExecutable.exists()) {
            javaExecutable.copyTo(destinationDir.get().asFile.resolve("bin/java.exe"), overwrite = true)
        }
    }
}

tasks.withType<AbstractJPackageTask>().configureEach {
    if (targetFormat == TargetFormat.Deb) {
        val packageFolder = destinationDir
        val unpackedRoot = temporaryDir
        doLast {
            fun run(vararg command: String) {
                val exitCode = ProcessBuilder(*command).inheritIO().start().waitFor()
                check(exitCode == 0) { "${command.joinToString(" ")} exited with $exitCode" }
            }
            val menuCommand = "xdg-desktop-menu "
            val warnings = mapOf(
                "postinst" to "Taxilane: not added to the applications menu, which needs a writable /etc/xdg/menus.",
                "prerm" to "Taxilane: no applications menu entry to remove.",
            )
            packageFolder.get().asFile.listFiles { file -> file.extension == "deb" }.orEmpty().forEach { deb ->
                val unpacked = unpackedRoot.resolve(deb.nameWithoutExtension)
                unpacked.deleteRecursively()
                run("dpkg-deb", "--raw-extract", deb.path, unpacked.path)
                warnings.forEach { (script, warning) ->
                    val file = unpacked.resolve("DEBIAN/$script")
                    val lines = file.readLines()
                    check(lines.any { it.startsWith(menuCommand) }) {
                        "jpackage's $script no longer runs $menuCommand, so the .deb's maintainer scripts can't be rewritten."
                    }
                    file.writeText(
                        lines.joinToString("\n", postfix = "\n") { line ->
                            if (line.startsWith(menuCommand)) "$line || echo \"$warning\" >&2" else line
                        },
                    )
                }
                run("dpkg-deb", "--root-owner-group", "--build", unpacked.path, deb.path)
                unpacked.deleteRecursively()
            }
        }
    }
}

tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    (findProperty("benchmarkHome") as String?)?.let { systemProperty("user.home", it) }
    (findProperty("benchmarkJfr") as String?)?.let { recording ->
        val delay = findProperty("benchmarkDelaySeconds") ?: "20"
        val duration = findProperty("benchmarkSeconds") ?: "60"
        doFirst { jvmArgs("-XX:StartFlightRecording=delay=${delay}s,duration=${duration}s,filename=$recording,settings=default") }
    }
}

kover {
    reports {
        filters {
            excludes {
                annotatedBy("androidx.compose.runtime.Composable", "androidx.compose.ui.tooling.preview.Preview")
                classes("*ComposableSingletons*")
            }
        }
        verify {
            rule("desktop app lines") {
                minBound(97, CoverageUnit.LINE)
            }
            rule("desktop app branches") {
                minBound(95, CoverageUnit.BRANCH)
            }
        }
    }
}
