package app.luxion.shogunai.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.luxion.shogunai.domain.model.HostPathSource
import app.luxion.shogunai.domain.model.AgentToolId
import app.luxion.shogunai.domain.model.CheckState
import app.luxion.shogunai.domain.model.HostOs
import app.luxion.shogunai.domain.model.InstallationCheck
import app.luxion.shogunai.domain.model.InstallationFinding
import app.luxion.shogunai.domain.model.InstallationReport
import app.luxion.shogunai.domain.model.JavaSource
import app.luxion.shogunai.domain.model.LocalFileOrigin
import app.luxion.shogunai.domain.model.MultirepoProblem
import app.luxion.shogunai.domain.model.ProviderToolId
import app.luxion.shogunai.domain.model.ProviderToolProblem
import app.luxion.shogunai.domain.model.ThemeMode
import app.luxion.shogunai.domain.model.UnavailableLocalFile
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.domain.model.CommandLineToolState
import app.luxion.shogunai.domain.model.HooksInstallState
import app.luxion.shogunai.ui.i18n.EnglishStrings
import app.luxion.shogunai.ui.i18n.LocalStrings
import app.luxion.shogunai.ui.i18n.SpanishStrings
import app.luxion.shogunai.ui.i18n.Strings
import app.luxion.shogunai.ui.theme.ShogunAiTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class InstallationCheckUiTest {

    private val settings = "/home/dev/.claude/settings.json"
    private val base = "/home/dev/projects/main-repo"
    private val multirepo = "/home/dev/projects/product"
    private val brokenLink = UnavailableLocalFile("keys.properties", "$base/keys.properties", LocalFileOrigin.REPOSITORY, UnavailableReason.BrokenLink("/missing/keys.properties"))

    private val everyFinding = listOf(
        InstallationCheck(CheckState.PASSED, InstallationFinding.Git("/usr/bin/git", "2.45.1", "2.29")),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Git("/usr/bin/git", "2.25.1", "2.29")),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Git(null, null, "2.29")),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Git("/usr/bin/git", null, "2.29", "permission denied")),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Git(null, null, "2.29", "boom")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.PathSource(HostPathSource.LOGIN_SHELL, "/bin/zsh")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.PathSource(HostPathSource.PROCESS, "/bin/zsh")),
        InstallationCheck(CheckState.WARNING, InstallationFinding.PathSource(HostPathSource.FALLBACK, null)),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ShogunCommand(CommandLineToolState.AVAILABLE, "/home/dev/.local/bin/shogun", "/home/dev/.local/bin", false)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ShogunCommand(CommandLineToolState.INSTALLED_NOT_ON_PATH, "/home/dev/.local/bin/shogun", "/home/dev/.local/bin", false)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ShogunCommand(CommandLineToolState.INSTALLED_NOT_ON_PATH, "C:\\shogun.cmd", "C:\\bin", true)),
        InstallationCheck(CheckState.FAILED, InstallationFinding.ShogunCommand(CommandLineToolState.BROKEN, "/home/dev/.local/bin/shogun", "/home/dev/.local/bin", false)),
        InstallationCheck(CheckState.FAILED, InstallationFinding.ShogunCommand(CommandLineToolState.MISSING, null, null, false)),
        InstallationCheck(CheckState.PASSED, InstallationFinding.Hooks(settings, HooksInstallState.INSTALLED)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.Hooks(settings, HooksInstallState.MISSING)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.Hooks(settings, HooksInstallState.OUTDATED, listOf("SessionStart"))),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Hooks(settings, HooksInstallState.INSTALLED, shogun = CommandLineToolState.MISSING)),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Hooks(settings, HooksInstallState.INSTALLED, shogun = CommandLineToolState.BROKEN)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.Hooks(settings, HooksInstallState.INSTALLED, shogun = CommandLineToolState.INSTALLED_NOT_ON_PATH)),
        InstallationCheck(CheckState.FAILED, InstallationFinding.Hooks(settings, null, invalidDetail = "Unexpected JSON token")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.AgentTool(AgentToolId.HERDR, "/opt/homebrew/bin/herdr")),
        InstallationCheck(CheckState.NOT_FOUND, InstallationFinding.AgentTool(AgentToolId.ORCA, null)),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_CLI, "/opt/homebrew/bin/android", version = "1.1.16919734")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_CLI, "/opt/homebrew/bin/android")),
        InstallationCheck(
            CheckState.NOT_FOUND,
            InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_CLI, null, ProviderToolProblem.NotFound(emptyList(), listOf("android"))),
        ),
        InstallationCheck(CheckState.PASSED, InstallationFinding.AndroidSkill(emptyList())),
        InstallationCheck(CheckState.WARNING, InstallationFinding.AndroidSkill(listOf("/home/dev/.claude/skills"))),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProjectFiles("main-repo", base, false, 0, emptyList())),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProjectFiles("main-repo", base, false, 1, emptyList())),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProjectFiles("main-repo", base, false, 3, emptyList())),
        InstallationCheck(CheckState.FAILED, InstallationFinding.ProjectFiles("main-repo", base, true, 0, emptyList())),
        InstallationCheck(CheckState.FAILED, InstallationFinding.ProjectFiles("main-repo", base, false, 0, emptyList(), "not a git repository")),
        InstallationCheck(
            CheckState.FAILED,
            InstallationFinding.ProjectFiles(
                "main-repo", base, false, 3,
                listOf(
                    brokenLink,
                    UnavailableLocalFile("local.properties", "$base/local.properties", LocalFileOrigin.PROJECT, UnavailableReason.Missing),
                    UnavailableLocalFile("keys.p12", "$base/keys.p12", LocalFileOrigin.PROJECT, UnavailableReason.Unreadable("denied")),
                ),
            ),
        ),
    ) + ProviderToolId.entries.filter { it != ProviderToolId.PROVIDERS }.flatMap { tool ->
        listOf(
            InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", tool, "/usr/local/bin/${tool.id}", installed = 2)),
            InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", tool, null, ProviderToolProblem.NotFound(listOf("/opt/${tool.id}"), listOf(tool.id)))),
            InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", tool, "/usr/local/bin/${tool.id}", ProviderToolProblem.Unusable("exit code 1"))),
        )
    } + listOf(
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.IOS_SIMULATOR, null, installed = 1)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.FLUTTER, null, ProviderToolProblem.Unusable(null))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.XCODE, null, ProviderToolProblem.NeedsMacOs)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_SDK, "/opt/android-sdk", ProviderToolProblem.NoAndroidVirtualDevice, 0)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.IOS_SIMULATOR, null, ProviderToolProblem.NoIosRuntime, 0)),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.PROVIDERS, null, ProviderToolProblem.ProvidersUnreadable("malformed"))),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE, "/repo/gradlew", version = "8.10.2")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.MAVEN_JAVA, "/usr/bin/java", version = "17")),
        InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_DAEMON, null, version = "27.3.1")),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE_JAVA, null, ProviderToolProblem.JavaHomeInvalid("/opt/jdk-gone"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE_JAVA, "/usr/bin/java", ProviderToolProblem.JavaTooOld(11, 17, "9.1.0"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.MAVEN_JAVA, "/usr/bin/java", ProviderToolProblem.JavaTooOld(11, 17, "4.0.0"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE_JAVA, "/usr/bin/java", ProviderToolProblem.GradleTooOld(21, "8.4", "8.5"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_COMPOSE, "/usr/bin/docker", ProviderToolProblem.TooOld("1.29.2", "2.0"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_DAEMON, null, ProviderToolProblem.DaemonNotRunning(HostOs.MACOS, "Cannot connect"))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_DAEMON, null, ProviderToolProblem.DaemonNotRunning(HostOs.LINUX, null))),
        InstallationCheck(CheckState.WARNING, InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_DAEMON, null, ProviderToolProblem.DaemonNotRunning(HostOs.WINDOWS, null))),
    ) + gradleBuildJava + listOf(
        InstallationCheck(CheckState.PASSED, InstallationFinding.MultirepoCheck(multirepo, "product", listOf("app", "api"), 1, emptyList())),
        InstallationCheck(CheckState.PASSED, InstallationFinding.MultirepoCheck(multirepo, "product", listOf("app", "api"), 2, emptyList())),
        InstallationCheck(CheckState.WARNING, InstallationFinding.MultirepoCheck(multirepo, "product", emptyList(), 0, listOf(MultirepoProblem.DeclarationMissing))),
        InstallationCheck(
            CheckState.FAILED,
            InstallationFinding.MultirepoCheck(
                multirepo, "product", listOf("app", "api"), 1,
                listOf(
                    MultirepoProblem.InvalidDeclaration("$multirepo/.shogunai-multirepo.json", "worktreesRoot is missing"),
                    MultirepoProblem.RepositoryMissing("api", "$multirepo/product-api"),
                    MultirepoProblem.NotTrusted,
                    MultirepoProblem.ListingFailed("app", null),
                    MultirepoProblem.GroupWorktreeMissing("feature/TASK-123", "app", "/home/dev/worktrees/app/TASK-123"),
                ),
            ),
        ),
        InstallationCheck(CheckState.WARNING, InstallationFinding.MultirepoCheck(multirepo, "product", listOf("app"), 0, listOf(MultirepoProblem.NotTrusted))),
    )

    private val gradleBuildJava: List<InstallationCheck>
        get() {
            val daemon = ProviderToolId.GRADLE_DAEMON_JAVA
            val searched = listOf("/home/dev/.gradle/jdks", "/usr/lib/jvm")
            fun tool(tool: ProviderToolId, location: String?, problem: ProviderToolProblem? = null, version: String? = null, provisioned: Boolean = false, java: Int? = null) =
                InstallationCheck(
                    if (problem == null) CheckState.PASSED else CheckState.WARNING,
                    InstallationFinding.ProviderTool("main-repo", tool, location, problem, version = version, provisioned = provisioned, java = java),
                )
            return listOf(
                tool(daemon, "/opt/jdk-21", version = "21"),
                tool(daemon, null, version = "21", provisioned = true),
                tool(ProviderToolId.GRADLE_TOOLCHAINS, null, version = "17, 21"),
                tool(ProviderToolId.GRADLE_TOOLCHAINS, null, version = "17", provisioned = true),
                tool(ProviderToolId.ANDROID_GRADLE_PLUGIN_JAVA, null, version = "8.5.2", java = 17),
                tool(daemon, null, ProviderToolProblem.JavaNotInstalled(listOf(21), searched), "21"),
                tool(ProviderToolId.GRADLE_TOOLCHAINS, null, ProviderToolProblem.JavaNotInstalled(listOf(11, 17), searched), "11, 17"),
                tool(daemon, null, ProviderToolProblem.GradleJavaHomeInvalid("/opt/jdk-gone", "/repo/gradle.properties")),
                tool(daemon, "/repo/gradle/gradle-daemon-jvm.properties", ProviderToolProblem.DaemonCriteriaUnreadable("/repo/gradle/gradle-daemon-jvm.properties")),
            ) + JavaSource.entries.flatMap { source ->
                listOf(
                    tool(daemon, null, ProviderToolProblem.JavaTooOld(11, 17, "9.1.0", source), "11"),
                    tool(daemon, null, ProviderToolProblem.GradleTooOld(25, "8.10", "9.1", source), "25"),
                    tool(ProviderToolId.ANDROID_GRADLE_PLUGIN_JAVA, null, ProviderToolProblem.AndroidGradlePluginNeedsJava(11, 17, "8.2.0", source), "8.2.0", java = 11),
                )
            }
        }

    @Test
    fun `the Java the Gradle build chooses reads in both languages`() {
        val byText = gradleBuildJava.associate { EnglishStrings.installationSummary(it) to SpanishStrings.installationSummary(it) }
        assertEquals("main-repo: Java del daemon de Gradle es Java 21 en /opt/jdk-21", byText["main-repo: Java for Gradle's daemon is Java 21 at /opt/jdk-21"])
        assertEquals(
            "main-repo: Java del daemon de Gradle es Java 21, que Gradle descarga si falta",
            byText["main-repo: Java for Gradle's daemon is Java 21, which Gradle downloads when it's missing"],
        )
        assertEquals("main-repo: Toolchains de Java: Java 17, 21 instalados", byText["main-repo: Java toolchains: Java 17, 21 installed"])
        assertEquals(
            "main-repo: el Android Gradle Plugin 8.5.2 se ejecuta con Java 17",
            byText["main-repo: the Android Gradle Plugin 8.5.2 runs on Java 17"],
        )
        assertEquals(
            "main-repo: Toolchains de Java: Java 11 y 17 no están instalados (se ha buscado en /home/dev/.gradle/jdks, /usr/lib/jvm)",
            byText["main-repo: Java toolchains: Java 11 and 17 aren't installed (looked in /home/dev/.gradle/jdks, /usr/lib/jvm)"],
        )
        assertEquals(
            "main-repo: Java del daemon de Gradle: Java 21 no está instalado (se ha buscado en /home/dev/.gradle/jdks, /usr/lib/jvm)",
            byText["main-repo: Java for Gradle's daemon: Java 21 isn't installed (looked in /home/dev/.gradle/jdks, /usr/lib/jvm)"],
        )
        val agp = gradleBuildJava.first { (it.finding as InstallationFinding.ProviderTool).problem is ProviderToolProblem.AndroidGradlePluginNeedsJava }
        assertEquals(
            "main-repo: the Android Gradle Plugin 8.2.0 needs Java 17 or newer, but Gradle's daemon runs Java 11",
            EnglishStrings.installationSummary(agp),
        )
        assertEquals("Install Java 17 or newer and point JAVA_HOME at it.", EnglishStrings.installationFix(agp))
        assertEquals("Instala Java 17 o posterior y apunta JAVA_HOME a él.", SpanishStrings.installationFix(agp))
        val fixes = gradleBuildJava.map { EnglishStrings.installationFix(it) }
        assertTrue("Raise the daemon's Java to 17 or newer with ./gradlew updateDaemonJvm --jvm-version=17." in fixes, "$fixes")
        assertTrue("Update the project's Gradle wrapper to 9.1 or newer, or lower toolchainVersion in gradle/gradle-daemon-jvm.properties." in fixes, "$fixes")
    }

    private fun ComposeUiTest.show(strings: Strings = EnglishStrings, content: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalStrings provides strings) {
            ShogunAiTheme(ThemeMode.LIGHT, content)
        }
    }

    @Test
    fun `every finding has a summary in both languages, and a fix unless it passed`() {
        listOf(EnglishStrings, SpanishStrings).forEach { strings ->
            everyFinding.forEach { check ->
                assertTrue(strings.installationSummary(check).isNotBlank(), "$check")
                val fix = strings.installationFix(check)
                if (check.state == CheckState.PASSED) assertNull(fix, "$check") else assertTrue(!fix.isNullOrBlank(), "$check")
            }
            CheckState.entries.forEach { assertTrue(strings.installationState(it).isNotBlank()) }
        }
    }

    @Test
    fun `Spanish texts leave no English behind`() {
        val english = listOf(" isn't ", " is at ", " the PATH", "Install ", "Couldn't", " doesn't ", "local file", " can't ")
        everyFinding.forEach { check ->
            val text = SpanishStrings.installationSummary(check) + "\n" + SpanishStrings.installationFix(check).orEmpty()
            english.forEach { word -> assertTrue(word !in text, "\"$word\" in \"$text\"") }
        }
    }

    @Test
    fun `a missing provider tool and a broken multirepo read in both languages`() {
        val sdk = InstallationCheck(
            CheckState.WARNING,
            InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_SDK, null, ProviderToolProblem.NotFound(listOf("ANDROID_HOME"))),
        )
        assertEquals("main-repo: Android SDK isn't installed; the emulator provider needs it (looked in ANDROID_HOME)", EnglishStrings.installationSummary(sdk))
        assertEquals("main-repo: Android SDK no está instalado; lo necesita el proveedor emulator (se ha buscado en ANDROID_HOME)", SpanishStrings.installationSummary(sdk))
        assertTrue(SpanishStrings.installationFix(sdk)!!.startsWith("Instala el SDK de Android"))

        val group = InstallationCheck(
            CheckState.WARNING,
            InstallationFinding.MultirepoCheck(multirepo, "product", listOf("app", "api"), 1, listOf(MultirepoProblem.GroupWorktreeMissing("feature/TASK-123", "app", "/home/dev/worktrees/app/TASK-123"))),
        )
        assertEquals("Multirepo product: 1 problem in $multirepo", EnglishStrings.installationSummary(group))
        assertEquals("Multirepo product: 1 problema en $multirepo", SpanishStrings.installationSummary(group))
        assertEquals(
            "Group feature/TASK-123: the folder /home/dev/worktrees/app/TASK-123 of its app worktree doesn't exist. Restore it, or run git worktree prune in app.",
            EnglishStrings.installationFix(group),
        )
    }

    @Test
    fun `provider runtimes read in both languages`() {
        val java = InstallationCheck(
            CheckState.WARNING,
            InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE_JAVA, "/usr/bin/java", ProviderToolProblem.JavaTooOld(11, 17, "9.1.0")),
        )
        assertEquals("main-repo: Java for Gradle is Java 11 at /usr/bin/java, but Gradle 9.1.0 needs Java 17 or newer", EnglishStrings.installationSummary(java))
        assertEquals("main-repo: Java de Gradle es Java 11 en /usr/bin/java, pero Gradle 9.1.0 necesita Java 17 o posterior", SpanishStrings.installationSummary(java))

        val passed = InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.GRADLE_JAVA, "/usr/bin/java", version = "21"))
        assertEquals("main-repo: Java for Gradle is Java 21 at /usr/bin/java", EnglishStrings.installationSummary(passed))

        val daemon = InstallationCheck(
            CheckState.WARNING,
            InstallationFinding.ProviderTool("main-repo", ProviderToolId.DOCKER_DAEMON, null, ProviderToolProblem.DaemonNotRunning(HostOs.LINUX, "Cannot connect")),
        )
        assertEquals("main-repo: Docker's daemon isn't running: Cannot connect", EnglishStrings.installationSummary(daemon))
        assertEquals("main-repo: el daemon de Docker no está en marcha: Cannot connect", SpanishStrings.installationSummary(daemon))
        assertTrue(EnglishStrings.installationFix(daemon)!!.contains("sudo systemctl start docker"))
        assertTrue(SpanishStrings.installationFix(daemon)!!.startsWith("Arranca el servicio de Docker"))
    }

    @Test
    fun `the overview counts failures and warnings`() {
        fun report(vararg states: CheckState) =
            InstallationReport(states.map { InstallationCheck(it, InstallationFinding.AgentTool(AgentToolId.ORCA, null)) })

        assertEquals("Everything ShogunAi needs is in place.", EnglishStrings.installationOverview(report(CheckState.PASSED, CheckState.NOT_FOUND)))
        assertEquals("1 warning; ShogunAi works, but see below.", EnglishStrings.installationOverview(report(CheckState.WARNING)))
        assertEquals("2 warnings; ShogunAi works, but see below.", EnglishStrings.installationOverview(report(CheckState.WARNING, CheckState.WARNING)))
        assertEquals("1 problem stops ShogunAi from working.", EnglishStrings.installationOverview(report(CheckState.FAILED)))
        assertEquals("2 problems stop ShogunAi from working and 1 warning.", EnglishStrings.installationOverview(report(CheckState.FAILED, CheckState.FAILED, CheckState.WARNING)))
        assertEquals("Todo lo que ShogunAi necesita está en su sitio.", SpanishStrings.installationOverview(report(CheckState.PASSED)))
        assertEquals("1 aviso; ShogunAi funciona, pero revisa lo de abajo.", SpanishStrings.installationOverview(report(CheckState.WARNING)))
        assertEquals("3 avisos; ShogunAi funciona, pero revisa lo de abajo.", SpanishStrings.installationOverview(report(CheckState.WARNING, CheckState.WARNING, CheckState.WARNING)))
        assertEquals("1 problema impide que ShogunAi funcione.", SpanishStrings.installationOverview(report(CheckState.FAILED)))
        assertEquals("2 problemas impiden que ShogunAi funcione y hay 2 avisos.", SpanishStrings.installationOverview(report(CheckState.FAILED, CheckState.FAILED, CheckState.WARNING, CheckState.WARNING)))
        assertEquals("1 problema impide que ShogunAi funcione y hay 1 aviso.", SpanishStrings.installationOverview(report(CheckState.FAILED, CheckState.WARNING)))
    }

    @Test
    fun `a project's broken link names the file, its target and the fix`() {
        val check = InstallationCheck(CheckState.FAILED, InstallationFinding.ProjectFiles("main-repo", base, false, 1, listOf(brokenLink)))

        assertEquals("main-repo: 1 local file can't be copied or linked from $base", EnglishStrings.installationSummary(check))
        assertEquals(
            "keys.properties: a link to /missing/keys.properties, which doesn't exist\n" +
                "Restore the targets of the broken links, or remove them from .shogunai.json or .worktreeinclude.",
            EnglishStrings.installationFix(check),
        )
        assertEquals(
            "keys.properties: es un enlace a /missing/keys.properties, que no existe\n" +
                "Restaura los destinos de los enlaces rotos, o quítalos de .shogunai.json o .worktreeinclude.",
            SpanishStrings.installationFix(check),
        )
    }

    @Test
    fun `the state runs the check, and runs it again`() = runBlocking {
        var runs = 0
        val state = InstallationCheckState {
            runs++
            InstallationReport(listOf(InstallationCheck(if (runs == 1) CheckState.WARNING else CheckState.PASSED, InstallationFinding.Hooks(settings, HooksInstallState.MISSING))))
        }
        assertEquals(InstallationCheckResult.Running, state.result)

        state.run()
        assertEquals(CheckState.WARNING, assertIs<InstallationCheckResult.Done>(state.result).report.checks.single().state)
        state.run()
        assertEquals(CheckState.PASSED, assertIs<InstallationCheckResult.Done>(state.result).report.checks.single().state)
    }

    @Test
    fun `the state is running while the check runs and keeps a failure`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val state = InstallationCheckState {
            gate.await()
            throw IllegalStateException("projects.json is unreadable")
        }

        val running = async { state.run() }
        yield()
        assertEquals(InstallationCheckResult.Running, state.result)
        gate.complete(Unit)
        running.await()

        assertEquals("projects.json is unreadable", assertIs<InstallationCheckResult.Failed>(state.result).error.message)
    }

    @Test
    fun `the window lists each check with its state, summary and fix`() = runComposeUiTest {
        val report = InstallationReport(
            listOf(
                InstallationCheck(CheckState.PASSED, InstallationFinding.Git("/usr/bin/git", "2.45.1", "2.29")),
                InstallationCheck(CheckState.WARNING, InstallationFinding.Hooks(settings, HooksInstallState.MISSING)),
            ),
        )
        var again = 0
        var copies = 0
        show { InstallationCheckContent(InstallationCheckResult.Done(report), copied = false, onCheckAgain = { again++ }, onCopyReport = { copies++ }) }

        onNodeWithText("1 warning; ShogunAi works, but see below.").assertIsDisplayed()
        onNodeWithText("OK").assertIsDisplayed()
        onNodeWithText("Git 2.45.1 at /usr/bin/git").assertIsDisplayed()
        onNodeWithText("Warning").assertIsDisplayed()
        onNodeWithText("ShogunAi's Claude Code hooks aren't installed").assertIsDisplayed()
        onNodeWithText("Install them from Preferences › Claude Code, or run shogun hooks install.").assertIsDisplayed()
        onNodeWithText("Check Again").performClick()
        onNodeWithText("Copy Diagnostic Report").performClick()

        assertEquals(1, again)
        assertEquals(1, copies)
    }

    @Test
    fun `the window shows the check in Spanish`() = runComposeUiTest {
        val report = InstallationReport(listOf(InstallationCheck(CheckState.FAILED, InstallationFinding.ShogunCommand(CommandLineToolState.MISSING, null, null, false))))
        show(SpanishStrings) { InstallationCheckContent(InstallationCheckResult.Done(report), copied = true, onCheckAgain = {}, onCopyReport = {}) }

        onNodeWithText("1 problema impide que ShogunAi funcione.").assertIsDisplayed()
        onNodeWithText("Fallo").assertIsDisplayed()
        onNodeWithText("El comando shogun no está instalado").assertIsDisplayed()
        onNodeWithText("Instala el comando desde Preferencias › Claude Code.").assertIsDisplayed()
        onNodeWithText("Volver a comprobar").assertIsDisplayed()
        onNodeWithText(SpanishStrings.copied).assertIsDisplayed()
    }

    @Test
    fun `while running the window says so and can't check again`() = runComposeUiTest {
        show { InstallationCheckContent(InstallationCheckResult.Running, copied = false, onCheckAgain = {}, onCopyReport = {}) }

        onNodeWithText("Checking the installation…").assertIsDisplayed()
        onNodeWithText("Check Again").assertIsNotEnabled()
    }

    @Test
    fun `a check that couldn't run says why`() = runComposeUiTest {
        show { InstallationCheckContent(InstallationCheckResult.Failed(IllegalStateException("projects.json is unreadable")), copied = false, onCheckAgain = {}, onCopyReport = {}) }

        onNodeWithText("Couldn't run the check: projects.json is unreadable").assertIsDisplayed()
    }

    @Test
    fun `the android cli and its skill read in both languages`() {
        val missing = InstallationCheck(
            CheckState.NOT_FOUND,
            InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_CLI, null, ProviderToolProblem.NotFound(emptyList(), listOf("android"))),
        )
        assertEquals("main-repo: Android CLI isn't installed (optional)", EnglishStrings.installationSummary(missing))
        assertEquals("main-repo: CLI de Android no está instalado (opcional)", SpanishStrings.installationSummary(missing))

        val unreadable = InstallationCheck(CheckState.PASSED, InstallationFinding.ProviderTool("main-repo", ProviderToolId.ANDROID_CLI, "/opt/homebrew/bin/android"))
        assertEquals("main-repo: Android CLI is at /opt/homebrew/bin/android, but its version couldn't be read", EnglishStrings.installationSummary(unreadable))

        val skill = InstallationCheck(CheckState.WARNING, InstallationFinding.AndroidSkill(listOf("/home/dev/.claude/skills")))
        assertTrue(SpanishStrings.installationSummary(skill).startsWith("La skill android-cli de Google está instalada en /home/dev/.claude/skills"))
        assertTrue(EnglishStrings.installationFix(skill)!!.contains("android --no-metrics skills remove android-cli"))
        assertTrue("android init" !in EnglishStrings.installationFix(skill)!! + SpanishStrings.installationFix(skill)!!)
    }
}
