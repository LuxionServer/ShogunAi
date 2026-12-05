package app.luxion.shogunai.cli

import app.luxion.shogunai.domain.model.AvdProblem
import app.luxion.shogunai.domain.model.AvdFailure
import app.luxion.shogunai.engine.ShogunEngine
import app.luxion.shogunai.domain.ScriptedShellCommandExecutor
import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.model.FlutterProvider
import app.luxion.shogunai.domain.model.NodeProvider
import app.luxion.shogunai.domain.model.PythonProvider
import app.luxion.shogunai.domain.FakeMachineCapacity
import app.luxion.shogunai.domain.FakeResourceLimitsRepository
import app.luxion.shogunai.domain.model.RepositoryApprovalSubject
import app.luxion.shogunai.domain.model.CapacityProfile
import app.luxion.shogunai.domain.model.DerivedDataQuotaMode
import app.luxion.shogunai.domain.model.ResourceSettings
import app.luxion.shogunai.domain.model.RunnerId
import app.luxion.shogunai.domain.io.ProjectRepository
import app.luxion.shogunai.BuildInfo
import app.luxion.shogunai.domain.FakeAgentSessionStore
import app.luxion.shogunai.domain.FakeClaudeSessionRegistry
import app.luxion.shogunai.domain.FakeAndroidSdk
import app.luxion.shogunai.domain.FakeAppleSimulators
import app.luxion.shogunai.domain.FakeComposeProjectRegistry
import app.luxion.shogunai.domain.FakeComposeProjectSource
import app.luxion.shogunai.domain.io.ComposeRegistryEntry
import app.luxion.shogunai.domain.model.ComposeAction
import app.luxion.shogunai.domain.model.ComposeResource
import app.luxion.shogunai.domain.model.ComposeResourceKind
import app.luxion.shogunai.domain.FakeMavenDaemonSource
import app.luxion.shogunai.domain.model.ComposeProject
import app.luxion.shogunai.domain.model.DockerComposeProvider
import app.luxion.shogunai.domain.model.MavenDaemonProcess
import app.luxion.shogunai.domain.model.MavenProvider
import app.luxion.shogunai.domain.FakeDerivedDataSource
import app.luxion.shogunai.domain.FakeEnvironmentStateStore
import app.luxion.shogunai.domain.FakeFileManager
import app.luxion.shogunai.domain.model.UnavailableReason
import app.luxion.shogunai.domain.FakeHerdrClient
import app.luxion.shogunai.domain.io.HerdrClient
import app.luxion.shogunai.domain.model.HerdrPlugin
import app.luxion.shogunai.domain.model.HerdrPluginStep
import app.luxion.shogunai.domain.FakeHerdrConfigSource
import app.luxion.shogunai.domain.FakeGitHubClient
import app.luxion.shogunai.domain.FakeOrcaClient
import app.luxion.shogunai.domain.FakeToolPreferenceRepository
import app.luxion.shogunai.domain.io.OrcaWorkspaceStore
import app.luxion.shogunai.domain.FakePortProbe
import app.luxion.shogunai.domain.FakeGradleDaemonSource
import app.luxion.shogunai.domain.FakeKmpTestWiring
import app.luxion.shogunai.domain.FakeGradleDaemonSource.Companion.gradleDaemon
import app.luxion.shogunai.domain.FakeGradleDaemonSource.Companion.kotlinDaemon
import app.luxion.shogunai.domain.FakeProjectRepository
import app.luxion.shogunai.domain.FakeRepositoryTrust
import app.luxion.shogunai.domain.FakeProvisioningRecordStore
import app.luxion.shogunai.domain.FakeRepositoryProvisioningSource
import app.luxion.shogunai.domain.executor.CommandResult
import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.model.AgentLaunchConfig
import app.luxion.shogunai.domain.model.DaemonState
import app.luxion.shogunai.domain.model.EnvironmentDeclaration
import app.luxion.shogunai.domain.model.parseEnvironmentVariable
import app.luxion.shogunai.domain.model.EmulatorProvider
import app.luxion.shogunai.domain.model.EmulatorState
import app.luxion.shogunai.domain.model.HerdrAgent
import app.luxion.shogunai.domain.model.AgentSessionRecord
import app.luxion.shogunai.domain.model.AgentState
import app.luxion.shogunai.domain.model.ClaudeSession
import app.luxion.shogunai.domain.model.SimulatorState
import app.luxion.shogunai.domain.model.WorktreeError
import app.luxion.shogunai.domain.model.GradleClient
import app.luxion.shogunai.domain.model.GradleProvider
import app.luxion.shogunai.domain.model.HoldingBuild
import app.luxion.shogunai.domain.model.IosSimulatorProvider
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.PackageCacheSizes
import app.luxion.shogunai.domain.model.RepositoryProviders
import app.luxion.shogunai.domain.model.RepositoryProvisioning
import app.luxion.shogunai.domain.model.XcodeProvider
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import app.luxion.shogunai.domain.model.HerdrPane
import app.luxion.shogunai.domain.model.HostOs
import app.luxion.shogunai.domain.model.AgentActivity
import app.luxion.shogunai.domain.model.AgentTool
import app.luxion.shogunai.domain.model.OrcaAgent
import app.luxion.shogunai.domain.model.OrcaPort
import app.luxion.shogunai.domain.model.OrcaRepo
import app.luxion.shogunai.domain.model.OrcaTerminal
import app.luxion.shogunai.domain.model.OrcaWorktree
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShogunCliTest {

    private val resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE))

    private val base = "/home/dev/projects/main-repo"
    private val worktreesRoot = "/home/dev/projects/worktrees"
    private val merged = "$worktreesRoot/TASK-1"
    private val dirty = "$base/.claude/worktrees/spike"
    private val project = Project(
        id = "p",
        name = "Main repo",
        config = ProjectConfig(baseRepositoryPath = base, worktreesRoot = worktreesRoot, secretFiles = listOf("local.properties")),
    )

    private val porcelain = """
        worktree $base
        HEAD 1111111111111111111111111111111111111111
        branch refs/heads/main

        worktree $merged
        HEAD 2222222222222222222222222222222222222222
        branch refs/heads/feature/TASK-1

        worktree $dirty
        HEAD 3333333333333333333333333333333333333333
        branch refs/heads/worktree-spike
        locked claude session
    """.trimIndent()

    private class Executor(private val responder: (List<String>, String?) -> CommandResult?) : ScriptedShellCommandExecutor() {
        val calls = mutableListOf<Pair<List<String>, String?>>()

        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            calls += command to workingDirectory
            return responder(command, workingDirectory) ?: ok(command)
        }

        fun ran(vararg args: String) = calls.any { it.first == args.toList() }

        companion object {
            fun ok(command: List<String>, stdout: String = "") = CommandResult(command, 0, stdout, "")
            fun fail(command: List<String>, stderr: String = "boom", exitCode: Int = 1) = CommandResult(command, exitCode, "", stderr)
        }
    }

    private fun repositoryExecutor(
        extra: (List<String>, String?) -> CommandResult? = { _, _ -> null },
    ) = Executor { command, directory ->
        extra(command, directory) ?: when {
            command.containsAll(listOf("rev-parse", "--git-common-dir")) -> Executor.ok(command, "$base/.git\n")
            command.take(3) == listOf("git", "worktree", "list") -> Executor.ok(command, porcelain)
            command.take(2) == listOf("git", "symbolic-ref") -> Executor.fail(command)
            command.take(2) == listOf("git", "rev-parse") && command.last() == "refs/heads/main" -> Executor.ok(command)
            command.take(2) == listOf("git", "rev-parse") && command.last() == "HEAD^{commit}" -> Executor.ok(command, "abc123\n")
            command.take(2) == listOf("git", "rev-parse") -> Executor.fail(command)
            "status" in command && directory == dirty -> Executor.ok(command, " M a.kt\n M b.kt\n")
            "rev-list" in command && command.last() == "@{upstream}...HEAD" -> Executor.fail(command)
            "rev-list" in command && directory == merged -> Executor.ok(command, "3\t0")
            "rev-list" in command -> Executor.ok(command, "0\t2")
            else -> null
        }
    }

    private val environmentStore = FakeEnvironmentStateStore()

    private val androidSdk = FakeAndroidSdk()
    private val appleSimulators = FakeAppleSimulators()
    private val physicalDevices = app.luxion.shogunai.domain.FakePhysicalDevices()
    private val deviceInventory = app.luxion.shogunai.domain.FakePhysicalDeviceInventoryStore()
    private val deviceLeases = app.luxion.shogunai.domain.FakePhysicalDeviceLeaseStore()
    private val kmpTestWiring = FakeKmpTestWiring()
    private val out = StringBuilder()
    private val err = StringBuilder()

    private fun cli(
        executor: ShellCommandExecutor,
        projects: List<Project> = listOf(project),
        fileManager: FakeFileManager = FakeFileManager(existing = listOf(base, "$base/local.properties")),
        provisioning: FakeRepositoryProvisioningSource = FakeRepositoryProvisioningSource(),
        workingDirectory: String = base,
        canonicalPath: (String) -> String = { it.trimEnd('/') },
        daemons: FakeGradleDaemonSource = FakeGradleDaemonSource(),
        derivedDataSource: FakeDerivedDataSource = FakeDerivedDataSource(),
        herdrWorktreesRoot: String = "/home/dev/.herdr/worktrees",
        herdr: HerdrClient = FakeHerdrClient(),
        trust: FakeRepositoryTrust = FakeRepositoryTrust(),
        answer: String? = null,
        projectRepository: ProjectRepository = FakeProjectRepository(projects),
        sessionStore: FakeAgentSessionStore = FakeAgentSessionStore(),
        environment: Map<String, String> = emptyMap(),
        mavenDaemons: FakeMavenDaemonSource = FakeMavenDaemonSource(),
        composeProjects: FakeComposeProjectSource = FakeComposeProjectSource(),
        composeRegistry: FakeComposeProjectRegistry = FakeComposeProjectRegistry(),
        records: FakeProvisioningRecordStore = FakeProvisioningRecordStore(),
        claudeSessions: FakeClaudeSessionRegistry = FakeClaudeSessionRegistry(),
        packageCaches: PackageCacheSizes = PackageCacheSizes(),
        orca: FakeOrcaClient = FakeOrcaClient(installed = false),
        gitHub: FakeGitHubClient = FakeGitHubClient(),
        orcaWorkspaces: OrcaWorkspaceStore = OrcaWorkspaceStore.NONE,
        runner: app.luxion.shogunai.domain.io.ToolPreferenceRepository = FakeToolPreferenceRepository(),
        onShutdown: (Thread) -> () -> Unit = { hook -> Runtime.getRuntime().addShutdownHook(hook); { Runtime.getRuntime().removeShutdownHook(hook) } },
    ) = ShogunCli(
        engine = ShogunEngine(
            cliEnginePorts(
                executor = executor,
                fileManager = fileManager,
                projectRepository = projectRepository,
                provisioningSource = provisioning,
                gradleDaemons = daemons,
                gradleUserHome = gradleUserHome,
                environmentStateStore = environmentStore,
                portProbe = FakePortProbe(),
                androidSdk = androidSdk,
                appleSimulators = appleSimulators,
                kmpTestWiring = kmpTestWiring,
                resourceLimits = resourceLimits,
                machineCapacity = FakeMachineCapacity(),
                derivedData = derivedDataSource,
                herdrConfig = FakeHerdrConfigSource(herdrWorktreesRoot),
                orca = orca,
                gitHub = gitHub,
                orcaWorkspaces = orcaWorkspaces,
                workingDirectory = workingDirectory,
                herdr = herdr,
                trust = trust,
                environment = hostEnvironment("/home/dev", environment),
                agentSessions = sessionStore,
                mavenDaemons = mavenDaemons,
                composeProjects = composeProjects,
                composeRegistry = composeRegistry,
                provisioningRecords = records,
                claudeSessions = claudeSessions,
                packageCaches = { packageCaches },
                physicalDevices = listOf(physicalDevices),
                deviceInventory = deviceInventory,
                deviceLeases = deviceLeases,
            ),
        ),
        workingDirectory = workingDirectory,
        out = out,
        err = err,
        canonicalPath = canonicalPath,
        now = { now },
        toolPreferences = runner,
        herdrAgentStartTimeout = 100.milliseconds,
        readAnswer = { answer },
        environment = hostEnvironment("/home/dev", environment),
        isClaudeProcessAlive = { true },
        onShutdown = onShutdown,
    )

    private val gradleUserHome = "/home/dev/.gradle"
    private val now = Instant.parse("2026-10-16T11:00:00Z")
    private val idleSinceTenMinutes = DaemonState.Idle(Instant.parse("2026-10-16T10:50:00Z"))


    private fun declaring(providers: RepositoryProviders) = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = providers)),
    )

    @Test
    fun `stacks lists the detected stacks with their suggested providers`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/pom.xml"))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager).run(listOf("stacks"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("Maven  evidence=pom.xml  maven=suggested\n", out.toString())
    }

    @Test
    fun `stacks names Docker Compose as text and JSON`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/compose.yaml"))

        cli(repositoryExecutor(), fileManager = fileManager).run(listOf("stacks"))
        val text = out.toString()
        out.clear()
        cli(repositoryExecutor(), fileManager = fileManager).run(listOf("stacks", "--json"))

        assertTrue(text.startsWith("Docker Compose  evidence=compose.yaml"), text)
        assertTrue(out.contains("\"stack\":\"docker-compose\""), out.toString())
    }

    @Test
    fun `a shutdown while a command waits cancels it and exits with 130`() {
        val slowGit = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
                delay(60_000)
                return Executor.ok(command)
            }
        }

        val exitCode = cli(slowGit, onShutdown = { hook -> hook.start(); {} }).run(listOf("status"))

        assertEquals(130, exitCode)
    }

    @Test
    fun `stacks shows a declared provider as declared`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/pom.xml"))

        cli(repositoryExecutor(), fileManager = fileManager, provisioning = declaring(RepositoryProviders(maven = MavenProvider())))
            .run(listOf("stacks"))

        assertEquals("Maven  evidence=pom.xml  maven=declared\n", out.toString())
    }

    @Test
    fun `stacks says so and exits with 0 when nothing is detected`() {
        val exitCode = cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base, "$base/README.md"))).run(listOf("stacks"))

        assertEquals(0, exitCode)
        assertEquals("No known stack detected.\n", out.toString())
    }

    @Test
    fun `stacks outside a repository fails with 1`() {
        val executor = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }

        val exitCode = cli(executor, workingDirectory = "/tmp").run(listOf("stacks"))

        assertEquals(1, exitCode)
        assertTrue(err.isNotEmpty())
    }

    @Test
    fun `stacks json lists the stacks with their providers`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/pom.xml"))

        cli(repositoryExecutor(), fileManager = fileManager).run(listOf("stacks", "--json"))

        val stack = Json.parseToJsonElement(out.toString()).jsonObject.getValue("stacks").jsonArray.single().jsonObject
        assertEquals("maven", stack.getValue("stack").jsonPrimitive.content)
        assertEquals(false, stack.getValue("providers").jsonArray.single().jsonObject.getValue("declared").jsonPrimitive.content.toBoolean())
    }

    private fun secretsExecutor() = repositoryExecutor { command, _ ->
        if ("ls-files" in command && "*.jks" in command) Executor.ok(command, "local.properties\u0000keystore.properties\u0000") else null
    }

    private val secretsFileManager = FakeFileManager(
        existing = listOf(base),
        properties = mapOf("$base/keystore.properties" to mapOf("storeFile" to "../signing/release.jks")),
    )

    private val noLocalFiles = listOf(project.copy(config = project.config.copy(secretFiles = emptyList())))

    @Test
    fun `stacks lists the suggested mobile secrets and keystore warnings`() {
        val exitCode = cli(secretsExecutor(), projects = noLocalFiles, fileManager = secretsFileManager).run(listOf("stacks"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            Secret  local.properties  kind=local-properties  link=/local.properties
            Secret  keystore.properties  kind=signing-properties  link=/keystore.properties
            Warning  keystore.properties: storeFile=../signing/release.jks points outside the repository and won't resolve from a worktree

            """.trimIndent(),
            out.toString(),
        )
    }

    @Test
    fun `stacks doesn't suggest a secret the project already copies`() {
        cli(secretsExecutor(), fileManager = secretsFileManager).run(listOf("stacks"))

        assertFalse("link=/local.properties" in out.toString())
        assertTrue("link=/keystore.properties" in out.toString())
    }

    @Test
    fun `stacks json lists the secrets and keystore warnings`() {
        cli(secretsExecutor(), projects = noLocalFiles, fileManager = secretsFileManager).run(listOf("stacks", "--json"))

        val json = Json.parseToJsonElement(out.toString()).jsonObject
        val secret = json.getValue("secrets").jsonArray.first().jsonObject
        assertEquals("local.properties", secret.getValue("path").jsonPrimitive.content)
        assertEquals("local-properties", secret.getValue("kind").jsonPrimitive.content)
        assertEquals("/local.properties", secret.getValue("pattern").jsonPrimitive.content)
        val warning = json.getValue("keystoreWarnings").jsonArray.single().jsonObject
        assertEquals(
            mapOf("file" to "keystore.properties", "key" to "storeFile", "value" to "../signing/release.jks"),
            warning.mapValues { it.value.jsonPrimitive.content },
        )
    }

    @Test
    fun `maven lists the daemons with their memory and worktree`() {
        val daemons = FakeMavenDaemonSource(
            listOf(
                MavenDaemonProcess(20, 1_073_741_824, "$merged/service", idleSinceTenMinutes),
                MavenDaemonProcess(21, 1_073_741_824, "/home/dev/other", DaemonState.Busy),
            ),
        )
        val fileManager = FakeFileManager(existing = listOf(base, merged, "$merged/service", "/home/dev/other"))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager, mavenDaemons = daemons).run(listOf("maven"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            20  memory=1.0 GB  state=idle  idle-for=10m  worktree=$merged
            21  memory=1.0 GB  state=busy  worktree=other-project
            total  memory=2.0 GB  daemons=2

            """.trimIndent(),
            out.toString(),
        )
    }

    @Test
    fun `maven without daemons says so`() {
        assertEquals(0, cli(repositoryExecutor()).run(listOf("maven")))
        assertEquals("No Maven daemons running.\n", out.toString())
    }

    @Test
    fun `maven works outside a repository`() {
        val executor = Executor { command, _ -> Executor.fail(command, "not a git repository", 128) }
        val daemons = FakeMavenDaemonSource(listOf(MavenDaemonProcess(20, 1_048_576, "/x")))

        val exitCode = cli(executor, mavenDaemons = daemons, workingDirectory = "/tmp").run(listOf("maven"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("20  memory=1.0 MB  state=unknown\ntotal  memory=1.0 MB  daemons=1\n", out.toString())
    }

    private fun mavenDaemon(pid: Long, state: DaemonState, workingDirectory: String? = null) =
        MavenDaemonProcess(pid, 1_048_576, workingDirectory, state)

    @Test
    fun `maven stop stops idle daemons and keeps busy ones`() {
        val daemons = FakeMavenDaemonSource(
            listOf(mavenDaemon(20, idleSinceTenMinutes), mavenDaemon(21, idleSinceTenMinutes), mavenDaemon(22, DaemonState.Busy)),
        )
        val executor = repositoryExecutor()

        val exitCode = cli(executor, mavenDaemons = daemons).run(listOf("maven", "stop"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("stopped 20  Maven\nstopped 21  Maven\nkept 22  Maven  (busy)\n", out.toString())
        assertTrue(executor.ran("kill", "20"))
        assertFalse(executor.ran("kill", "22"))
    }

    @Test
    fun `maven stop of a busy daemon keeps it and exits with 0`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(4242, DaemonState.Busy)))

        val exitCode = cli(repositoryExecutor(), mavenDaemons = daemons).run(listOf("maven", "stop", "4242"))

        assertEquals(0, exitCode)
        assertEquals("kept 4242  Maven  (busy)\n", out.toString())
    }

    @Test
    fun `maven stop of a process that isn't a maven daemon exits with 1`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("maven", "stop", "99999"))

        assertEquals(1, exitCode)
        assertEquals("shogun: 99999 isn't a Maven daemon\n", err.toString())
    }

    @Test
    fun `maven stop json lists the stopped and kept daemons`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes), mavenDaemon(22, DaemonState.Unknown)))

        val exitCode = cli(repositoryExecutor(), mavenDaemons = daemons).run(listOf("maven", "stop", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("stopped", "kept", "notDaemons", "failures"), json.keys)
        assertEquals(listOf(JsonPrimitive(20)), json.getValue("stopped").jsonArray.toList())
        val kept = json.getValue("kept").jsonArray.single().jsonObject
        assertEquals(setOf("pid", "reason"), kept.keys)
        assertEquals("state-unknown", (kept.getValue("reason") as JsonPrimitive).content)
    }

    @Test
    fun `maven stop json lists the daemons that failed to stop, and plain stop says when none run`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes)))
        val refusing = repositoryExecutor { command, _ -> if (command.first() == "kill") Executor.fail(command, "Operation not permitted") else null }

        val exitCode = cli(refusing, mavenDaemons = daemons).run(listOf("maven", "stop", "--json"))
        val failure = jsonOut().getValue("failures").jsonArray.single().jsonObject
        out.clear()
        cli(repositoryExecutor()).run(listOf("maven", "stop"))

        assertEquals(1, exitCode)
        assertEquals("20", failure.getValue("pid").toString())
        assertEquals("Operation not permitted", (failure.getValue("message") as JsonPrimitive).content)
        assertEquals("No Maven daemons running.\n", out.toString())
    }

    @Test
    fun `maven names daemons of other projects and daemons whose folder is unknown`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, DaemonState.Busy, workingDirectory = "/home/dev/other"), mavenDaemon(21, DaemonState.Busy)))
        val fileManager = FakeFileManager(existing = listOf(base, "/home/dev/other"))

        cli(repositoryExecutor(), fileManager = fileManager, mavenDaemons = daemons).run(listOf("maven"))
        val text = out.toString()
        out.clear()
        cli(repositoryExecutor(), fileManager = fileManager, mavenDaemons = daemons).run(listOf("maven", "--json"))

        assertTrue(text.contains("21  memory=1.0 MB  state=busy  worktree=unknown"), text)
        val worktrees = jsonOut().getValue("daemons").jsonArray.map { it.jsonObject.getValue("worktree") }
        assertEquals(listOf<kotlinx.serialization.json.JsonElement>(JsonPrimitive("other-project"), JsonNull), worktrees)
    }

    @Test
    fun `maven json includes the state of each daemon`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes, workingDirectory = "$merged/service")))

        cli(repositoryExecutor(), mavenDaemons = daemons).run(listOf("maven", "--json"))

        val daemon = jsonOut().getValue("daemons").jsonArray.single().jsonObject
        assertEquals("idle", (daemon.getValue("state") as JsonPrimitive).content)
        assertEquals("2026-10-16T10:50:00Z", (daemon.getValue("idleSince") as JsonPrimitive).content)
    }

    @Test
    fun `clean stops the idle maven daemons of removed worktrees`() {
        val daemons = FakeMavenDaemonSource(
            listOf(mavenDaemon(20, idleSinceTenMinutes, workingDirectory = "$merged/service"), mavenDaemon(21, idleSinceTenMinutes, workingDirectory = base)),
        )
        val executor = repositoryExecutor()

        val exitCode = cli(executor, mavenDaemons = daemons).run(listOf("clean", "--yes", "--stop-maven-daemons"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("removed $merged\n"), out.toString())
        assertTrue(out.contains("stopped 20  Maven\n"), out.toString())
        assertTrue(executor.ran("kill", "20"))
        assertFalse(executor.ran("kill", "21"))
    }

    @Test
    fun `clean without the maven option stops no maven daemon`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes, workingDirectory = "$merged/service")))
        val executor = repositoryExecutor()

        cli(executor, mavenDaemons = daemons).run(listOf("clean", "--yes"))

        assertFalse(executor.calls.any { it.first.first() == "kill" })
        assertEquals(0, daemons.listings)
    }

    @Test
    fun `clean with the maven option but without yes lists the maven daemons it would stop`() {
        val daemons = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes, workingDirectory = "$merged/service")))
        val executor = repositoryExecutor()

        val exitCode = cli(executor, mavenDaemons = daemons).run(listOf("clean", "--stop-maven-daemons"))

        assertEquals(0, exitCode)
        assertEquals(
            "would remove $merged\nwould stop Maven daemon 20\nRun 'shogun clean --stop-maven-daemons --yes' to remove the worktree.\n",
            out.toString(),
        )
        assertFalse(executor.calls.any { it.first.first() == "kill" })
    }

    private val composeDeclared = declaring(RepositoryProviders(dockerCompose = DockerComposeProvider()))

    private fun composeProject(name: String, file: String) = ComposeProject(name, "running(1)", listOf(file))

    @Test
    fun `compose lists the projects of the worktrees with their status`() {
        val projects = FakeComposeProjectSource(
            listOf(composeProject("main-repo-task-1", "$merged/compose.yaml"), composeProject("main-repo-task-9", "$worktreesRoot/TASK-9/compose.yaml")),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("compose"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            "main-repo-task-1  status=running(1)  worktree=$merged\nmain-repo-task-9  status=running(1)  worktree=removed\n",
            out.toString(),
        )
    }

    @Test
    fun `compose down takes down the projects of removed worktrees keeping volumes`() {
        val projects = FakeComposeProjectSource(
            listOf(composeProject("main-repo-task-1", "$merged/compose.yaml"), composeProject("main-repo-task-9", "$worktreesRoot/TASK-9/compose.yaml")),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("compose", "down"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("main-repo-task-9" to false), projects.downs)
        assertEquals("took down main-repo-task-9 (volumes kept)\n", out.toString())
    }

    @Test
    fun `compose down --volumes removes the volumes too`() {
        val projects = FakeComposeProjectSource(listOf(composeProject("main-repo-task-9", "$worktreesRoot/TASK-9/compose.yaml")))

        cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("compose", "down", "--volumes"))

        assertEquals(listOf("main-repo-task-9" to true), projects.downs)
    }

    @Test
    fun `compose down of a given worktree takes down its project`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects)
            .run(listOf("compose", "down", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("main-repo-task-1" to false), projects.downs)
    }

    @Test
    fun `compose down of a worktree that doesn't exist fails with 1`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects)
            .run(listOf("compose", "down", "TASK-404"))

        assertEquals(1, exitCode)
        assertTrue(projects.downs.isEmpty())
    }

    @Test
    fun `compose without the provider declared fails with 1 and never runs docker`() {
        val projects = FakeComposeProjectSource()

        val listed = cli(repositoryExecutor(), composeProjects = projects).run(listOf("compose"))
        val down = cli(repositoryExecutor(), composeProjects = projects).run(listOf("compose", "down"))

        assertEquals(1, listed)
        assertEquals(1, down)
        assertTrue(err.contains("docker-compose"), err.toString())
        assertTrue(projects.listings.isEmpty() && projects.downs.isEmpty())
    }

    @Test
    fun `compose --json lists the projects with their owner and the leftovers`() {
        val projects = FakeComposeProjectSource(
            listOf(composeProject("main-repo-task-1", "$merged/compose.yaml"), composeProject("main-repo-task-9", "$worktreesRoot/TASK-9/compose.yaml")),
            resources = listOf(leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = out.toString()
        assertTrue(json.contains("{\"name\":\"main-repo-task-1\",\"status\":\"running(1)\",\"worktree\":\"$merged\"}"), json)
        assertTrue(json.contains("\"worktree\":\"removed\""), json)
        assertTrue(json.contains("\"leftovers\":[{\"kind\":\"volume\",\"name\":\"main-repo-task-9_db-data\""), json)
    }

    @Test
    fun `compose down --json reports what was taken down, what failed, or that nothing was`() {
        val projects = FakeComposeProjectSource(
            listOf(composeProject("main-repo-task-9", "$worktreesRoot/TASK-9/compose.yaml"), composeProject("main-repo-task-8", "$worktreesRoot/TASK-8/compose.yaml")),
            failingDowns = mapOf("main-repo-task-8" to "still in use"),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("compose", "down", "--json"))
        val taken = out.toString()
        out.clear()
        val nothing = cli(repositoryExecutor(), provisioning = composeDeclared).run(listOf("compose", "down", "--json"))

        assertEquals(1, exitCode)
        assertTrue(taken.contains("\"takenDown\":[\"main-repo-task-9\"]"), taken)
        assertTrue(taken.contains("{\"name\":\"main-repo-task-8\",\"message\":\"still in use\"}"), taken)
        assertEquals(0, nothing)
        assertEquals("{\"takenDown\":[],\"failures\":[]}\n", out.toString())
    }

    @Test
    fun `compose prune --json without --yes plans and plain prune with nothing says so`() {
        val volume = leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")
        val projects = FakeComposeProjectSource(resources = listOf(volume))

        val planned = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "prune", "--json"))
        val plan = out.toString()
        out.clear()
        val nothing = cli(repositoryExecutor(), provisioning = composeDeclared).run(listOf("compose", "prune"))

        assertEquals(0, planned)
        assertTrue(plan.startsWith("{\"dryRun\":true,\"removed\":[],\"kept\":[{\"kind\":\"volume\""), plan)
        assertTrue(projects.removals.isEmpty())
        assertEquals(0, nothing)
        assertEquals("Nothing to remove.\n", out.toString())
    }

    private fun cleanableExecutor() = repositoryExecutor()

    private fun environmentExecutor() = repositoryExecutor { command, directory ->
        if (command.contains("--path-format=absolute") && directory != null) {
            val admin = if (directory == base) "$base/.git" else "$base/.git/worktrees/${directory.substringAfterLast('/')}"
            Executor.ok(command, "$admin\n$base/.git\n")
        } else {
            null
        }
    }

    private val removedRegistry = FakeComposeProjectRegistry(mapOf(base to listOf(ComposeRegistryEntry("main-repo-task-9", "$worktreesRoot/TASK-9"))))

    private fun leftover(kind: ComposeResourceKind, name: String) = ComposeResource(kind, name, name, "main-repo-task-9")

    @Test
    fun `compose up starts the current worktree's services with its environment`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects, workingDirectory = merged)
            .run(listOf("compose", "up"))

        assertEquals(0, exitCode, err.toString())
        val run = projects.runs.single()
        assertEquals(merged, run.workingDirectory)
        assertEquals("main-repo-task-1", run.environment["COMPOSE_PROJECT_NAME"])
        assertEquals(ComposeAction.Up(), run.action)
        assertTrue(out.contains("started Compose project main-repo-task-1 for $merged"), out.toString())
        assertTrue(err.contains("Container main-repo-task-1-api Started"), err.toString())
    }

    @Test
    fun `compose up of a given worktree passes --build and the arguments after --`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects)
            .run(listOf("compose", "up", "TASK-1", "--build", "--", "api", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(ComposeAction.Up(build = true, extraArguments = listOf("api", "--json")), projects.runs.single().action)
    }

    @Test
    fun `compose build builds with the worktree's environment`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects, workingDirectory = merged)
            .run(listOf("compose", "build"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(ComposeAction.Build(), projects.runs.single().action)
        assertTrue(out.contains("built Compose project main-repo-task-1"), out.toString())
    }

    @Test
    fun `compose up of an unknown worktree fails with 1 without running docker`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("compose", "up", "TASK-404"))

        assertEquals(1, exitCode)
        assertTrue(projects.runs.isEmpty())
    }

    @Test
    fun `a failing compose up prints the reason and exits with 1`() {
        val projects = FakeComposeProjectSource(failingRun = "port is already allocated")

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects, workingDirectory = merged)
            .run(listOf("compose", "up"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("port is already allocated"), err.toString())
    }

    @Test
    fun `compose up --json prints one object and sends compose output to standard error`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects, workingDirectory = merged)
            .run(listOf("compose", "up", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("{\"worktree\":\"$merged\",\"project\":\"main-repo-task-1\",\"succeeded\":true}\n", out.toString())
        assertTrue(err.contains("Started"), err.toString())
    }

    @Test
    fun `compose lists the leftovers of removed worktrees`() {
        val projects = FakeComposeProjectSource(resources = listOf(leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")))

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("leftover volume main-repo-task-9_db-data  project=main-repo-task-9"), out.toString())
        assertTrue(out.contains("shogun compose prune --volumes"), out.toString())
    }

    @Test
    fun `compose prune without --yes lists what it would remove and removes nothing`() {
        val volume = leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")
        val image = leftover(ComposeResourceKind.IMAGE, "main-repo-task-9-api")
        val projects = FakeComposeProjectSource(resources = listOf(volume, image))

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "prune"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(projects.removals.isEmpty())
        assertTrue(out.contains("would remove image main-repo-task-9-api"), out.toString())
        assertTrue(out.contains("would keep volume main-repo-task-9_db-data"), out.toString())
    }

    @Test
    fun `compose prune --yes removes networks and images and keeps volumes`() {
        val volume = leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")
        val network = leftover(ComposeResourceKind.NETWORK, "main-repo-task-9_default")
        val projects = FakeComposeProjectSource(resources = listOf(volume, network))

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "prune", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(network), projects.removals)
        assertEquals("removed network main-repo-task-9_default\nkept volume main-repo-task-9_db-data\n", out.toString())
    }

    @Test
    fun `compose prune --yes --volumes removes the volumes too`() {
        val volume = leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")
        val projects = FakeComposeProjectSource(resources = listOf(volume))

        cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "prune", "--yes", "--volumes"))

        assertEquals(listOf(volume), projects.removals)
    }

    @Test
    fun `compose prune with nothing left says so`() {
        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared).run(listOf("compose", "prune", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("Nothing to remove.\n", out.toString())
    }

    @Test
    fun `compose prune --yes --json lists removed resources and failures`() {
        val image = leftover(ComposeResourceKind.IMAGE, "main-repo-task-9-api")
        val network = leftover(ComposeResourceKind.NETWORK, "main-repo-task-9_default")
        val projects = FakeComposeProjectSource(resources = listOf(image, network), failingRemovals = mapOf(image.id to "in use"))

        val exitCode = cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry)
            .run(listOf("compose", "prune", "--yes", "--json"))

        assertEquals(1, exitCode)
        val json = out.toString()
        assertTrue(json.contains("\"removed\":[{\"kind\":\"network\",\"name\":\"main-repo-task-9_default\",\"project\":\"main-repo-task-9\"}]"), json)
        assertTrue(json.contains("\"message\":\"in use\""), json)
    }

    @Test
    fun `clean --yes --down-compose-projects removes built images and keeps volumes unless asked`() {
        val image = ComposeResource(ComposeResourceKind.IMAGE, "sha256:aa", "main-repo-task-1-api", "main-repo-task-1")
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "main-repo-task-1_db", "main-repo-task-1_db", "main-repo-task-1")
        val kept = FakeComposeProjectSource(resources = listOf(image, volume))
        val removed = FakeComposeProjectSource(resources = listOf(image, volume))

        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = kept).run(listOf("clean", "--yes", "--down-compose-projects"))
        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = removed)
            .run(listOf("clean", "--yes", "--down-compose-projects", "--compose-volumes"))

        assertEquals(listOf(image), kept.removals)
        assertEquals(listOf(image, volume), removed.removals)
        assertTrue(out.contains("removed image main-repo-task-1-api"), out.toString())
        assertTrue(out.contains("kept volume main-repo-task-1_db"), out.toString())
    }

    @Test
    fun `clean --compose-volumes without --down-compose-projects is a usage error`() {
        val projects = FakeComposeProjectSource()

        val exitCode = cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("clean", "--yes", "--compose-volumes"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("--compose-volumes needs --down-compose-projects"), err.toString())
        assertTrue(projects.removals.isEmpty())
    }

    @Test
    fun `clean --yes --down-compose-projects takes down the projects of the removed worktrees`() {
        val projects = FakeComposeProjectSource(listOf(composeProject("main-repo-task-1", "$merged/compose.yaml")))

        val exitCode = cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = projects)
            .run(listOf("clean", "--yes", "--down-compose-projects"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("main-repo-task-1" to false), projects.downs)
        assertTrue(out.contains("took down Compose project main-repo-task-1"), out.toString())
    }

    @Test
    fun `clean --yes without the option takes down no project`() {
        val projects = FakeComposeProjectSource(listOf(composeProject("main-repo-task-1", "$merged/compose.yaml")))

        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("clean", "--yes"))

        assertTrue(projects.downs.isEmpty())
        assertTrue(projects.listings.isEmpty())
    }

    @Test
    fun `clean --down-compose-projects without --yes only lists what would be taken down`() {
        val projects = FakeComposeProjectSource(listOf(composeProject("main-repo-task-1", "$merged/compose.yaml")))

        val exitCode = cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = projects)
            .run(listOf("clean", "--down-compose-projects"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(projects.downs.isEmpty())
        assertTrue(out.contains("would take down Compose project main-repo-task-1"), out.toString())
    }

    @Test
    fun `gradle lists daemons with their state, worktree and total memory`() {
        val daemons = FakeGradleDaemonSource(
            listOf(
                gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged, memoryBytes = 1_073_741_824),
                gradleDaemon(11, DaemonState.Busy, lastBuildDirectory = "/home/dev/projects/gone", memoryBytes = 1_073_741_824),
                kotlinDaemon(12, memoryBytes = 536_870_912),
            ),
        )
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager, daemons = daemons).run(listOf("gradle"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            10  gradle 9.6.1  memory=1.0 GB  state=idle  idle-for=10m  worktree=$merged
            11  gradle 9.6.1  memory=1.0 GB  state=busy  worktree=removed
            12  kotlin  memory=512.0 MB
            total  memory=2.5 GB  daemons=3

            """.trimIndent(),
            out.toString(),
        )
    }

    private val apps = "/home/dev/projects/worktrees/apps/task-123"

    private fun heldDaemons(client: GradleClient?) = FakeGradleDaemonSource(
        listOf(
            gradleDaemon(10, DaemonState.Busy, lastBuildDirectory = merged, memoryBytes = 1_073_741_824)
                .copy(holder = HoldingBuild(merged, Instant.parse("2026-10-16T08:46:00Z"), client)),
            gradleDaemon(11, idleSinceTenMinutes, lastBuildDirectory = merged, memoryBytes = 1_073_741_824),
        ),
    )

    private val heldSessions = FakeAgentSessionStore(
        mapOf(apps to listOf(AgentSessionRecord("963d9441", "claude", AgentState.WORKING, 0, pid = 700))),
    )

    private val appsProject = Project("apps", "apps", ProjectConfig("/home/dev/projects/apps", "/home/dev/projects/worktrees/apps", emptyList()))

    private fun appsExecutor() = repositoryExecutor { command, directory ->
        if (command.take(3) == listOf("git", "worktree", "list") && directory == appsProject.config.baseRepositoryPath) {
            Executor.ok(command, "worktree ${appsProject.config.baseRepositoryPath}\nHEAD abc\nbranch refs/heads/develop\n\nworktree $apps\nHEAD def\nbranch refs/heads/feature/TASK-123\n\n")
        } else {
            null
        }
    }

    @Test
    fun `gradle names the build holding a busy daemon and the session that started it`() {
        val daemons = heldDaemons(GradleClient(81234, listOf("benchRun"), listOf(81200, 700, 500)))
        val fileManager = FakeFileManager(existing = listOf(base, merged, appsProject.config.baseRepositoryPath))

        val exitCode = cli(appsExecutor(), projects = listOf(project, appsProject), fileManager = fileManager, daemons = daemons, sessionStore = heldSessions)
            .run(listOf("gradle"))

        assertEquals(0, exitCode, err.toString())
        val lines = out.lines()
        assertTrue(lines[0].startsWith("10  gradle 9.6.1  memory=1.0 GB  state=busy"), out.toString())
        assertEquals("  held by pid 81234 (benchRun) in $merged for 2h14m, session 963d9441 of $apps", lines[1])
        assertTrue(lines[2].startsWith("11  gradle 9.6.1"), out.toString())
    }

    @Test
    fun `gradle shows the holding build without client when it can't be traced`() {
        val exitCode = cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base, merged)), daemons = heldDaemons(null)).run(listOf("gradle"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("  held by a build in $merged for 2h14m", out.lines()[1])
    }

    @Test
    fun `gradle shows a traced client without tasks, start or session by its pid`() {
        val daemons = FakeGradleDaemonSource(
            listOf(
                gradleDaemon(10, DaemonState.Busy, lastBuildDirectory = merged)
                    .copy(holder = HoldingBuild(merged, null, GradleClient(81234, emptyList(), listOf(700)))),
            ),
        )

        val exitCode = cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base, merged)), daemons = daemons).run(listOf("gradle"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("  held by pid 81234 in $merged", out.lines()[1])
    }

    @Test
    fun `gradle without daemons says so`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("gradle"))

        assertEquals(0, exitCode)
        assertEquals("No Gradle or Kotlin daemons running.\n", out.toString())
    }

    @Test
    fun `gradle works outside a repository without a worktree column`() {
        val executor = Executor { command, _ ->
            if (command.containsAll(listOf("rev-parse", "--git-common-dir"))) Executor.fail(command, "not a git repository") else null
        }
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, DaemonState.Busy, lastBuildDirectory = merged)))

        val exitCode = cli(executor, daemons = daemons, workingDirectory = "/tmp").run(listOf("gradle"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.startsWith("10  gradle 9.6.1  memory=953.7 MB  state=busy\n"), out.toString())
    }

    @Test
    fun `gradle prints the build cache notice for a gradle repository without it`() {
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(gradle = GradleProvider()))),
        )

        cli(repositoryExecutor(), provisioning = provisioning).run(listOf("gradle"))

        assertTrue(out.endsWith(ShogunCli.BUILD_CACHE_NOTICE + "\n"), out.toString())
    }

    @Test
    fun `gradle omits the notice when the cache is on or the provider isn't declared`() {
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(gradle = GradleProvider()))),
        )
        val cached = FakeFileManager(
            existing = listOf(base),
            properties = mapOf("$base/gradle.properties" to mapOf("org.gradle.caching" to "true")),
        )

        cli(repositoryExecutor(), provisioning = provisioning, fileManager = cached).run(listOf("gradle"))
        cli(repositoryExecutor()).run(listOf("gradle"))

        assertFalse(out.contains(ShogunCli.BUILD_CACHE_NOTICE), out.toString())
    }

    @Test
    fun `gradle stop stops idle daemons and keeps busy ones`() {
        val daemons = FakeGradleDaemonSource(
            listOf(
                gradleDaemon(10, idleSinceTenMinutes),
                gradleDaemon(11, idleSinceTenMinutes),
                gradleDaemon(12, DaemonState.Busy),
            ),
        )
        val executor = repositoryExecutor()

        val exitCode = cli(executor, daemons = daemons).run(listOf("gradle", "stop"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("stopped 10  gradle 9.6.1\nstopped 11  gradle 9.6.1\nkept 12  gradle  (busy)\n", out.toString())
        assertTrue(executor.ran("kill", "10"))
        assertFalse(executor.ran("kill", "12"))
    }

    @Test
    fun `gradle stop of a busy daemon keeps it and exits with 0`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(4242, DaemonState.Busy)))

        val exitCode = cli(repositoryExecutor(), daemons = daemons).run(listOf("gradle", "stop", "4242"))

        assertEquals(0, exitCode)
        assertEquals("kept 4242  gradle  (busy)\n", out.toString())
    }

    @Test
    fun `gradle stop json lists failures and kotlin daemons kept while a build runs, and plain stop says when none run`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes), gradleDaemon(12, DaemonState.Busy), kotlinDaemon(30)))
        val refusing = repositoryExecutor { command, _ -> if (command.first() == "kill") Executor.fail(command, "Operation not permitted") else null }

        val exitCode = cli(refusing, daemons = daemons).run(listOf("gradle", "stop", "--json"))
        val json = jsonOut()
        out.clear()
        cli(repositoryExecutor()).run(listOf("gradle", "stop"))

        assertEquals(1, exitCode)
        assertEquals("10", json.getValue("failures").jsonArray.single().jsonObject.getValue("pid").toString())
        assertTrue(json.getValue("kept").jsonArray.any { (it.jsonObject.getValue("reason") as JsonPrimitive).content == "build-running" }, json.toString())
        assertEquals("No Gradle or Kotlin daemons running.\n", out.toString())
    }

    @Test
    fun `gradle stop names why it kept a daemon and a kill that can't start fails the command`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(12, DaemonState.Busy), gradleDaemon(13, DaemonState.Unknown), kotlinDaemon(30)))
        val unstartable = repositoryExecutor { command, _ ->
            if (command.first() == "kill") throw app.luxion.shogunai.domain.executor.CommandExecutionException(command, java.io.IOException("kill not found")) else null
        }

        cli(repositoryExecutor(), daemons = daemons).run(listOf("gradle", "stop"))
        val kept = out.toString()
        val exitCode = cli(unstartable, daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes)))).run(listOf("gradle", "stop"))

        assertTrue(kept.contains("kept 13  gradle  (state unknown)"), kept)
        assertTrue(kept.contains("kept 30  kotlin  (a Gradle build is running)"), kept)
        assertEquals(1, exitCode)
        assertTrue(err.contains("shogun: Could not start the command: kill 10"), err.toString())
    }

    @Test
    fun `idle times are shown in minutes, hours or days`() {
        assertEquals("5m", ShogunCli.formatDuration(Duration.ofMinutes(5)))
        assertEquals("2h05m", ShogunCli.formatDuration(Duration.ofMinutes(125)))
        assertEquals("3d", ShogunCli.formatDuration(Duration.ofDays(3).plusHours(4)))
    }

    @Test
    fun `gradle stop of a process that isn't a daemon exits with 1`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("gradle", "stop", "99999"))

        assertEquals(1, exitCode)
        assertEquals("shogun: 99999 isn't a Gradle or Kotlin daemon\n", err.toString())
    }

    @Test
    fun `clean stops the idle daemons of removed worktrees`() {
        val daemons = FakeGradleDaemonSource(
            listOf(gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged), gradleDaemon(11, idleSinceTenMinutes, lastBuildDirectory = base)),
        )
        val executor = repositoryExecutor()

        val exitCode = cli(executor, daemons = daemons).run(listOf("clean", "--yes", "--stop-gradle-daemons"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("removed $merged\n"), out.toString())
        assertTrue(out.contains("stopped 10  gradle 9.6.1\n"), out.toString())
        assertTrue(executor.ran("kill", "10"))
        assertFalse(executor.ran("kill", "11"))
    }

    @Test
    fun `clean without the option stops no daemon`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged)))
        val executor = repositoryExecutor()

        cli(executor, daemons = daemons).run(listOf("clean", "--yes"))

        assertFalse(executor.calls.any { it.first.first() == "kill" })
        assertEquals(0, daemons.listings)
    }

    @Test
    fun `clean with the option but without yes lists the daemons it would stop`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged)))
        val executor = repositoryExecutor()

        val exitCode = cli(executor, daemons = daemons).run(listOf("clean", "--stop-gradle-daemons"))

        assertEquals(0, exitCode)
        assertEquals(
            "would remove $merged\nwould stop Gradle daemon 10\nRun 'shogun clean --stop-gradle-daemons --yes' to remove the worktree.\n",
            out.toString(),
        )
        assertFalse(executor.calls.any { it.first.first() == "kill" })
    }

    @Test
    fun `new prints only the worktree path and uses the project's folder`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--fix"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(executor.ran("git", "worktree", "add", "--no-track", "$worktreesRoot/TASK-123", "-b", "fix/TASK-123", "abc123"))
    }

    @Test
    fun `new from a linked worktree starts at that worktree's HEAD`() {
        val executor = repositoryExecutor { command, directory ->
            if (command == listOf("git", "rev-parse", "--verify", "--quiet", "HEAD^{commit}") && directory == merged) {
                Executor.ok(command, "epic1234\n")
            } else {
                null
            }
        }

        val exitCode = cli(executor, workingDirectory = merged).run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.ran("git", "worktree", "add", "--no-track", "$worktreesRoot/TASK-123", "-b", "feature/TASK-123", "epic1234"))
    }

    @Test
    fun `new with from starts at the ref`() {
        val executor = repositoryExecutor { command, _ ->
            if (command == listOf("git", "rev-parse", "--verify", "--quiet", "epic/redesign^{commit}")) {
                Executor.ok(command, "epic1234\n")
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--from", "epic/redesign"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.ran("git", "worktree", "add", "--no-track", "$worktreesRoot/TASK-123", "-b", "feature/TASK-123", "epic1234"))
    }

    @Test
    fun `new reports the commit the branch starts from on standard error`() {
        val executor = repositoryExecutor { command, _ ->
            when (command) {
                listOf("git", "rev-parse", "--verify", "--quiet", "origin/develop^{commit}") -> Executor.ok(command, "a41d2651\n")
                listOf("git", "log", "-1", "--format=%h %s", "a41d2651") -> Executor.ok(command, "a41d265 Merge pull request #12\n")
                else -> null
            }
        }

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--from", "origin/develop"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(err.contains("branched from origin/develop at a41d265 Merge pull request #12"), err.toString())
    }

    @Test
    fun `new without from reports the current HEAD's commit`() {
        val executor = repositoryExecutor { command, _ ->
            if (command == listOf("git", "log", "-1", "--format=%h %s", "abc123")) Executor.ok(command, "abc123 Add login\n") else null
        }

        assertEquals(0, cli(executor).run(listOf("new", "TASK-123")), err.toString())

        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(err.contains("branched at abc123 Add login"), err.toString())
        assertFalse(err.contains("branched from"), err.toString())
    }

    private fun symbolicRefs(vararg refs: Pair<String, String>) = repositoryExecutor { command, _ ->
        if ("--symbolic-full-name" in command) {
            refs.toMap()[command.last()]?.let { Executor.ok(command, "$it\n") } ?: Executor.ok(command, "\n")
        } else if (command.take(2) == listOf("git", "rev-parse") && command.last().endsWith("^{commit}")) {
            Executor.ok(command, "abc123\n")
        } else {
            null
        }
    }

    private fun Executor.recordedBase(branch: String): String? =
        calls.map { it.first }.firstOrNull { it.take(3) == listOf("git", "config", "branch.$branch.gh-merge-base") }?.getOrNull(3)

    @Test
    fun `new records the current worktree's branch as the base`() {
        val executor = symbolicRefs("HEAD" to "refs/heads/main")

        assertEquals(0, cli(executor).run(listOf("new", "TASK-123")), err.toString())

        assertEquals("main", executor.recordedBase("feature/TASK-123"))
        assertTrue(executor.calls.any { "--symbolic-full-name" in it.first && it.second == base })
    }

    @Test
    fun `new with from records that branch as the base`() {
        val executor = symbolicRefs("epic/redesign" to "refs/heads/epic/redesign")

        assertEquals(0, cli(executor).run(listOf("new", "TASK-123", "--from", "epic/redesign")), err.toString())

        assertEquals("epic/redesign", executor.recordedBase("feature/TASK-123"))
    }

    @Test
    fun `new with a remote from records the branch without its remote`() {
        val executor = symbolicRefs("origin/develop" to "refs/remotes/origin/develop")

        assertEquals(0, cli(executor).run(listOf("new", "TASK-123", "--from", "origin/develop")), err.toString())

        assertEquals("develop", executor.recordedBase("feature/TASK-123"))
    }

    @Test
    fun `new from a tag records no base`() {
        val executor = symbolicRefs("v1.2.0" to "refs/tags/v1.2.0")

        assertEquals(0, cli(executor).run(listOf("new", "TASK-123", "--from", "v1.2.0")), err.toString())

        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "config") && it.first.size == 4 })
    }

    @Test
    fun `new with an existing branch records no base`() {
        val executor = symbolicRefs("HEAD" to "refs/heads/main")

        assertEquals(0, cli(executor).run(listOf("new", "--branch", "hotfix/login")), err.toString())

        assertEquals(null, executor.recordedBase("hotfix/login"))
    }

    @Test
    fun `new prints each unavailable local file with its fix and creates nothing`() {
        val executor = repositoryExecutor()
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties"))
        fileManager.unavailable["$base/local.properties"] = UnavailableReason.Unreadable("Operation not permitted")

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("new", "TASK-123"))

        assertEquals(1, exitCode)
        assertEquals(
            "shogun: These local files can't be copied or linked from $base, so nothing was changed:\n" +
                "  local.properties: $base/local.properties can't be read (Operation not permitted). " +
                "Make it readable for your user, or remove it from the project's local files\n",
            err.toString(),
        )
        assertFalse(executor.calls.any { "add" in it.first })
    }

    @Test
    fun `new with an unknown from creates nothing and exits with 1`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--from", "missing-branch"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("missing-branch"))
        assertFalse(executor.calls.any { "add" in it.first })
    }

    @Test
    fun `new with a remote only branch creates a tracking branch`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "show-ref") && command.last() != "refs/remotes/origin/feature/TASK-9") {
                Executor.fail(command)
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("new", "--branch", "feature/TASK-9"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-9\n", out.toString())
        assertTrue(
            executor.ran(
                "git", "worktree", "add", "--track", "-b", "feature/TASK-9", "$worktreesRoot/TASK-9", "origin/feature/TASK-9",
            ),
        )
    }

    @Test
    fun `new with a branch that exists nowhere creates nothing and exits with 1`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "show-ref")) Executor.fail(command) else null
        }

        val exitCode = cli(executor).run(listOf("new", "--branch", "feature/missing"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("Branch not found: feature/missing"), err.toString())
        assertFalse(executor.calls.any { "add" in it.first })
    }

    @Test
    fun `new with fetch fetches origin before resolving the start point`() {
        val executor = repositoryExecutor { command, _ ->
            if (command == listOf("git", "rev-parse", "--verify", "--quiet", "origin/develop^{commit}")) {
                Executor.ok(command, "fetched1\n")
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--from", "origin/develop", "--fetch"))

        assertEquals(0, exitCode, err.toString())
        val commands = executor.calls.map { it.first }
        val fetch = commands.indexOf(listOf("git", "fetch", "--prune", "origin"))
        val resolve = commands.indexOf(listOf("git", "rev-parse", "--verify", "--quiet", "origin/develop^{commit}"))
        assertTrue(fetch in 0 until resolve, commands.toString())
        assertTrue(executor.ran("git", "worktree", "add", "--no-track", "$worktreesRoot/TASK-123", "-b", "feature/TASK-123", "fetched1"))
    }

    @Test
    fun `new with fetch that fails creates nothing and exits with 1`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "fetch")) Executor.fail(command, stderr = "Could not resolve host", exitCode = 128) else null
        }

        val exitCode = cli(executor).run(listOf("new", "TASK-123", "--fetch"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("Could not resolve host"), err.toString())
        assertFalse(executor.calls.any { "add" in it.first })
        assertEquals("", out.toString())
    }

    @Test
    fun `new from an existing branch`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "branch", "--list")) Executor.ok(command, "  hotfix/login\n") else null
        }

        val exitCode = cli(executor).run(listOf("new", "--branch", "hotfix/login"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/hotfix-login\n", out.toString())
        assertFalse(err.contains("branched"), err.toString())
        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "log") })
    }

    @Test
    fun `new without a project needs a worktrees root`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor, projects = emptyList()).run(listOf("new", "TASK-123"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("--worktrees-root"))
        assertFalse(executor.calls.any { "add" in it.first })
    }

    @Test
    fun `a relative worktrees root is resolved against the current directory`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor, projects = emptyList()).run(listOf("new", "TASK-123", "--worktrees-root", "../wt"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("/home/dev/projects/wt/TASK-123\n", out.toString())
    }

    @Test
    fun `the project is found by canonical path`() {
        val aliased = project.copy(config = project.config.copy(baseRepositoryPath = "/link/main-repo"))
        val executor = repositoryExecutor()
        val canonical = { path: String -> if (path == "/link/main-repo") base else path }

        val fileManager = FakeFileManager(existing = listOf("/link/main-repo", "/link/main-repo/local.properties"))

        val exitCode = cli(executor, projects = listOf(aliased), fileManager = fileManager, canonicalPath = canonical)
            .run(listOf("new", "TASK-9"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-9\n", out.toString())
    }

    @Test
    fun `a failed creation reports the error and exits with 1`() {
        val executor = repositoryExecutor()
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$worktreesRoot/TASK-1"))

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("new", "TASK-1"))

        assertEquals(1, exitCode)
        assertTrue(err.startsWith("shogun: Worktree directory already exists"), err.toString())
        assertEquals("", out.toString())
    }

    @Test
    fun `new in a repository without commits asks for a first commit`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.last() == "HEAD^{commit}") Executor.fail(command, "", 1) else null
        }
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties"))

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("new", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: The repository has no commits yet; make a first commit and try again\n", err.toString())
    }

    @Test
    fun `new in a bare repository says it is not supported yet`() {
        val executor = Executor { command, _ ->
            if (command.contains("--git-common-dir")) Executor.ok(command, "$base.git\ntrue\n") else Executor.fail(command)
        }

        val exitCode = cli(executor).run(listOf("new", "TASK-1"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("bare repositories aren't supported yet"), err.toString())
    }

    @Test
    fun `new explains that the branch already exists and how to use it`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "add")) {
                Executor.fail(command, "fatal: a branch named 'feature/TASK-1' already exists", 128)
            } else {
                null
            }
        }
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties"))

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("new", "TASK-1"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("fatal: a branch named 'feature/TASK-1' already exists"), err.toString())
        assertTrue(err.contains("hint: The branch feature/TASK-1 already exists. Use another task id, or run 'shogun new --branch feature/TASK-1' to use it."), err.toString())
    }

    @Test
    fun `a corrupted projects file is reported in one line with exit code 1`() {
        val corrupted = object : ProjectRepository {
            override fun list(): List<Project> = throw WorktreeError.LocalFileUnreadable("/home/dev/.shogunai/projects.json", "unexpected token")
            override fun save(project: Project) = Unit
            override fun delete(id: String) = Unit
        }

        val exitCode = cli(repositoryExecutor(), projectRepository = corrupted).run(listOf("status"))

        assertEquals(1, exitCode)
        assertEquals("shogun: Can't read /home/dev/.shogunai/projects.json: unexpected token\n", err.toString())
    }

    @Test
    fun `an unexpected exception is reported in one line instead of a stack trace`() {
        val executor = repositoryExecutor { _, _ -> throw IllegalStateException("boom\n\tat somewhere") }

        val exitCode = cli(executor).run(listOf("status"))

        assertEquals(1, exitCode)
        assertEquals("shogun: boom\n", err.toString())
    }

    @Test
    fun `outside a repository every command fails with 1`() {
        val executor = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }

        val exitCode = cli(executor, workingDirectory = "/home/dev").run(listOf("status"))

        assertEquals(1, exitCode)
        assertEquals("shogun: No Git repository found at /home/dev\n", err.toString())
    }

    @Test
    fun `provision copies into the worktree containing the given path and lists the files`() {
        val executor = repositoryExecutor { command, _ ->
            if ("ls-files" in command) Executor.ok(command, ".env\u0000") else null
        }
        val provisioning = FakeRepositoryProvisioningSource(byRepository = mapOf(base to RepositoryProvisioning(copyPatterns = listOf(".env"))))

        val exitCode = cli(executor, provisioning = provisioning, workingDirectory = worktreesRoot).run(listOf("provision", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("local.properties\n.env\n", out.toString())
    }

    private val linkingProvisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(
            base to RepositoryProvisioning(
                copyPatterns = listOf(".env"),
                linkPatterns = listOf("token.txt"),
                postCreateCommands = listOf(listOf("npm", "install")),
            ),
        ),
    )

    private val installCommands = listOf(listOf("npm", "install"))

    private val approvedInstall get() = FakeRepositoryTrust(mapOf(base to RepositoryApprovalSubject(installCommands)))

    private fun linkingExecutor(hook: (List<String>) -> CommandResult? = { null }) = repositoryExecutor { command, _ ->
        when {
            "ls-files" in command && "token.txt" in command -> Executor.ok(command, "token.txt\u0000")
            "ls-files" in command -> Executor.ok(command, ".env\u0000")
            command.first() == "npm" -> hook(command)
            else -> null
        }
    }

    @Test
    fun `provision marks linked files and files copied instead of linking`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$base/token.txt"))

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("local.properties\n.env\ntoken.txt (linked)\n", out.toString())

        out.clear()
        fileManager.symbolicLinksSupported = false
        cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision"))
        assertTrue(out.contains("token.txt (copied: symbolic links aren't available)"), out.toString())
    }

    @Test
    fun `provision fails with exit code 1 when a post-creation command fails`() {
        val executor = linkingExecutor { Executor.fail(it, stderr = "ENOTFOUND", exitCode = 4) }

        val exitCode = cli(executor, provisioning = linkingProvisioning, workingDirectory = merged, trust = approvedInstall)
            .run(listOf("provision"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("npm install") && err.contains("exit code 4") && err.contains("ENOTFOUND"), err.toString())
    }

    @Test
    fun `new prints the kept path and the failure when a post-creation command fails`() {
        val executor = linkingExecutor { Executor.fail(it, stderr = "ENOTFOUND", exitCode = 4) }

        val exitCode = cli(executor, provisioning = linkingProvisioning, trust = approvedInstall).run(listOf("new", "TASK-123"))

        assertEquals(1, exitCode)
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(err.contains("npm install") && err.contains("exit code 4") && err.contains("ENOTFOUND"), err.toString())
    }

    @Test
    fun `provision check reports a stale copy and exits with 3 without changing anything`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$merged/local.properties", "$base/token.txt", "$merged/.env", "$merged/token.txt"))
        fileManager.contents["$base/.env"] = "KEY=1"
        fileManager.contents["$base/local.properties"] = "A=1"
        fileManager.contents["$merged/local.properties"] = "A=1"
        fileManager.contents["$merged/.env"] = "KEY=0"
        fileManager.symbolicLinks["$merged/token.txt"] = "$base/token.txt"

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision", "--check"))

        assertEquals(3, exitCode, err.toString())
        assertEquals(".env: differs\n", out.toString())
        assertTrue(fileManager.copied.isEmpty())
    }

    @Test
    fun `provision check names a copied file that should be a link, as text or JSON`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$merged/local.properties", "$base/token.txt", "$merged/.env", "$merged/token.txt"))
        fileManager.contents["$base/.env"] = "KEY=1"
        fileManager.contents["$base/local.properties"] = "A=1"
        fileManager.contents["$merged/local.properties"] = "A=1"
        fileManager.contents["$merged/.env"] = "KEY=1"

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision", "--check"))
        val text = out.toString()
        out.clear()
        cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged).run(listOf("provision", "--check", "--json"))

        assertEquals(3, exitCode, err.toString())
        assertEquals("token.txt: not linked\n", text)
        assertTrue(out.contains("\"not-linked\""), out.toString())
    }

    @Test
    fun `provision check of a folder that isn't a worktree fails`() {
        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning).run(listOf("provision", "--check", "$worktreesRoot/unknown"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("$worktreesRoot/unknown"), err.toString())
    }

    @Test
    fun `provision check prints nothing and exits with 0 when everything matches`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$merged/local.properties", "$base/token.txt", "$merged/.env", "$merged/token.txt"))
        fileManager.contents["$base/.env"] = "KEY=1"
        fileManager.contents["$base/local.properties"] = "A=1"
        fileManager.contents["$merged/local.properties"] = "A=1"
        fileManager.contents["$merged/.env"] = "KEY=1"
        fileManager.symbolicLinks["$merged/token.txt"] = "$base/token.txt"

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision", "--check"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("", out.toString())
    }

    @Test
    fun `provision check refuses the main worktree`() {
        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning).run(listOf("provision", "--check"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("is not a linked worktree"), err.toString())
    }

    @Test
    fun `provision refuses a directory that is not a linked worktree`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("provision"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("is not a linked worktree"), err.toString())
    }

    @Test
    fun `status prints one line per worktree`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            listOf(
                "$base  main  main  changes=0",
                "$merged  feature/TASK-1  origin=shogunai  changes=0  base-ahead=0 base-behind=3 of main  merged",
                "$dirty  worktree-spike  origin=claude-code  locked  changes=2  base-ahead=2 base-behind=0 of main",
            ),
            out.lines().filter { it.isNotEmpty() },
        )
    }

    @Test
    fun `doctor looks tools up on the host's PATH by default`() {
        cli(repositoryExecutor()).run(listOf("doctor"))

        assertTrue("--    Herdr not found" in out.lines(), out.toString())
    }

    @Test
    fun `status names a base repository folder that no longer exists`() {
        val exitCode = cli(repositoryExecutor(), fileManager = FakeFileManager()).run(listOf("status"))

        assertEquals(1, exitCode)
        assertEquals("shogun: Base repository doesn't exist: $base\n", err.toString())
    }

    private class ConcurrencyRecordingExecutor(private val delegate: ScriptedShellCommandExecutor) : ScriptedShellCommandExecutor() {
        private var inFlight = 0
        var maxInFlight = 0

        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            if ("status" !in command) return delegate.respond(command, workingDirectory)
            inFlight++
            maxInFlight = maxOf(maxInFlight, inFlight)
            delay(10)
            inFlight--
            return delegate.respond(command, workingDirectory)
        }
    }

    @Test
    fun `status reads the worktrees concurrently and prints them in listing order`() {
        val executor = ConcurrencyRecordingExecutor(repositoryExecutor())

        val exitCode = cli(executor).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.maxInFlight > 1, "max in flight: ${executor.maxInFlight}")
        assertEquals(listOf(base, merged, dirty), out.lines().filter { it.isNotEmpty() }.map { it.substringBefore("  ") })
    }

    private fun statusUnreadable(path: String) = repositoryExecutor { command, directory ->
        if (directory == path && "status" in command) Executor.fail(command, "fatal: not a git repository: $path/.git", 128) else null
    }

    @Test
    fun `status says why a worktree's status is unavailable`() {
        val exitCode = cli(statusUnreadable(merged)).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.contains("$merged  feature/TASK-1  origin=shogunai  status-unavailable (fatal: not a git repository: $merged/.git)\n"),
            out.toString(),
        )
    }

    @Test
    fun `clean lists the worktrees it skipped because their status couldn't be read`() {
        val exitCode = cli(statusUnreadable(merged)).run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            "skipped $merged (status unavailable: fatal: not a git repository: $merged/.git)\nNothing to clean up.\n",
            out.toString(),
        )
    }

    @Test
    fun `the dry run hint repeats the given flags and names only what would be removed`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )
        val executor = repositoryExecutor { command, directory ->
            if ("rev-list" in command && directory == merged) Executor.ok(command, "0\t1") else null
        }

        cli(executor, provisioning = provisioning, derivedDataSource = FakeDerivedDataSource(existing = listOf(orphan)))
            .run(listOf("clean", "--delete-branches", "--delete-derived-data"))

        assertTrue(
            out.endsWith("Run 'shogun clean --delete-branches --delete-derived-data --yes' to remove the orphaned DerivedData.\n"),
            out.toString(),
        )
        assertFalse(out.contains("worktree."), out.toString())
    }

    @Test
    fun `status shows worktrees inside Herdr's folder as created by Herdr`() {
        val exitCode = cli(repositoryExecutor(), herdrWorktreesRoot = worktreesRoot).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().contains("$merged  feature/TASK-1  origin=herdr  changes=0  base-ahead=0 base-behind=3 of main  merged"), out.toString())
    }

    private fun claudeProcessExecutor() = repositoryExecutor { command, _ ->
        when (command.first()) {
            "lsof" -> Executor.ok(command, "p4242\ncclaude\nfcwd\nn$merged\n")
            "ps" -> Executor.ok(command, "4242 /home/dev/.local/bin/claude\n")
            else -> null
        }
    }

    private fun blockedSession() = FakeAgentSessionStore(
        mapOf(merged to listOf(AgentSessionRecord("s1", "claude", AgentState.BLOCKED, now.toEpochMilli(), null, 4242L))),
    )

    @Test
    fun `status shows the state Claude Code's hooks report`() {
        val exitCode = cli(claudeProcessExecutor(), sessionStore = blockedSession()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.lines().contains("$merged  feature/TASK-1  origin=shogunai  agents=claude(blocked)  changes=0  base-ahead=0 base-behind=3 of main  merged"),
            out.toString(),
        )
    }

    private fun twoClaudeSessions() = FakeClaudeSessionRegistry(
        listOf(
            ClaudeSession(4242, merged, "main-repo-task-1"),
            ClaudeSession(4243, "$merged/src", "main-repo-task-1-2"),
            ClaudeSession(4244, merged, "not-running"),
        ),
    )

    private fun twoClaudeProcessesExecutor() = repositoryExecutor { command, _ ->
        when (command.first()) {
            "lsof" -> Executor.ok(command, "p4242\ncclaude\nfcwd\nn$merged\np4243\ncclaude\nfcwd\nn$merged/src\n")
            "ps" -> Executor.ok(command, "4242 /home/dev/.local/bin/claude\n4243 claude\n")
            else -> null
        }
    }

    @Test
    fun `status shows the Claude session names after the state`() {
        val exitCode = cli(twoClaudeProcessesExecutor(), sessionStore = blockedSession(), claudeSessions = twoClaudeSessions()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.lines().contains("$merged  feature/TASK-1  origin=shogunai  agents=claude(blocked, main-repo-task-1, main-repo-task-1-2)  changes=0  base-ahead=0 base-behind=3 of main  merged"),
            out.toString(),
        )
    }

    @Test
    fun `status shows the session names of an agent without a state`() {
        val exitCode = cli(twoClaudeProcessesExecutor(), claudeSessions = twoClaudeSessions()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.lines().contains("$merged  feature/TASK-1  origin=shogunai  agents=claude(main-repo-task-1, main-repo-task-1-2)  changes=0  base-ahead=0 base-behind=3 of main  merged"),
            out.toString(),
        )
    }

    @Test
    fun `status json lists each agent's sessions`() {
        cli(twoClaudeProcessesExecutor(), sessionStore = blockedSession(), claudeSessions = twoClaudeSessions()).run(listOf("status", "--json"))

        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement(
                """[{"name": "claude", "state": "blocked", "stateSource": "claude-code", "herdrState": null, "background": [],
                    "sessions": [{"name": "main-repo-task-1", "pid": 4242}, {"name": "main-repo-task-1-2", "pid": 4243}], "activity": null}]""",
            ),
            worktrees[1].jsonObject.getValue("agents"),
        )
    }

    @Test
    fun `status json reports the state and its source`() {
        cli(claudeProcessExecutor(), sessionStore = blockedSession()).run(listOf("status", "--json"))

        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement("""[{"name": "claude", "state": "blocked", "stateSource": "claude-code", "herdrState": null, "background": [], "sessions": [], "activity": null}]"""),
            worktrees[1].jsonObject.getValue("agents"),
        )
    }

    @Test
    fun `status shows the state Herdr reports for each agent`() {
        val herdr = FakeHerdrClient(agents = listOf(HerdrAgent("claude", AgentState.BLOCKED, merged, "w1:p1")))

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.lines().contains("$merged  feature/TASK-1  origin=shogunai  agents=claude(blocked)  changes=0  base-ahead=0 base-behind=3 of main  merged"),
            out.toString(),
        )
    }

    @Test
    fun `status shows the state Orca reports and labels its worktrees`() {
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(merged, createdByOrca = true, listOf(OrcaAgent("claude", AgentState.BLOCKED)))))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().contains("$merged  feature/TASK-1  origin=orca  agents=claude(blocked)  changes=0  base-ahead=0 base-behind=3 of main  merged"), out.toString())
    }

    @Test
    fun `status json reports what an agent waits on in Orca`() {
        val activity = AgentActivity(AgentTool("Bash", "curl -s https://example.com -o page.html"), prompt = "Download the page")
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(merged, createdByOrca = false, listOf(OrcaAgent("claude", AgentState.BLOCKED, activity)))))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement(
                """{"waitingOn": {"tool": "Bash", "input": "curl -s https://example.com -o page.html"}, "prompt": "Download the page", "lastMessage": null}""",
            ),
            worktrees[1].jsonObject.getValue("agents").jsonArray.single().jsonObject.getValue("activity"),
        )
    }

    @Test
    fun `status reports the ports Orca sees each worktree listen on`() {
        val orca = FakeOrcaClient(
            listeningPorts = listOf(OrcaPort(10011, merged, "java"), OrcaPort(8765, merged, "Python", "http://127.0.0.1:8765")),
        )

        val text = cli(repositoryExecutor(), orca = orca)
        assertEquals(0, text.run(listOf("status")), err.toString())
        assertTrue(out.lines().any { it.startsWith("$merged  ") && it.contains("  listening=8765,10011  ") }, out.toString())
        assertTrue(out.lines().filterNot { it.startsWith("$merged  ") }.none { it.contains("listening=") }, out.toString())

        out.clear()
        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("status", "--json")), err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement(
                """[{"port": 8765, "process": "Python", "url": "http://127.0.0.1:8765"}, {"port": 10011, "process": "java", "url": null}]""",
            ),
            worktrees[1].jsonObject.getValue("listeningPorts"),
        )
        assertEquals(Json.parseToJsonElement("[]"), worktrees[0].jsonObject.getValue("listeningPorts"))
    }

    @Test
    fun `status json has null listening ports without Orca`() {
        val exitCode = cli(repositoryExecutor(), orca = FakeOrcaClient(running = false)).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertTrue(worktrees.all { it.jsonObject.getValue("listeningPorts") is JsonNull }, out.toString())
        assertTrue(worktrees.all { it.jsonObject.getValue("agents").jsonArray.all { agent -> agent.jsonObject.getValue("activity") is JsonNull } })
    }

    @Test
    fun `status json reports Orca as the state source and origin`() {
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(merged, createdByOrca = true, listOf(OrcaAgent("claude", AgentState.BLOCKED)))))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement("""[{"name": "claude", "state": "blocked", "stateSource": "orca", "herdrState": null, "background": [], "sessions": [], "activity": null}]"""),
            worktrees[1].jsonObject.getValue("agents"),
        )
        assertEquals("orca", worktrees[1].jsonObject.getValue("origin").jsonPrimitive.content)
    }

    @Test
    fun `status json adds the agents with their Herdr state`() {
        val herdr = FakeHerdrClient(
            agents = listOf(
                HerdrAgent("claude", AgentState.BLOCKED, merged, "w1:p1"),
                HerdrAgent("aider", null, dirty, "w2:p1"),
            ),
        )

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals(
            Json.parseToJsonElement("""[{"name": "claude", "state": "blocked", "stateSource": "herdr", "herdrState": "blocked", "background": [], "sessions": [], "activity": null}]"""),
            worktrees[1].jsonObject.getValue("agents"),
        )
        assertEquals(
            Json.parseToJsonElement("""[{"name": "aider", "state": null, "stateSource": null, "herdrState": null, "background": [], "sessions": [], "activity": null}]"""),
            worktrees[2].jsonObject.getValue("agents"),
        )
    }

    @Test
    fun `status shows a branch that never had commits as not started instead of merged`() {
        val executor = repositoryExecutor { command, directory ->
            when {
                command == listOf("git", "rev-parse", "HEAD") && directory == merged -> Executor.ok(command, "2222\n")
                command.take(3) == listOf("git", "reflog", "show") && directory == merged -> Executor.ok(command, "2222\n")
                else -> null
            }
        }

        val exitCode = cli(executor).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().contains("$merged  feature/TASK-1  origin=shogunai  changes=0  base-ahead=0 base-behind=3 of main  not-started"), out.toString())
    }

    @Test
    fun `status json reports when a worktree was created`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties"))
        fileManager.writtenTexts["$merged/.git"] = "gitdir: $base/.git/worktrees/TASK-1\n"
        fileManager.modifiedAt["$base/.git/worktrees/TASK-1/commondir"] = 1_760_000_000_000

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray
        assertEquals("2025-10-09T08:53:20Z", worktrees[1].jsonObject.getValue("status").jsonObject.getValue("createdAt").jsonPrimitive.content)
        assertEquals(JsonNull, worktrees[0].jsonObject.getValue("status").jsonObject.getValue("createdAt"))
    }

    @Test
    fun `status json prints one compact document`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(1, out.lines().count { it.isNotEmpty() })
        assertTrue(out.endsWith("\n"))
        val expected = Json.parseToJsonElement(
            """
            {
              "repository": "$base",
              "mainBranch": "main",
              "worktrees": [
                {
                  "path": "$base", "branch": "main", "head": "1111111111111111111111111111111111111111",
                  "main": true, "locked": false, "folderMissing": false, "origin": null, "base": null, "agents": [],
                  "status": {
                    "uncommittedChanges": 0, "upstream": null, "mainBranch": null, "base": null,
                    "merged": false, "lastCommitAt": null, "createdAt": null
                  },
                  "desktop": null, "build": null, "devices": {"android": null, "ios": null}, "pools": [], "listeningPorts": null
                },
                {
                  "path": "$merged", "branch": "feature/TASK-1", "head": "2222222222222222222222222222222222222222",
                  "main": false, "locked": false, "folderMissing": false, "origin": "shogunai", "base": null, "agents": [],
                  "status": {
                    "uncommittedChanges": 0, "upstream": null, "mainBranch": {"ahead": 0, "behind": 3},
                    "base": {"branch": "main", "ahead": 0, "behind": 3},
                    "merged": true, "lastCommitAt": null, "createdAt": null
                  },
                  "desktop": null, "build": null, "devices": {"android": null, "ios": null}, "pools": [], "listeningPorts": null
                },
                {
                  "path": "$dirty", "branch": "worktree-spike", "head": "3333333333333333333333333333333333333333",
                  "main": false, "locked": true, "folderMissing": false, "origin": "claude-code", "base": null, "agents": [],
                  "status": {
                    "uncommittedChanges": 2, "upstream": null, "mainBranch": {"ahead": 2, "behind": 0},
                    "base": {"branch": "main", "ahead": 2, "behind": 0},
                    "merged": false, "lastCommitAt": null, "createdAt": null
                  },
                  "desktop": null, "build": null, "devices": {"android": null, "ios": null}, "pools": [], "listeningPorts": null
                }
              ]
            }
            """,
        )
        assertEquals(expected, Json.parseToJsonElement(out.toString()))
    }

    private val baseRecords = "branch.feature/TASK-1.gh-merge-base develop\nbranch.gone/branch.gh-merge-base main\n"

    private fun recordedBases(output: String? = baseRecords, extra: (List<String>, String?) -> CommandResult? = { _, _ -> null }) =
        repositoryExecutor { command, directory ->
            extra(command, directory) ?: if (command.take(3) == listOf("git", "config", "--get-regexp")) {
                if (output == null) Executor.fail(command, "fatal: bad config", 128) else Executor.ok(command, output)
            } else {
                null
            }
        }

    private fun mergedIntoEpic() = repositoryExecutor { command, directory ->
        when {
            command.take(3) == listOf("git", "config", "--get-regexp") ->
                Executor.ok(command, "branch.feature/TASK-1.gh-merge-base epic/redesign\n")
            command.take(2) == listOf("git", "rev-parse") && command.last() == "refs/remotes/origin/epic/redesign" -> Executor.ok(command)
            "rev-list" in command && directory == merged && command.last() == "origin/epic/redesign...HEAD" -> Executor.ok(command, "1\t0")
            "rev-list" in command && directory == merged && command.last() == "main...HEAD" -> Executor.ok(command, "0\t4")
            else -> null
        }
    }

    @Test
    fun `status compares a worktree with its recorded base and reads it merged there`() {
        val exitCode = cli(mergedIntoEpic()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            out.lines().contains("$merged  feature/TASK-1  origin=shogunai  base=epic/redesign  changes=0  base-ahead=0 base-behind=1 of epic/redesign  merged"),
            out.toString(),
        )
    }

    @Test
    fun `status json reports the divergence from the recorded base next to the main branch`() {
        val exitCode = cli(mergedIntoEpic()).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val status = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray[1].jsonObject.getValue("status").jsonObject
        assertEquals(Json.parseToJsonElement("""{"branch": "epic/redesign", "ahead": 0, "behind": 1}"""), status.getValue("base"))
        assertEquals(Json.parseToJsonElement("""{"ahead": 4, "behind": 0}"""), status.getValue("mainBranch"))
        assertEquals(JsonPrimitive(true), status.getValue("merged"))
    }

    @Test
    fun `clean offers a worktree merged into its recorded base`() {
        val exitCode = cli(mergedIntoEpic()).run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().contains("would remove $merged"), out.toString())
    }

    @Test
    fun `status shows the recorded base of each worktree`() {
        val exitCode = cli(recordedBases()).run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            listOf(
                "$base  main  main  changes=0",
                "$merged  feature/TASK-1  origin=shogunai  base=develop  changes=0  base-ahead=0 base-behind=3 of main  merged",
                "$dirty  worktree-spike  origin=claude-code  locked  changes=2  base-ahead=2 base-behind=0 of main",
            ),
            out.lines().filter { it.isNotEmpty() },
        )
    }

    @Test
    fun `status json reports the recorded base or null`() {
        val exitCode = cli(recordedBases()).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray.map { it.jsonObject }
        assertEquals(listOf(JsonNull, JsonPrimitive("develop"), JsonNull), worktrees.map { it.getValue("base") })
    }

    @Test
    fun `status still works when the bases can't be read`() {
        val exitCode = cli(recordedBases(output = null)).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray.map { it.jsonObject }
        assertTrue(worktrees.all { it.getValue("base") == JsonNull })
    }

    @Test
    fun `base prints the recorded base of the current worktree`() {
        val exitCode = cli(recordedBases(), workingDirectory = "$merged/src").run(listOf("base"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("develop\n", out.toString())
    }

    @Test
    fun `base prints the recorded base of a target worktree`() {
        val exitCode = cli(recordedBases()).run(listOf("base", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("develop\n", out.toString())
    }

    @Test
    fun `base without a record says how to set it and exits with 1`() {
        val exitCode = cli(recordedBases(), workingDirectory = dirty).run(listOf("base"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.contains("no base is recorded for worktree-spike"), err.toString())
        assertTrue(err.contains("shogun base --set <branch>"), err.toString())
    }

    @Test
    fun `base json prints the worktree its branch and its base`() {
        val exitCode = cli(recordedBases()).run(listOf("base", "feature/TASK-1", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            Json.parseToJsonElement("""{"path": "$merged", "branch": "feature/TASK-1", "base": "develop"}"""),
            Json.parseToJsonElement(out.toString()),
        )
    }

    @Test
    fun `base json without a record has a null base and exits with 1`() {
        val exitCode = cli(recordedBases(), workingDirectory = dirty).run(listOf("base", "--json"))

        assertEquals(1, exitCode)
        assertEquals(JsonNull, Json.parseToJsonElement(out.toString()).jsonObject.getValue("base"))
    }

    @Test
    fun `base of a detached worktree says it has no branch`() {
        val executor = recordedBases { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, "worktree $base\nHEAD 1111111111111111111111111111111111111111\nbranch refs/heads/main\n\nworktree $merged\nHEAD 2222222222222222222222222222222222222222\ndetached\n")
            } else {
                null
            }
        }

        val exitCode = cli(executor, workingDirectory = merged).run(listOf("base"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("detached"), err.toString())
    }

    @Test
    fun `base with an unknown target exits with 1`() {
        val exitCode = cli(recordedBases()).run(listOf("base", "TASK-404"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
    }

    @Test
    fun `base set records a remote branch without its remote`() {
        val executor = recordedBases { command, _ ->
            if ("--symbolic-full-name" in command) Executor.ok(command, "refs/remotes/origin/epic/redesign\n") else null
        }

        val exitCode = cli(executor, workingDirectory = dirty).run(listOf("base", "--set", "origin/epic/redesign"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("epic/redesign\n", out.toString())
        assertTrue(executor.calls.any { it.first == listOf("git", "config", "branch.worktree-spike.gh-merge-base", "epic/redesign") && it.second == base })
    }

    @Test
    fun `base set refuses what isn't a branch`() {
        val executor = recordedBases { command, _ ->
            if ("--symbolic-full-name" in command) Executor.ok(command, "refs/tags/v1.2.0\n") else null
        }

        val exitCode = cli(executor, workingDirectory = dirty).run(listOf("base", "--set", "v1.2.0"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("v1.2.0"), err.toString())
        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "config") && it.first.size == 4 })
    }

    @Test
    fun `status json reports missing folders detached heads and Herdr origin`() {
        val executor = Executor { command, directory ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(
                    command,
                    """
                    worktree $base
                    HEAD 1111111111111111111111111111111111111111
                    branch refs/heads/main

                    worktree $merged
                    HEAD 2222222222222222222222222222222222222222
                    detached

                    worktree $dirty
                    HEAD 3333333333333333333333333333333333333333
                    branch refs/heads/worktree-spike
                    prunable gitdir file points to non-existent location
                    """.trimIndent(),
                )
            } else {
                runBlocking { repositoryExecutor().respond(command, directory) }
            }
        }

        val exitCode = cli(executor, herdrWorktreesRoot = worktreesRoot).run(listOf("status", "--json"))

        assertEquals(0, exitCode, err.toString())
        val worktrees = Json.parseToJsonElement(out.toString()).jsonObject.getValue("worktrees").jsonArray.map { it.jsonObject }
        assertEquals(JsonNull, worktrees[1].getValue("branch"))
        assertEquals(JsonPrimitive("herdr"), worktrees[1].getValue("origin"))
        assertEquals(JsonPrimitive(true), worktrees[2].getValue("folderMissing"))
        assertEquals(JsonNull, worktrees[2].getValue("status"))
    }

    @Test
    fun `status json prints nothing on standard output outside a repository`() {
        val executor = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }

        val exitCode = cli(executor, workingDirectory = "/home/dev").run(listOf("status", "--json"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.startsWith("shogun: "), err.toString())
    }

    @Test
    fun `clean without yes lists the Herdr workspaces it would close`() {
        val herdr = FakeHerdrClient(openWorkspaces = mapOf(merged to "w2"))

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            "would remove $merged\nwould close Herdr workspace of $merged\nRun 'shogun clean --yes' to remove the worktree.\n",
            out.toString(),
        )
        assertTrue(herdr.closedWorkspaces.isEmpty())
    }

    @Test
    fun `clean without yes prints nothing about Herdr when it isn't available`() {
        val herdr = FakeHerdrClient(listFailure = WorktreeError.HerdrNotInstalled)

        cli(repositoryExecutor(), herdr = herdr).run(listOf("clean"))

        assertEquals("would remove $merged\nRun 'shogun clean --yes' to remove the worktree.\n", out.toString())
    }

    @Test
    fun `clean with yes closes the Herdr workspaces of the removed worktrees`() {
        val herdr = FakeHerdrClient(openWorkspaces = mapOf(merged to "w2"))

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("clean", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("w2"), herdr.closedWorkspaces)
    }

    @Test
    fun `clean with yes reports a failing Herdr close and still exits with 0`() {
        val failure = WorktreeError.HerdrCommandFailed(listOf("herdr"), "workspace w2 not found")
        val herdr = FakeHerdrClient(openWorkspaces = mapOf(merged to "w2"), closeFailures = mapOf("w2" to failure))

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("clean", "--yes"))

        assertEquals(0, exitCode)
        assertTrue(err.contains("shogun: couldn't close the Herdr workspace of $merged: workspace w2 not found\n"), err.toString())
    }

    private fun orcaWithTerminalsIn(vararg paths: String, closeFailures: Map<String, Throwable> = emptyMap(), running: Boolean = true) =
        FakeOrcaClient(running = running, terminals = paths.associateWith { listOf(OrcaTerminal("term_1", it)) }, closeFailures = closeFailures)

    @Test
    fun `clean without yes lists the Orca terminals it would close`() {
        val orca = orcaWithTerminalsIn(merged)

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            "would remove $merged\nwould close Orca terminals of $merged\nRun 'shogun clean --yes' to remove the worktree.\n",
            out.toString(),
        )
        assertTrue(orca.closedWorktrees.isEmpty())
    }

    @Test
    fun `clean without yes says nothing about Orca when it isn't running`() {
        val orca = orcaWithTerminalsIn(merged, running = false)

        cli(repositoryExecutor(), orca = orca).run(listOf("clean"))

        assertEquals("would remove $merged\nRun 'shogun clean --yes' to remove the worktree.\n", out.toString())
        assertEquals(0, orca.starts)
    }

    @Test
    fun `clean with yes closes the Orca terminals of the removed worktrees`() {
        val orca = orcaWithTerminalsIn(merged)

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("clean", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(merged), orca.closedWorktrees)
    }

    @Test
    fun `clean with yes reports a failing Orca close and still exits with 0`() {
        val failure = WorktreeError.OrcaCommandFailed(listOf("orca"), "runtime_unavailable")
        val orca = orcaWithTerminalsIn(merged, closeFailures = mapOf(merged to failure))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("clean", "--yes"))

        assertEquals(0, exitCode)
        assertTrue(err.contains("shogun: couldn't close the Orca terminals of $merged: runtime_unavailable\n"), err.toString())
    }

    @Test
    fun `remove closes the Orca terminals of the removed worktree`() {
        val orca = orcaWithTerminalsIn(merged)

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("remove", "TASK-1", "--force"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(merged), orca.closedWorktrees)
    }

    @Test
    fun `remove reports a failing Orca close on standard error without changing the exit code`() {
        val failure = WorktreeError.OrcaCommandFailed(listOf("orca"), "runtime_unavailable")
        val orca = orcaWithTerminalsIn(merged, closeFailures = mapOf(merged to failure))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("remove", "TASK-1", "--force"))

        assertEquals(0, exitCode)
        assertTrue(out.contains("removed $merged"), out.toString())
        assertEquals("shogun: couldn't close the Orca terminals of $merged: runtime_unavailable\n", err.toString())
    }

    @Test
    fun `clean without yes only lists the candidates`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("clean"))

        assertEquals(0, exitCode)
        assertEquals("would remove $merged\nRun 'shogun clean --yes' to remove the worktree.\n", out.toString())
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `clean stops the emulators of removed worktrees`() {
        val adminOfMerged = "$base/.git/worktrees/TASK-1"
        environmentStore.portsByAdminDirectory[adminOfMerged] = mapOf("emulator" to 5556)
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/spike"] = mapOf("emulator" to 5558)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        androidSdk.states["emulator-5558"] = EmulatorState.RUNNING
        val executor = repositoryExecutor { command, directory ->
            if ("--git-dir" in command) {
                val admin = when (directory) {
                    merged -> adminOfMerged
                    dirty -> "$base/.git/worktrees/spike"
                    else -> "$base/.git"
                }
                Executor.ok(command, "$admin\n$base/.git\n")
            } else {
                null
            }
        }
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
        )

        cli(executor, provisioning = provisioning).run(listOf("clean", "--stop-emulators"))
        assertTrue(out.contains("would stop emulator emulator-5556\n"), out.toString())
        assertTrue(androidSdk.stopped.isEmpty())
        out.clear()

        val exitCode = cli(executor, provisioning = provisioning).run(listOf("clean", "--yes", "--stop-emulators"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("stopped emulator emulator-5556\n"), out.toString())
        assertEquals(listOf("emulator-5556"), androidSdk.stopped)
    }

    @Test
    fun `clean deletes the AVDs of removed worktrees and reports the ones it couldn't`() {
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
        )
        androidSdk.clones[merged] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-1")
        androidSdk.clones[dirty] = mutableSetOf("Medium_Phone_API_35__shogun_spike")

        cli(executorWithAdminDirectories(), provisioning = provisioning).run(listOf("clean"))
        assertTrue(out.contains("would delete AVD Medium_Phone_API_35__shogun_TASK-1\n"), out.toString())
        assertFalse(out.contains("spike"), out.toString())
        assertTrue(androidSdk.deletedAvds.isEmpty())
        out.clear()

        assertEquals(0, cli(executorWithAdminDirectories(), provisioning = provisioning).run(listOf("clean", "--yes")), err.toString())
        assertTrue(out.contains("deleted AVD Medium_Phone_API_35__shogun_TASK-1\n"), out.toString())
        assertEquals(listOf("Medium_Phone_API_35__shogun_TASK-1"), androidSdk.deletedAvds)
        out.clear()

        androidSdk.clones[merged] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-1")
        cli(executorWithAdminDirectories(), provisioning = provisioning).run(listOf("clean", "--yes", "--json"))
        val providers = Json.parseToJsonElement(out.toString()).jsonObject.getValue("providers").jsonObject
        assertEquals(listOf("Medium_Phone_API_35__shogun_TASK-1"), providers.getValue("avdsDeleted").jsonArray.map { it.jsonPrimitive.content })

        androidSdk.clones[merged] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-1")
        androidSdk.deleteFailure = AvdFailure(AvdProblem.DeleteFailed("Medium_Phone_API_35__shogun_TASK-1", "busy"))
        assertEquals(0, cli(executorWithAdminDirectories(), provisioning = provisioning).run(listOf("clean", "--yes")))
        assertTrue(err.contains("Couldn't delete the worktree's AVD Medium_Phone_API_35__shogun_TASK-1: busy"), err.toString())
    }

    @Test
    fun `clean's listing skips AVDs it can't read`() {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(base))

        cli(repositoryExecutor(), provisioning = unreadable).run(listOf("clean"))

        assertFalse(out.contains("would delete AVD"), out.toString())
    }

    @Test
    fun `clean deletes the simulators of removed worktrees and orphans`() {
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("ios-simulator" to "SIM-MERGED")
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/spike"] = mapOf("ios-simulator" to "SIM-SPIKE")
        appleSimulators.addExisting("SIM-MERGED", "ShogunAi · main-repo · TASK-1")
        appleSimulators.addExisting("SIM-SPIKE", "ShogunAi · main-repo · spike")
        appleSimulators.addExisting("SIM-ORPHAN", "ShogunAi · main-repo · TASK-0")
        appleSimulators.addExisting("SIM-USER", "iPhone 16")
        val executor = repositoryExecutor { command, directory ->
            if ("--git-dir" in command) {
                val admin = when (directory) {
                    merged -> "$base/.git/worktrees/TASK-1"
                    dirty -> "$base/.git/worktrees/spike"
                    else -> "$base/.git"
                }
                Executor.ok(command, "$admin\n$base/.git\n")
            } else {
                null
            }
        }
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
        )

        cli(executor, provisioning = provisioning).run(listOf("clean", "--delete-simulators"))
        assertTrue(out.contains("would delete simulator ShogunAi · main-repo · TASK-1 (SIM-MERGED)"), out.toString())
        assertTrue(out.contains("would delete orphaned simulator ShogunAi · main-repo · TASK-0 (SIM-ORPHAN)"), out.toString())
        assertTrue(appleSimulators.deleted.isEmpty())
        out.clear()

        val exitCode = cli(executor, provisioning = provisioning).run(listOf("clean", "--yes", "--delete-simulators"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("SIM-MERGED", "SIM-ORPHAN"), appleSimulators.deleted)
        assertTrue(out.contains("deleted simulator SIM-ORPHAN"), out.toString())
    }

    @Test
    fun `clean with yes removes and deletes merged branches`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("clean", "--yes", "--delete-branches"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.ran("git", "worktree", "remove", merged))
        assertTrue(out.startsWith("removed $merged\n"), out.toString())
    }

    @Test
    fun `clean reports failures and exits with 1`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) Executor.fail(command, "is dirty") else null
        }

        val exitCode = cli(executor).run(listOf("clean", "--yes"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("couldn't remove $merged"), err.toString())
    }

    private fun agentRunningIn(path: String) = repositoryExecutor { command, _ ->
        when (command.first()) {
            "lsof" -> Executor.ok(command, "p4242\nn$path\n")
            "ps" -> Executor.ok(command, "4242 /usr/local/bin/claude\n")
            else -> null
        }
    }

    @Test
    fun `clean keeps a worktree where an agent is running and says which one`() {
        val executor = agentRunningIn(merged)

        val exitCode = cli(executor).run(listOf("clean", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("kept $merged (claude is running)\nNothing to clean up.\n", out.toString())
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `clean says when running agents couldn't be checked and goes on`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.first() == "ps") Executor.fail(command, "ps: not found", 127) else null
        }

        val exitCode = cli(executor).run(listOf("clean"))

        assertEquals(0, exitCode)
        assertTrue(err.startsWith("shogun: couldn't check for running agents"), err.toString())
        assertTrue(out.contains("would remove $merged"), out.toString())
    }

    @Test
    fun `clean with nothing to remove`() {
        val executor = repositoryExecutor { command, directory ->
            if ("rev-list" in command && directory == merged) Executor.ok(command, "0\t1") else null
        }

        val exitCode = cli(executor).run(listOf("clean"))

        assertEquals(0, exitCode)
        assertEquals("Nothing to clean up.\n", out.toString())
    }

    @Test
    fun `help and version`() {
        assertEquals(0, cli(repositoryExecutor()).run(listOf("help")))
        assertTrue(out.startsWith("Usage: shogun <command>"))
        assertTrue(out.contains("new <task-id> [--fix] [--from <ref>] [--fetch]"))
        out.clear()

        assertEquals(0, cli(repositoryExecutor()).run(listOf("--version")))
        assertEquals("shogun ${BuildInfo.VERSION}\n", out.toString())
    }

    @Test
    fun `help for a command prints only its usage and exits with 0`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("new", "--help"))

        assertEquals(0, exitCode)
        assertTrue(out.startsWith("Usage: shogun new [options]\n"), out.toString())
        listOf("--fix", "--branch", "--from", "--fetch", "--worktrees-root").forEach { assertTrue(out.contains(it), it) }
        assertFalse(out.contains("provision"), out.toString())
        assertEquals("", err.toString())
    }

    @Test
    fun `the global help lists every command with aligned descriptions`() {
        cli(repositoryExecutor()).run(listOf("help"))

        val hookLines = out.lines().filter { it.trimStart().startsWith("hook ") }
        assertEquals(8, hookLines.size)
        assertEquals(1, hookLines.map { it.indexOf("  ", it.indexOf("hook") + 5).let { gap -> it.substring(gap).indexOfFirst { c -> c != ' ' } + gap } }.distinct().size)
    }

    @Test
    fun `usage errors exit with 2 and point to help`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("frobnicate"))

        assertEquals(2, exitCode)
        assertEquals("shogun: unknown command 'frobnicate'\nRun 'shogun help' for usage.\n", err.toString())
    }

    @Test
    fun `xcode lists derived data for worktrees and orphans summary`() {
        val firstProject = "$base/iosApp/iosApp.xcodeproj"
        val secondProject = "$merged/iosApp/iosApp.xcodeproj"
        val orphanProject = "/home/dev/projects/gone/Gone.xcodeproj"
        val derivedData = FakeDerivedDataSource(
            existing = listOf(
                FakeDerivedDataSource.derivedData("Main-hash", firstProject, sizeBytes = 1_073_741_824L),
                FakeDerivedDataSource.derivedData("Merged-hash", secondProject, sizeBytes = 536_870_912L),
                FakeDerivedDataSource.derivedData("Gone-hash", orphanProject, sizeBytes = 2_147_483_648L),
            ),
            existingProjects = setOf(firstProject, secondProject),
        )
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager, provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            $base  1.0 GB
            $merged  512.0 MB
            orphans: 1 (2.0 GB)
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode reports provider is not active when not declared`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("xcode"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("The Xcode provider isn't active.\n", out.toString())
    }

    @Test
    fun `xcode lists compilation cache size when declared`() {
        val derivedData = FakeDerivedDataSource(existing = emptyList(), cacheBytes = 1_073_741_824L)
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider(compilationCache = true)))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            orphans: 0 (0 B)
            compilation cache: 1.0 GB
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode shows the packages of each worktree folder and the shared package caches`() {
        val project = "$base/App.xcodeproj"
        val derivedData = FakeDerivedDataSource(
            existing = listOf(FakeDerivedDataSource.derivedData("Main-hash", project, sizeBytes = null)),
            existingProjects = setOf(project),
        ).apply {
            sizes["/home/dev/Library/Developer/Xcode/DerivedData/Main-hash"] = 1_073_741_824L
            packageSizes["/home/dev/Library/Developer/Xcode/DerivedData/Main-hash"] = 536_870_912L
        }
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )
        val caches = PackageCacheSizes(swiftPmBytes = 2_147_483_648L, cocoaPodsBytes = 1_073_741_824L)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData, packageCaches = caches)
            .run(listOf("xcode"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            $base  1.0 GB  (packages 512.0 MB)
            orphans: 0 (0 B)
            SwiftPM cache: 2.0 GB
            CocoaPods cache: 1.0 GB
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode json reports the packages and the shared package caches`() {
        val project = "$base/App.xcodeproj"
        val derivedData = FakeDerivedDataSource(
            existing = listOf(FakeDerivedDataSource.derivedData("Main-hash", project, sizeBytes = null)),
            existingProjects = setOf(project),
        ).apply { packageSizes["/home/dev/Library/Developer/Xcode/DerivedData/Main-hash"] = 800L }
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData, packageCaches = PackageCacheSizes(swiftPmBytes = 2_000L))
            .run(listOf("xcode", "--json"))

        val json = jsonOut()
        val folder = json.getValue("folders").jsonArray.single().jsonObject
        assertEquals(JsonPrimitive(800L), folder.getValue("sourcePackagesBytes"))
        assertEquals(JsonPrimitive(2_000L), json.getValue("swiftPmCacheBytes"))
        assertEquals(JsonNull, json.getValue("cocoaPodsCacheBytes"))
    }

    @Test
    fun `xcode lists folders on unavailable volumes`() {
        val folder = FakeDerivedDataSource.derivedData("Vol-hash", "/Volumes/Work/App.xcodeproj")
        val derivedData = FakeDerivedDataSource(
            existing = listOf(folder),
            unavailableVolumes = setOf("/Volumes/Work"),
        )
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            """
            orphans: 0 (0 B)
            folders on unavailable volumes: 1
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode clean deletes orphaned derived data folders and reports space freed`() {
        val first = FakeDerivedDataSource.derivedData("Gone1-hash", "/home/dev/projects/gone1/App.xcodeproj", 1_073_741_824L)
        val second = FakeDerivedDataSource.derivedData("Gone2-hash", "/home/dev/projects/gone2/App.xcodeproj", 1_073_741_824L)
        val derivedData = FakeDerivedDataSource(existing = listOf(first, second))
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "clean"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(first.path, second.path), derivedData.deleted)
        assertEquals(
            """
            deleted ${first.path}
            deleted ${second.path}
            freed 2.0 GB
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode clean reports nothing to delete when no folder is orphaned`() {
        val derivedData = FakeDerivedDataSource(existing = emptyList())
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "clean"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("Nothing to delete.\n", out.toString())
        assertTrue(derivedData.deleted.isEmpty())
    }

    @Test
    fun `xcode clean reports deletion failures on stderr and exits with 1`() {
        val orphan = FakeDerivedDataSource.derivedData("Stuck-hash", "/home/dev/projects/gone/App.xcodeproj")
        val derivedData = FakeDerivedDataSource(existing = listOf(orphan), failDeletionFor = setOf(orphan.path))
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "clean"))

        assertEquals(1, exitCode)
        assertEquals("shogun: couldn't delete ${orphan.path}: can't delete ${orphan.path}\n", err.toString())
    }

    private fun trimSetup(
        quotaGigabytes: Int?,
        vararg folders: app.luxion.shogunai.domain.model.DerivedDataFolder,
        mode: DerivedDataQuotaMode? = null,
        freeBytes: Long? = null,
    ): Pair<FakeDerivedDataSource, FakeRepositoryProvisioningSource> {
        resourceLimits.settings = ResourceSettings(derivedDataQuotaGigabytes = quotaGigabytes, derivedDataQuotaMode = mode)
        val derivedData = FakeDerivedDataSource(existing = folders.toList(), existingProjects = setOf("$base/App.xcodeproj"), free = freeBytes)
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )
        return derivedData to provisioning
    }

    @Test
    fun `xcode trim releases orphans over the quota and reports usage`() {
        val gigabyte = 1_073_741_824L
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", 15 * gigabyte)
        val live = FakeDerivedDataSource.derivedData("Live-hash", "$base/App.xcodeproj", 10 * gigabyte)
        val (derivedData, provisioning) = trimSetup(12, orphan, live)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(orphan.path), derivedData.deleted)
        assertEquals(
            """
            released ${orphan.path}  15.0 GB
            freed 15.0 GB
            usage 10.0 GB of 12.0 GB
            """.trimIndent() + "\n",
            out.toString(),
        )
    }

    @Test
    fun `xcode trim dry run lists candidates and deletes nothing`() {
        val gigabyte = 1_073_741_824L
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", 15 * gigabyte)
        val (derivedData, provisioning) = trimSetup(5, orphan)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim", "--dry-run"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(derivedData.deleted.isEmpty())
        assertTrue(out.toString().startsWith("would release ${orphan.path}  15.0 GB\nwould free 15.0 GB\n"), out.toString())
    }

    @Test
    fun `xcode trim applies the automatic quota computed from the free disk space`() {
        val gigabyte = 1_073_741_824L
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", 30 * gigabyte)
        val live = FakeDerivedDataSource.derivedData("Live-hash", "$base/App.xcodeproj", 30 * gigabyte)
        val (derivedData, provisioning) = trimSetup(null, orphan, live, freeBytes = 100 * gigabyte)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(orphan.path), derivedData.deleted)
        assertTrue(out.toString().endsWith("usage 30.0 GB of 40.0 GB (automatic)\n"), out.toString())
    }

    @Test
    fun `xcode trim json reports the automatic quota mode and size`() {
        val gigabyte = 1_073_741_824L
        val live = FakeDerivedDataSource.derivedData("Live-hash", "$base/App.xcodeproj", 30 * gigabyte)
        val (derivedData, provisioning) = trimSetup(null, live, freeBytes = 100 * gigabyte)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("automatic", json.getValue("quotaMode").jsonPrimitive.content)
        assertEquals((130 * gigabyte / 4).toString(), json.getValue("quotaBytes").jsonPrimitive.content)
    }

    @Test
    fun `xcode trim says the automatic quota is unknown when the free space can't be read`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val (derivedData, provisioning) = trimSetup(null, orphan)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(derivedData.deleted.isEmpty())
        assertEquals("The automatic DerivedData quota couldn't be computed: the free disk space is unknown.\n", out.toString())
    }

    @Test
    fun `xcode trim says no quota is set and deletes nothing`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val (derivedData, provisioning) = trimSetup(50, orphan, mode = DerivedDataQuotaMode.NONE)

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(derivedData.deleted.isEmpty())
        assertTrue(out.toString().startsWith("No DerivedData quota is set"), out.toString())
    }

    @Test
    fun `xcode trim reports that the quota is still exceeded when only foreign folders remain`() {
        val gigabyte = 1_073_741_824L
        val other = FakeDerivedDataSource.derivedData("Other-hash", "/home/dev/projects/other/Other.xcodeproj", 20 * gigabyte)
        val (derivedData, provisioning) = trimSetup(5, other)
        derivedData.existingProjects = derivedData.existingProjects + "/home/dev/projects/other/Other.xcodeproj"

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(derivedData.deleted.isEmpty())
        assertEquals("usage 20.0 GB of 5.0 GB\nquota still exceeded\n", out.toString())
    }

    @Test
    fun `xcode trim json reports failed deletions and a missing quota`() {
        val gigabyte = 1_073_741_824L
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", 15 * gigabyte)
        val (derivedData, provisioning) = trimSetup(12, orphan)
        derivedData.failDeletionFor = setOf(orphan.path)

        val failedExit = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData).run(listOf("xcode", "trim", "--json"))
        val failure = jsonOut().getValue("failures").jsonArray.single().jsonObject
        out.clear()
        resourceLimits.settings = ResourceSettings(derivedDataQuotaGigabytes = 12, derivedDataQuotaMode = DerivedDataQuotaMode.NONE)
        val noQuotaExit = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData).run(listOf("xcode", "trim", "--json"))

        assertEquals(1, failedExit)
        assertEquals(orphan.path, failure.getValue("path").jsonPrimitive.content)
        assertEquals(0, noQuotaExit)
        assertEquals(JsonNull, jsonOut().getValue("quotaBytes"))
        assertEquals("none", jsonOut().getValue("quotaMode").jsonPrimitive.content)
    }

    @Test
    fun `xcode clean json reports failed deletions, and an inactive provider as text or JSON`() {
        val orphan = FakeDerivedDataSource.derivedData("Stuck-hash", "/home/dev/projects/gone/App.xcodeproj")
        val derivedData = FakeDerivedDataSource(existing = listOf(orphan), failDeletionFor = setOf(orphan.path))

        val failedExit = cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = derivedData).run(listOf("xcode", "clean", "--json"))
        val failure = jsonOut().getValue("failures").jsonArray.single().jsonObject
        out.clear()
        cli(repositoryExecutor()).run(listOf("xcode", "clean"))
        val inactive = out.toString()
        out.clear()
        cli(repositoryExecutor()).run(listOf("xcode", "clean", "--json"))

        assertEquals(1, failedExit)
        assertEquals("can't delete ${orphan.path}", failure.getValue("message").jsonPrimitive.content)
        assertEquals("The Xcode provider isn't active.\n", inactive)
        assertEquals(JsonPrimitive(false), jsonOut().getValue("active"))
    }

    @Test
    fun `xcode trim reports the provider is not active when not declared`() {
        resourceLimits.settings = ResourceSettings(derivedDataQuotaGigabytes = 5)

        val exitCode = cli(repositoryExecutor()).run(listOf("xcode", "trim"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("The Xcode provider isn't active.\n", out.toString())
    }

    @Test
    fun `clean with delete derived data removes worktrees and deletes their derived data`() {
        val mergedProject = "$merged/iosApp/iosApp.xcodeproj"
        val folder = FakeDerivedDataSource.derivedData("Merged-hash", mergedProject)
        val derivedData = FakeDerivedDataSource(
            existing = listOf(folder),
            existingProjects = setOf(mergedProject),
        )
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) {
                derivedData.existingProjects -= mergedProject
                Executor.ok(command)
            } else {
                null
            }
        }
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(executor, provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("clean", "--yes", "--delete-derived-data"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("removed $merged\n"), out.toString())
        assertTrue(out.contains("deleted DerivedData ${folder.path}\n"), out.toString())
        assertEquals(listOf(folder.path), derivedData.deleted)
    }

    @Test
    fun `clean with delete derived data reports the folders it couldn't delete or list`() {
        val mergedProject = "$merged/iosApp/iosApp.xcodeproj"
        val folder = FakeDerivedDataSource.derivedData("Merged-hash", mergedProject)
        val stuck = FakeDerivedDataSource(existing = listOf(folder), existingProjects = setOf(mergedProject), failDeletionFor = setOf(folder.path))
        val unlistable = FakeDerivedDataSource(existing = listOf(folder), existingProjects = setOf(mergedProject))
        fun removing(derivedData: FakeDerivedDataSource) = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) {
                derivedData.existingProjects -= mergedProject
                if (derivedData === unlistable) derivedData.onFolders = { throw java.io.IOException("DerivedData is unreadable") }
                Executor.ok(command)
            } else {
                null
            }
        }

        val stuckExit = cli(removing(stuck), provisioning = xcodeProvisioning(), derivedDataSource = stuck).run(listOf("clean", "--yes", "--delete-derived-data", "--json"))
        val stuckJson = out.toString()
        out.clear()
        val unlistableExit = cli(removing(unlistable), provisioning = xcodeProvisioning(), derivedDataSource = unlistable).run(listOf("clean", "--yes", "--delete-derived-data"))

        assertEquals(1, stuckExit)
        assertTrue(stuckJson.contains(folder.path) && stuckJson.contains("can't delete"), stuckJson)
        assertEquals(1, unlistableExit)
        assertTrue(err.contains("shogun: couldn't delete DerivedData: DerivedData is unreadable"), err.toString())
    }

    @Test
    fun `clean without delete derived data touches no derived data`() {
        val mergedProject = "$merged/iosApp/iosApp.xcodeproj"
        val folder = FakeDerivedDataSource.derivedData("Merged-hash", mergedProject)
        val derivedData = FakeDerivedDataSource(existing = listOf(folder))
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("clean", "--yes"))

        assertTrue(derivedData.deleted.isEmpty())
    }

    @Test
    fun `clean with delete derived data without yes lists orphans that would be deleted`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val derivedData = FakeDerivedDataSource(existing = listOf(orphan))
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider()))),
        )

        val exitCode = cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData)
            .run(listOf("clean", "--delete-derived-data"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("would delete orphaned DerivedData ${orphan.path}\n"), out.toString())
        assertTrue(derivedData.deleted.isEmpty())
    }

    @Test
    fun `new runs and approves the commands when the user answers yes`() {
        val executor = linkingExecutor()
        val trust = FakeRepositoryTrust()

        val exitCode = cli(executor, provisioning = linkingProvisioning, trust = trust, answer = "y").run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.calls.any { it.first == listOf("npm", "install") })
        assertTrue(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(err.contains("npm install"), err.toString())
    }

    @Test
    fun `new skips the commands when the user answers no or just presses Enter`() {
        listOf("n", "").forEach { answer ->
            out.clear()
            err.clear()
            val executor = linkingExecutor()
            val trust = FakeRepositoryTrust()

            val exitCode = cli(executor, provisioning = linkingProvisioning, trust = trust, answer = answer).run(listOf("new", "TASK-123"))

            assertEquals(0, exitCode, err.toString())
            assertFalse(executor.calls.any { it.first == listOf("npm", "install") })
            assertFalse(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
            assertTrue(err.contains("shogun trust"), err.toString())
        }
    }

    @Test
    fun `new skips the commands with a note when there is no console to ask on`() {
        val executor = linkingExecutor()

        val exitCode = cli(executor, provisioning = linkingProvisioning, answer = null).run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertFalse(executor.calls.any { it.first == listOf("npm", "install") })
        assertTrue(err.contains("skipped 1 post-creation command not approved on this machine"), err.toString())
        assertTrue(err.contains("shogun trust"), err.toString())
    }

    @Test
    fun `provision asks before running unapproved commands`() {
        val executor = linkingExecutor()
        val trust = FakeRepositoryTrust()

        val exitCode = cli(executor, provisioning = linkingProvisioning, workingDirectory = merged, trust = trust, answer = "yes")
            .run(listOf("provision"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.calls.any { it.first == listOf("npm", "install") })
        assertTrue(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    @Test
    fun `trust shows the commands and approves them with --yes`() {
        val trust = FakeRepositoryTrust()

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust).run(listOf("trust", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("npm install"), out.toString())
        assertTrue(out.contains("not approved on this machine"), out.toString())
        assertTrue(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    @Test
    fun `trust asks on a console and approves only on yes`() {
        val declined = FakeRepositoryTrust()
        cli(linkingExecutor(), provisioning = linkingProvisioning, trust = declined, answer = "n").run(listOf("trust"))
        assertFalse(declined.isApproved(base, RepositoryApprovalSubject(installCommands)))

        val accepted = FakeRepositoryTrust()
        cli(linkingExecutor(), provisioning = linkingProvisioning, trust = accepted, answer = "y").run(listOf("trust"))
        assertTrue(accepted.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    @Test
    fun `trust reports commands that are already approved`() {
        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, trust = approvedInstall).run(listOf("trust"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("approved on this machine") && !out.contains("not approved"), out.toString())
    }

    @Test
    fun `trust --revoke removes the approval`() {
        val trust = approvedInstall

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust).run(listOf("trust", "--revoke"))

        assertEquals(0, exitCode, err.toString())
        assertFalse(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    private val portProvisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(
            base to RepositoryProvisioning(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("PORT", "\${port}")))),
        ),
    )

    private val portSubject = RepositoryApprovalSubject(variables = listOf("PORT" to "\${port}"))

    private fun newWorktreeExecutor() = repositoryExecutor { command, _ ->
        if ("--git-dir" in command) Executor.ok(command, "$base/.git/worktrees/TASK-123\n$base/.git\n") else null
    }

    @Test
    fun `trust shows declared variables with their templates and asks to approve them`() {
        val trust = FakeRepositoryTrust()

        val exitCode = cli(linkingExecutor(), provisioning = portProvisioning, trust = trust, answer = "y").run(listOf("trust"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("Environment variables declared by $base:\n  PORT = \${port}\n"), out.toString())
        assertTrue(out.contains("not approved on this machine"), out.toString())
        assertTrue(err.contains("Approve them on this machine? [y/N]"), err.toString())
        assertTrue(trust.isApproved(base, portSubject))
    }

    @Test
    fun `trust json lists declared variables and the environment file`() {
        val exitCode = cli(linkingExecutor(), provisioning = portProvisioning).run(listOf("trust", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        val variable = json.getValue("env").jsonArray.single().jsonObject
        assertEquals("PORT", (variable.getValue("name") as JsonPrimitive).content)
        assertEquals("\${port}", (variable.getValue("template") as JsonPrimitive).content)
        assertEquals(JsonNull, json.getValue("envFile"))
        assertEquals(JsonPrimitive(false), json.getValue("approved"))
    }

    @Test
    fun `trust --yes approves the declared variables`() {
        val trust = FakeRepositoryTrust()

        cli(linkingExecutor(), provisioning = portProvisioning, trust = trust).run(listOf("trust", "--yes"))

        assertTrue(trust.isApproved(base, portSubject))
    }

    @Test
    fun `new prints declared variables before asking and answering no reserves no port`() {
        val exitCode = cli(newWorktreeExecutor(), provisioning = portProvisioning, answer = "n").run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        val printed = err.indexOf("  PORT = \${port}")
        assertTrue(printed >= 0 && printed < err.indexOf("Approve them on this machine? [y/N]"), err.toString())
        assertTrue(environmentStore.portsByAdminDirectory.values.none { it.containsKey("PORT") })
        assertTrue(err.contains("skipped environment variables not approved on this machine (PORT)"), err.toString())
    }

    @Test
    fun `new reserves the declared port once approved on the terminal`() {
        val trust = FakeRepositoryTrust()

        val exitCode = cli(newWorktreeExecutor(), provisioning = portProvisioning, trust = trust, answer = "y").run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(trust.isApproved(base, portSubject))
        assertTrue(environmentStore.readPorts("$base/.git/worktrees/TASK-123").containsKey("PORT"))
    }

    @Test
    fun `new json lists skipped variables and nothing when approved`() {
        cli(newWorktreeExecutor(), provisioning = portProvisioning, answer = "y").run(listOf("new", "TASK-123", "--json"))
        assertEquals(listOf("PORT"), jsonOut().strings("skippedVariables"))
        out.clear()

        cli(newWorktreeExecutor(), provisioning = portProvisioning, trust = FakeRepositoryTrust(mapOf(base to portSubject)))
            .run(listOf("new", "TASK-456", "--json"))
        assertEquals(emptyList(), jsonOut().strings("skippedPostCreateCommands"))
        assertEquals(emptyList(), jsonOut().strings("skippedVariables"))
    }

    @Test
    fun `trust says so when the repository declares no commands`() {
        val exitCode = cli(linkingExecutor()).run(listOf("trust"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("declares no post-creation commands"), out.toString())
    }

    @Test
    fun `trust rejects an unknown option and combining yes with revoke`() {
        assertEquals(2, cli(linkingExecutor()).run(listOf("trust", "--bogus")))
        assertEquals(2, cli(linkingExecutor()).run(listOf("trust", "--yes", "--revoke")))
    }

    private val emulatorProvisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
    )

    private fun executorWithAdminDirectories(extra: (List<String>, String?) -> CommandResult? = { _, _ -> null }) =
        repositoryExecutor { command, directory ->
            extra(command, directory) ?: if ("--git-dir" in command) {
                val admin = if (directory == merged) "$base/.git/worktrees/TASK-1" else "$base/.git"
                Executor.ok(command, "$admin\n$base/.git\n")
            } else {
                null
            }
        }

    @Test
    fun `open in herdr opens the worktree with its environment and the default agent`() {
        val herdr = FakeHerdrClient()
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(
                base to RepositoryProvisioning(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("APP", "app")))),
            ),
        )

        val trust = FakeRepositoryTrust(mapOf(base to RepositoryApprovalSubject(variables = listOf("APP" to "app"))))

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, herdr = herdr, trust = trust)
            .run(listOf("open", "TASK-1", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("opened $merged in Herdr with Claude (pane w1:p2)\n", out.toString())
        assertEquals(listOf(Triple(base, merged, "TASK-1")), herdr.opened)
        assertEquals(listOf(FakeHerdrClient.Split("w1:p1", merged, listOf("APP" to "app"))), herdr.splits)
        assertEquals(listOf("w1:p2" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "claude -n main-repo-task-1")), herdr.ran)
    }

    @Test
    fun `open without a runner flag uses Herdr when nothing is chosen`() {
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), herdr = herdr, orca = FakeOrcaClient()).run(listOf("open", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("opened $merged in Herdr with Claude (pane w1:p1)\n", out.toString())
    }

    @Test
    fun `open without a runner flag uses the chosen runner`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), herdr = herdr, orca = orca, runner = FakeToolPreferenceRepository(runner = RunnerId.ORCA)).run(listOf("open", "TASK-1", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("\"orca\":\"started-agent\""), out.toString())
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `open in herdr focuses the live agent of a worktree herdr already has open`() {
        val herdr = FakeHerdrClient(alreadyOpen = setOf(merged), panes = listOf(HerdrPane("w1:p1", "w1", merged, agent = "claude", agentStatus = "idle")))

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "feature/TASK-1", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("focused $merged in Herdr (already open, pane w1:p1)\n", out.toString())
        assertEquals(listOf("w1:p1"), herdr.focusedAgents)
        assertTrue(herdr.ran.isEmpty())
    }

    @Test
    fun `open in orca opens a terminal with the environment and the named agent`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(
                base to RepositoryProvisioning(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("APP", "app")))),
            ),
        )
        val trust = FakeRepositoryTrust(mapOf(base to RepositoryApprovalSubject(variables = listOf("APP" to "app"))))

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, orca = orca, trust = trust)
            .run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("opened $merged in Orca with Claude (terminal term_1)\n", out.toString())
        val command = if (HostOs.current() == HostOs.WINDOWS) "\$env:APP = 'app'; claude -n main-repo-task-1" else "env 'APP=app' claude -n main-repo-task-1"
        assertEquals(FakeOrcaClient.Created(merged, "main-repo-task-1", command, true), orca.created.single())
    }

    @Test
    fun `open in orca syncs the worktree's status and comment in Orca`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), psRows = listOf(OrcaWorktree(merged, false, comment = "", workspaceStatus = "in-progress")))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        val (path, update) = orca.updates.single()
        assertEquals(merged, path)
        assertEquals("completed", update.workspaceStatus)
        assertEquals("ShogunAi: merged into main", update.comment)
    }

    @Test
    fun `open in orca warns when Orca rejects the update and still succeeds`() {
        val failure = WorktreeError.OrcaCommandFailed(listOf("orca"), "selector_not_found")
        val orca = FakeOrcaClient(
            repos = listOf(OrcaRepo("r1", base)),
            psRows = listOf(OrcaWorktree(merged, false, comment = "", workspaceStatus = "in-progress")),
            updateFailures = mapOf(merged to failure),
        )

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("shogun: couldn't update $merged in Orca: selector_not_found\n", err.toString())
        assertEquals("opened $merged in Orca with Claude (terminal term_1)\n", out.toString())
    }

    @Test
    fun `open in orca leaves a worktree Orca doesn't list alone`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)))

        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca")), err.toString())
        assertTrue(orca.updates.isEmpty())
        assertEquals("", err.toString())
    }

    @Test
    fun `orca sync updates the named worktree's card and says so`() {
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(merged, false, comment = "", workspaceStatus = "in-review")))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("orca", "sync", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("updated $merged in Orca\n", out.toString())
        assertEquals("completed", orca.updates.single().second.workspaceStatus)
    }

    @Test
    fun `orca sync without a target updates every worktree whose card is behind`() {
        val inStep = OrcaWorktree(merged, false, comment = "ShogunAi: merged into main", workspaceStatus = "completed")
        val orca = FakeOrcaClient(psRows = listOf(inStep, OrcaWorktree(dirty, false, comment = "", workspaceStatus = "todo")))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("orca", "sync"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("updated $dirty in Orca\n", out.toString())
        assertEquals(listOf(dirty), orca.updates.map { it.first })
    }

    @Test
    fun `orca sync says when Orca isn't running and starts nothing`() {
        val orca = FakeOrcaClient(running = false, psRows = listOf(OrcaWorktree(merged, false, comment = "")))

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("orca", "sync", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: Orca isn't running, so its board wasn't updated\n", err.toString())
        assertTrue(orca.updates.isEmpty())
        assertEquals(0, orca.starts)
    }

    @Test
    fun `orca sync fails when an update fails and reports it in JSON`() {
        val orca = FakeOrcaClient(
            psRows = listOf(OrcaWorktree(merged, false, comment = "")),
            updateFailures = mapOf(merged to WorktreeError.OrcaCommandFailed(listOf("orca"), "selector_not_found")),
        )

        val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("orca", "sync", "TASK-1", "--json"))

        assertEquals(1, exitCode)
        assertEquals("""{"orcaRunning":true,"updated":[],"failures":[{"path":"$merged","message":"selector_not_found"}]}""" + "\n", out.toString())
        assertEquals("shogun: couldn't update $merged in Orca: selector_not_found\n", err.toString())
    }

    @Test
    fun `orca sync in JSON says when Orca isn't running`() {
        val exitCode = cli(repositoryExecutor(), orca = FakeOrcaClient(running = false)).run(listOf("orca", "sync", "--json"))

        assertEquals(1, exitCode)
        assertEquals("""{"orcaRunning":false,"updated":[],"failures":[]}""" + "\n", out.toString())
    }

    @Test
    fun `open in orca shows the worktree's running emulator and reports it`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
        )
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("opened $merged in Orca with Claude (terminal term_1), with emulator-5556 in its emulator view\n", out.toString())
        assertEquals(listOf("attach:$merged:emulator-5556", "create:$merged"), orca.events)

        out.clear()
        val again = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))
        assertEquals(0, cli(executorWithAdminDirectories(), provisioning = provisioning, orca = again).run(listOf("open", "TASK-1", "--orca", "--json")))
        assertEquals("emulator-5556", Json.parseToJsonElement(out.toString()).jsonObject["emulator"]?.jsonPrimitive?.content)
    }

    @Test
    fun `open in orca shows the worktree's booted simulator and reports it`() {
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("ios-simulator" to "SIM-MERGED")
        appleSimulators.addExisting("SIM-MERGED", "ShogunAi · main-repo · TASK-1", SimulatorState.BOOTED)
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
        )
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, orca = orca).run(listOf("open", "TASK-1", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("SIM-MERGED", json["simulator"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, json["emulator"])
        assertEquals("false", json["devicesSkipped"]?.jsonPrimitive?.content)
        assertEquals(listOf("attach:$merged:SIM-MERGED", "create:$merged"), orca.events)
    }

    @Test
    fun `open in orca with the emulator and the simulator both running shows neither and says why`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("ios-simulator" to "SIM-MERGED")
        appleSimulators.addExisting("SIM-MERGED", "ShogunAi · main-repo · TASK-1", SimulatorState.BOOTED)
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(
                base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider(), iosSimulator = IosSimulatorProvider())),
            ),
        )
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("opened $merged in Orca with Claude (terminal term_1)\n", out.toString())
        assertTrue(err.contains("shogun: didn't show $merged's devices in Orca: its emulator and simulator are both running"), err.toString())
        assertTrue(orca.attachedEmulators.isEmpty())
    }

    @Test
    fun `open in orca shows the held physical device in place of the running emulator`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        val pixel = app.luxion.shogunai.domain.model.PhysicalDevice(
            app.luxion.shogunai.domain.model.DevicePlatform.ANDROID, "3A281FDJH000AB", "3A281FDJH000AB", app.luxion.shogunai.domain.model.DeviceConnection.USB, model = "Pixel 8",
        )
        physicalDevices.connected = listOf(pixel)
        deviceInventory.devices = listOf(app.luxion.shogunai.domain.model.RecordedDevice(pixel.id, pixel.platform, model = "Pixel 8", lastSeen = 0))
        deviceLeases.leases = app.luxion.shogunai.domain.model.DeviceLeases(
            listOf(app.luxion.shogunai.domain.model.PhysicalDeviceLease(pixel.id, pixel.platform, "$base/.git/worktrees/TASK-1", merged, 0, now.toEpochMilli())),
        )
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
        )
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))

        val text = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(merged, false))))
        assertEquals(0, cli(executorWithAdminDirectories(), provisioning = provisioning, orca = text).run(listOf("open", "TASK-1", "--orca")), err.toString())
        assertEquals("opened $merged in Orca with Claude (terminal term_1), with 3A281FDJH000AB in its emulator view\n", out.toString())
        out.clear()

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, orca = orca).run(listOf("open", "TASK-1", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("3A281FDJH000AB", json["physicalDevice"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, json["emulator"])
        assertEquals(listOf("attach:$merged:3A281FDJH000AB", "create:$merged"), orca.events)
        assertTrue(androidSdk.stopped.isEmpty())
    }

    @Test
    fun `open in orca without a running emulator reports a null emulator`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)))

        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca", "--json")), err.toString())

        assertEquals(JsonNull, Json.parseToJsonElement(out.toString()).jsonObject["emulator"])
        assertTrue(orca.attachedEmulators.isEmpty())
    }

    @Test
    fun `open in orca reports the started agent and its session as json`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)))
        val sessions = FakeClaudeSessionRegistry(started = orca::startedClaudeSessions)

        val exitCode = cli(repositoryExecutor(), orca = orca, claudeSessions = sessions).run(listOf("open", "TASK-1", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("started-agent", json["orca"]?.jsonPrimitive?.content)
        assertEquals("term_1", json["terminal"]?.jsonPrimitive?.content)
        assertEquals("main-repo-task-1", json["session_name"]?.jsonPrimitive?.content)
        assertEquals(merged, json["path"]?.jsonPrimitive?.content)
        assertEquals(listOf("r1"), orca.shownExternal)
    }

    @Test
    fun `open in orca focuses the live agent and names its session`() {
        val orca = FakeOrcaClient(
            repos = listOf(OrcaRepo("r1", base)),
            terminals = mapOf(merged to listOf(OrcaTerminal("term_9", merged))),
            agents = mapOf("term_9" to "claude"),
        )
        val sessions = FakeClaudeSessionRegistry(listOf(ClaudeSession(42, merged, "main-repo-task-1")))

        val exitCode = cli(repositoryExecutor(), orca = orca, claudeSessions = sessions).run(listOf("open", "TASK-1", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("focused", json["orca"]?.jsonPrimitive?.content)
        assertEquals("main-repo-task-1", json["session_name"]?.jsonPrimitive?.content)
        assertTrue(orca.created.isEmpty())
    }

    @Test
    fun `open in orca without orca installed names onorca dev and exits with 1`() {
        val exitCode = cli(repositoryExecutor(), orca = FakeOrcaClient(installed = false)).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.contains("Orca isn't installed"), err.toString())
        assertTrue(err.contains("onorca.dev"), err.toString())
    }

    @Test
    fun `open in orca that doesn't start, fails a command or misses the agent exits with 1`() {
        listOf(
            FakeOrcaClient(running = false, startsWhenOpened = false) to "Orca didn't start",
            FakeOrcaClient(failure = WorktreeError.OrcaCommandFailed(listOf("orca"), "runtime_unavailable")) to "runtime_unavailable",
            FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), startsAgents = false) to "didn't start in Orca terminal term_1",
        ).forEach { (orca, message) ->
            err.clear()
            val exitCode = cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca"))

            assertEquals(1, exitCode, message)
            assertTrue(err.contains(message), err.toString())
        }
    }

    @Test
    fun `open with both herdr and orca is a usage error that opens nothing`() {
        val orca = FakeOrcaClient()
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), orca = orca, herdr = herdr).run(listOf("open", "TASK-1", "--herdr", "--orca"))

        assertEquals(2, exitCode)
        assertTrue(orca.created.isEmpty())
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `open help mentions orca`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("open", "--help"))

        assertEquals(0, exitCode)
        assertTrue(out.contains("--orca"), out.toString())
    }

    @Test
    fun `open in herdr starts the agent again in a workspace left without one`() {
        val herdr = FakeHerdrClient()
        val run = { cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr")) }

        assertEquals(0, run(), err.toString())
        herdr.quitAgent("w1:p1")
        assertEquals(0, run(), err.toString())
        assertEquals(0, run(), err.toString())

        assertEquals(
            "opened $merged in Herdr with Claude (pane w1:p1)\n" +
                "started Claude in $merged's open Herdr workspace (pane w1:p1)\n" +
                "focused $merged in Herdr (already open, pane w1:p1)\n",
            out.toString(),
        )
        assertEquals(listOf("w1:p1" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "claude -n main-repo-task-1"), "w1:p1" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "claude -n main-repo-task-1")), herdr.ran)
        assertTrue(herdr.splits.isEmpty())
        assertTrue(herdr.closed.isEmpty())
    }

    @Test
    fun `open in herdr fails when the agent doesn't start`() {
        val herdr = FakeHerdrClient(startsAgents = false)

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.contains("didn't start in Herdr pane w1:p1"), err.toString())
        assertTrue(err.contains("`claude -n main-repo-task-1`"), err.toString())
    }

    @Test
    fun `open in herdr runs the agent named with --agent`() {
        val herdr = FakeHerdrClient()
        val codex = AgentLaunchConfig(name = "Codex", agentCommand = "codex", useHeadroom = false)
        val withCodex = project.copy(config = project.config.copy(additionalAgents = listOf(codex)))

        val exitCode = cli(repositoryExecutor(), projects = listOf(withCodex), herdr = herdr)
            .run(listOf("open", "TASK-1", "--herdr", "--agent", "codex"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("w1:p1" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "codex")), herdr.ran)
    }

    @Test
    fun `open in herdr refuses an unknown agent and lists the project's agents`() {
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr", "--agent", "missing"))

        assertEquals(2, exitCode)
        assertEquals("shogun: no agent named 'missing'; this project's agents are Claude\n", err.toString())
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `open in herdr accepts the main worktree`() {
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", base, "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(Triple(base, base, "main-repo")), herdr.opened)
    }

    @Test
    fun `open in herdr prints json`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            Json.parseToJsonElement("""{"path": "$merged", "branch": "feature/TASK-1", "herdr": "opened", "pane_id": "w1:p1", "agent": "Claude", "session_name": null}"""),
            Json.parseToJsonElement(out.toString()),
        )
    }

    @Test
    fun `open in herdr prints the focused agent and its pane in json`() {
        val herdr = FakeHerdrClient(alreadyOpen = setOf(merged), panes = listOf(HerdrPane("w1:p3", "w1", merged, agent = "claude", agentStatus = "working")))

        cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr", "--json"))

        val result = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals(JsonPrimitive("focused"), result.getValue("herdr"))
        assertEquals(JsonPrimitive("w1:p3"), result.getValue("pane_id"))
        assertEquals(JsonPrimitive("claude"), result.getValue("agent"))
    }

    @Test
    fun `open in herdr prints started-agent in json`() {
        val herdr = FakeHerdrClient(alreadyOpen = setOf(merged))

        cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(
            Json.parseToJsonElement("""{"path": "$merged", "branch": "feature/TASK-1", "herdr": "started-agent", "pane_id": "w1:p1", "agent": "Claude", "session_name": null}"""),
            Json.parseToJsonElement(out.toString()),
        )
    }

    @Test
    fun `open in herdr names the Claude session and reports it`() {
        val herdr = FakeHerdrClient()
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        val exitCode = cli(repositoryExecutor(), herdr = herdr, claudeSessions = sessions).run(listOf("open", "TASK-1", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("w1:p1" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "claude -n main-repo-task-1")), herdr.ran)
        assertEquals("opened $merged in Herdr with Claude (pane w1:p1) as session main-repo-task-1\n", out.toString())
    }

    @Test
    fun `open in herdr prints the session name in json`() {
        val herdr = FakeHerdrClient()
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        cli(repositoryExecutor(), herdr = herdr, claudeSessions = sessions).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(
            Json.parseToJsonElement("""{"path": "$merged", "branch": "feature/TASK-1", "herdr": "opened", "pane_id": "w1:p1", "agent": "Claude", "session_name": "main-repo-task-1"}"""),
            Json.parseToJsonElement(out.toString()),
        )
    }

    @Test
    fun `open in herdr reports the session of an agent that was already open`() {
        val herdr = FakeHerdrClient(alreadyOpen = setOf(merged), panes = listOf(HerdrPane("w1:p3", "w1", merged, agent = "claude", agentStatus = "working")))
        val sessions = FakeClaudeSessionRegistry(listOf(ClaudeSession(4242, merged, "task-1-1a")))

        cli(repositoryExecutor(), herdr = herdr, claudeSessions = sessions).run(listOf("open", "TASK-1", "--herdr", "--json"))

        val result = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals(JsonPrimitive("focused"), result.getValue("herdr"))
        assertEquals(JsonPrimitive("task-1-1a"), result.getValue("session_name"))
    }

    @Test
    fun `open in herdr leaves a non Claude agent unnamed`() {
        val herdr = FakeHerdrClient()
        val codex = AgentLaunchConfig(name = "Codex", agentCommand = "codex", useHeadroom = false)
        val withCodex = project.copy(config = project.config.copy(additionalAgents = listOf(codex)))
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        cli(repositoryExecutor(), projects = listOf(withCodex), herdr = herdr, claudeSessions = sessions)
            .run(listOf("open", "TASK-1", "--herdr", "--agent", "codex", "--json"))

        assertEquals(listOf("w1:p1" to typedInHerdr("/home/dev/projects/worktrees/TASK-1", "codex")), herdr.ran)
        assertEquals(JsonNull, Json.parseToJsonElement(out.toString()).jsonObject.getValue("session_name"))
    }

    @Test
    fun `open in herdr fails with an unknown target`() {
        val herdr = FakeHerdrClient()

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-404", "--herdr"))

        assertEquals(1, exitCode)
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `open in herdr says when herdr isn't installed`() {
        val herdr = FakeHerdrClient(failure = WorktreeError.HerdrNotInstalled)

        val exitCode = cli(repositoryExecutor(), herdr = herdr).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.contains("https://herdr.dev"), err.toString())
    }

    @Test
    fun `remove by task id removes a clean worktree, keeps its branch and stops its emulator`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        val executor = executorWithAdminDirectories()

        val exitCode = cli(executor, provisioning = emulatorProvisioning).run(listOf("remove", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("removed $merged\nstopped emulator emulator-5556\n", out.toString())
        assertTrue(executor.ran("git", "worktree", "remove", merged))
        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "branch") })
        assertEquals(listOf("emulator-5556"), androidSdk.stopped)
    }

    @Test
    fun `remove deletes the worktree's AVDs and lists them in its JSON`() {
        androidSdk.clones[merged] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-1")

        val exitCode = cli(executorWithAdminDirectories(), provisioning = emulatorProvisioning).run(listOf("remove", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("removed $merged\ndeleted AVD Medium_Phone_API_35__shogun_TASK-1\n", out.toString())
        out.clear()

        androidSdk.clones[merged] = mutableSetOf("Medium_Phone_API_35__shogun_TASK-1")
        cli(executorWithAdminDirectories(), provisioning = emulatorProvisioning).run(listOf("remove", "TASK-1", "--json"))

        val providers = Json.parseToJsonElement(out.toString()).jsonObject.getValue("providers").jsonObject
        assertEquals(listOf("Medium_Phone_API_35__shogun_TASK-1"), providers.getValue("avdsDeleted").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `hook orca archive stops the worktree's emulator and leaves the worktree and branch to Orca`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        val executor = executorWithAdminDirectories()

        val exitCode = cli(executor, provisioning = emulatorProvisioning, environment = mapOf("ORCA_WORKTREE_PATH" to merged))
            .run(listOf("hook", "orca", "archive"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("stopped emulator emulator-5556\n", out.toString())
        assertEquals(listOf("emulator-5556"), androidSdk.stopped)
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "branch") })
    }

    @Test
    fun `hook orca archive reports a simulator that fails to stop and still exits with 0`() {
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("ios-simulator" to "SIM-MERGED")
        appleSimulators.addExisting("SIM-MERGED", "ShogunAi · main-repo · TASK-1", SimulatorState.BOOTED)
        appleSimulators.shutdownFailure = IllegalStateException("simctl is busy")
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
        )

        val exitCode = cli(executorWithAdminDirectories(), provisioning = provisioning, environment = mapOf("ORCA_WORKTREE_PATH" to merged))
            .run(listOf("hook", "orca", "archive"))

        assertEquals(0, exitCode)
        assertTrue(err.contains("couldn't stop the simulator SIM-MERGED: simctl is busy"), err.toString())
    }

    @Test
    fun `hook orca archive for a path that isn't a worktree says so and exits with 0`() {
        val exitCode = cli(repositoryExecutor(), environment = mapOf("ORCA_WORKTREE_PATH" to "$worktreesRoot/gone"))
            .run(listOf("hook", "orca", "archive"))

        assertEquals(0, exitCode)
        assertTrue(err.contains("couldn't free what ShogunAi holds for $worktreesRoot/gone"), err.toString())
    }

    @Test
    fun `remove by path and by branch resolve the same worktree`() {
        listOf(merged, "feature/TASK-1").forEach { target ->
            val executor = repositoryExecutor()

            val exitCode = cli(executor).run(listOf("remove", target))

            assertEquals(0, exitCode, err.toString())
            assertTrue(executor.ran("git", "worktree", "remove", merged), target)
        }
    }

    @Test
    fun `remove refuses a worktree with changes and suggests force`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) {
                Executor.fail(command, "fatal: '$merged' contains modified or untracked files, use --force to delete it")
            } else {
                null
            }
        }

        val exitCode = cli(executor, provisioning = emulatorProvisioning).run(listOf("remove", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: $merged has uncommitted or untracked changes; use --force to remove it anyway\n", err.toString())
        assertEquals("", out.toString())
        assertTrue(androidSdk.stopped.isEmpty())
    }

    @Test
    fun `remove refuses a locked worktree and suggests force`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) {
                Executor.fail(command, "fatal: cannot remove a locked working tree, lock reason: orca-create-preparation:v1\nuse 'remove -f -f' to override or unlock first")
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("remove", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: $merged is locked (orca-create-preparation:v1); use --force to remove it anyway\n", err.toString())
        assertEquals("", out.toString())
    }

    @Test
    fun `remove refuses a worktree locked without a reason`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) {
                Executor.fail(command, "fatal: cannot remove a locked working tree;\nuse 'remove -f -f' to override or unlock first")
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("remove", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: $merged is locked; use --force to remove it anyway\n", err.toString())
    }

    @Test
    fun `remove with force passes force to git`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("remove", "TASK-1", "--force"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.ran("git", "worktree", "remove", "--force", merged))
    }

    @Test
    fun `remove refuses a worktree with a running agent unless forced`() {
        val executor = agentRunningIn(merged)

        val exitCode = cli(executor).run(listOf("remove", "TASK-1"))

        assertEquals(1, exitCode)
        assertEquals("shogun: claude is running in $merged; use --force to remove it anyway\n", err.toString())
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
        err.clear()

        assertEquals(0, cli(executor).run(listOf("remove", "TASK-1", "--force")), err.toString())
        assertTrue(executor.ran("git", "worktree", "remove", "--force", merged))
    }

    @Test
    fun `remove with delete-branch deletes a merged branch`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("remove", "TASK-1", "--delete-branch"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("removed $merged\ndeleted branch feature/TASK-1\n", out.toString())
        assertTrue(executor.ran("git", "branch", "-D", "--", "feature/TASK-1"))
    }

    @Test
    fun `remove with delete-branch keeps a branch that isn't merged`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "merge-base")) Executor.fail(command) else null
        }

        val exitCode = cli(executor).run(listOf("remove", "TASK-1", "--delete-branch"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("removed $merged\nkept branch feature/TASK-1 (not merged into its base or the main branch)\n", out.toString())
        assertFalse(executor.ran("git", "branch", "-D", "--", "feature/TASK-1"))
    }

    @Test
    fun `remove with force-delete-branch deletes a branch that isn't merged`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "merge-base")) Executor.fail(command) else null
        }

        val exitCode = cli(executor).run(listOf("remove", "TASK-1", "--force-delete-branch"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("removed $merged\ndeleted branch feature/TASK-1\n", out.toString())
        assertTrue(executor.ran("git", "branch", "-D", "--", "feature/TASK-1"))
    }

    @Test
    fun `remove json says why the branch was kept`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(2) == listOf("git", "merge-base")) Executor.fail(command) else null
        }

        val exitCode = cli(executor).run(listOf("remove", "TASK-1", "--delete-branch", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(JsonNull, json.getValue("branchDeleted"))
        assertEquals("not merged into its base or the main branch", (json.getValue("branchKeptReason") as JsonPrimitive).content)
    }

    @Test
    fun `remove fails without removing anything for an unknown target or the main worktree`() {
        val executor = repositoryExecutor()

        assertEquals(1, cli(executor).run(listOf("remove", "TASK-99")))
        assertEquals("shogun: No worktree matches \"TASK-99\"\n", err.toString())
        err.clear()

        assertEquals(1, cli(executor).run(listOf("remove", base)))
        assertTrue(err.contains("is the main worktree"), err.toString())
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `remove lists the candidates when the target is ambiguous`() {
        val twin = "$worktreesRoot/TASK-2"
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, porcelain + "\n\nworktree $twin\nHEAD 4444444444444444444444444444444444444444\nbranch refs/heads/feature/TASK-1\n")
            } else {
                null
            }
        }

        val exitCode = cli(executor).run(listOf("remove", "feature/TASK-1"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("  $merged\n") && err.contains("  $twin\n"), err.toString())
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `repair re-links the worktrees that moved with the worktrees folder`() {
        val moved = "/home/dev/old-place/TASK-1"
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, porcelain.replace(merged, moved))
            } else {
                null
            }
        }
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("repair"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("repaired $merged\n", out.toString())
        assertTrue(executor.ran("git", "worktree", "repair", merged))
    }

    @Test
    fun `repair without a project has no worktrees folder to repair into`() {
        val exitCode = cli(repositoryExecutor(), projects = emptyList()).run(listOf("repair"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("has no ShogunAi project"), err.toString())
    }

    @Test
    fun `repair says so when nothing moved`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("repair"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("Nothing to repair.\n", out.toString())
    }

    private fun jsonOut(): kotlinx.serialization.json.JsonObject {
        val text = out.toString()
        assertTrue(text.endsWith("\n") && text.trimEnd('\n').lines().size == 1, text)
        return Json.parseToJsonElement(text).jsonObject
    }

    private fun kotlinx.serialization.json.JsonObject.strings(key: String) = getValue(key).jsonArray.map { (it as JsonPrimitive).content }

    @Test
    fun `new json reports the worktree and lists the unapproved commands without asking`() {
        val executor = linkingExecutor()

        val exitCode = cli(executor, provisioning = linkingProvisioning, answer = "y").run(listOf("new", "TASK-123", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("path", "branch", "created", "skippedPostCreateCommands", "skippedVariables", "postCreateFailure", "skippedLinks", "pods"), json.keys)
        assertEquals("$worktreesRoot/TASK-123", (json.getValue("path") as JsonPrimitive).content)
        assertEquals("feature/TASK-123", (json.getValue("branch") as JsonPrimitive).content)
        assertEquals(JsonPrimitive(true), json.getValue("created"))
        assertEquals(listOf("npm", "install"), json.getValue("skippedPostCreateCommands").jsonArray.single().jsonArray.map { (it as JsonPrimitive).content })
        assertEquals(JsonNull, json.getValue("postCreateFailure"))
        assertFalse(executor.calls.any { it.first.first() == "npm" })
        assertFalse(err.contains("Approve them"), err.toString())
    }

    @Test
    fun `new keeps the path alone on stdout and names only the pods that need pod install on stderr`() {
        val exitCode = cli(podsExecutor(), provisioning = podsProvisioning, fileManager = podsFileManager("$worktreesRoot/TASK-123"))
            .run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertFalse(err.contains("iosApp"), err.toString())
        assertTrue(err.contains("shogun: macApp/Pods: pod install needed (the base has no pods)"), err.toString())
    }

    @Test
    fun `new says nothing about pods when every pod folder was cloned`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.lastOrNull() == ":(glob)**/Podfile.lock") Executor.ok(command, "iosApp/Podfile.lock\u0000") else null
        }

        assertEquals(0, cli(executor, provisioning = podsProvisioning, fileManager = podsFileManager("$worktreesRoot/TASK-123")).run(listOf("new", "TASK-123")), err.toString())

        assertTrue(executor.ran("cp", "-c", "-R", "$base/iosApp/Pods", "$worktreesRoot/TASK-123/iosApp/Pods"))
        assertFalse(err.contains("Pods"), err.toString())
    }

    @Test
    fun `new says when the pods couldn't be prepared`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.lastOrNull() == ":(glob)**/Podfile.lock") throw CommandExecutionException(command, IllegalStateException("git is missing")) else null
        }

        assertEquals(0, cli(executor, provisioning = podsProvisioning, fileManager = podsFileManager("$worktreesRoot/TASK-123")).run(listOf("new", "TASK-123")), err.toString())

        assertTrue(err.contains("shogun: couldn't prepare the pods: "), err.toString())
    }

    @Test
    fun `new json is accepted before the task id too`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("new", "--json", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123", (jsonOut().getValue("path") as JsonPrimitive).content)
    }

    @Test
    fun `new json still prints the object when a post-creation command fails`() {
        val executor = linkingExecutor { Executor.fail(it, stderr = "ENOTFOUND", exitCode = 2) }

        val exitCode = cli(executor, provisioning = linkingProvisioning, trust = approvedInstall).run(listOf("new", "TASK-123", "--json"))

        assertEquals(1, exitCode)
        val json = jsonOut()
        assertEquals("$worktreesRoot/TASK-123", (json.getValue("path") as JsonPrimitive).content)
        val failure = json.getValue("postCreateFailure").jsonObject
        assertEquals(setOf("command", "exitCode", "stderr"), failure.keys)
        assertEquals(listOf("npm", "install"), failure.strings("command"))
        assertEquals(JsonPrimitive(2), failure.getValue("exitCode"))
        assertEquals("ENOTFOUND", (failure.getValue("stderr") as JsonPrimitive).content)
    }

    @Test
    fun `provision json lists the copied and linked files`() {
        val executor = linkingExecutor()
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$base/token.txt"))

        val exitCode = cli(executor, provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged, trust = approvedInstall)
            .run(listOf("provision", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(
            setOf(
                "path", "copied", "linked", "copiedInsteadOfLinking", "skippedPostCreateCommands", "skippedVariables",
                "postCreateFailure", "removed", "skippedLinks", "pods",
            ),
            json.keys,
        )
        assertEquals(merged, (json.getValue("path") as JsonPrimitive).content)
        assertEquals(listOf("local.properties", ".env"), json.strings("copied"))
        assertEquals(listOf("token.txt"), json.strings("linked"))
        assertEquals(emptyList(), json.strings("copiedInsteadOfLinking"))
        assertTrue(executor.ran("npm", "install"))
    }

    private val podsProvisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider(cocoaPods = true)))),
    )

    private fun podsExecutor() = repositoryExecutor { command, _ ->
        when {
            command.lastOrNull() == ":(glob)**/Podfile.lock" -> Executor.ok(command, "iosApp/Podfile.lock\u0000macApp/Podfile.lock\u0000")
            else -> null
        }
    }

    private fun podsFileManager(worktree: String) = FakeFileManager(existing = listOf(base, "$base/local.properties", "$base/iosApp/Pods/Manifest.lock")).also {
        it.contents["$base/iosApp/Pods/Manifest.lock"] = "PODFILE CHECKSUM: abc"
        it.contents["$worktree/iosApp/Podfile.lock"] = "PODFILE CHECKSUM: abc"
    }

    @Test
    fun `provision clones matching pods and names only the folders that need pod install`() {
        val executor = podsExecutor()

        val exitCode = cli(executor, provisioning = podsProvisioning, fileManager = podsFileManager(merged), workingDirectory = merged)
            .run(listOf("provision"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(executor.ran("cp", "-c", "-R", "$base/iosApp/Pods", "$merged/iosApp/Pods"))
        assertFalse(out.contains("iosApp/Pods"), out.toString())
        assertTrue(out.contains("macApp/Pods: pod install needed (the base has no pods)\n"), out.toString())
    }

    @Test
    fun `provision names pods that differ from the base and pods that couldn't be cloned`() {
        val executor = repositoryExecutor { command, _ ->
            when {
                command.lastOrNull() == ":(glob)**/Podfile.lock" -> Executor.ok(command, "iosApp/Podfile.lock\u0000macApp/Podfile.lock\u0000")
                command.firstOrNull() == "cp" -> Executor.fail(command, "cp: clone failed")
                else -> null
            }
        }
        val fileManager = podsFileManager(merged).also {
            it.writeText("$base/macApp/Pods/Manifest.lock", "PODFILE CHECKSUM: old")
            it.contents["$merged/macApp/Podfile.lock"] = "PODFILE CHECKSUM: new"
        }

        val exitCode = cli(executor, provisioning = podsProvisioning, fileManager = fileManager, workingDirectory = merged).run(listOf("provision"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("iosApp/Pods: pod install needed (the base's pods couldn't be cloned)"), out.toString())
        assertTrue(out.contains("macApp/Pods: pod install needed (the base's pods differ from Podfile.lock)"), out.toString())
    }

    @Test
    fun `provision json reports the pods`() {
        cli(podsExecutor(), provisioning = podsProvisioning, fileManager = podsFileManager(merged), workingDirectory = merged)
            .run(listOf("provision", "--json"))

        val pods = jsonOut().getValue("pods").jsonObject
        assertEquals(listOf("iosApp"), pods.strings("cloned"))
        val needed = pods.getValue("installNeeded").jsonArray.single().jsonObject
        assertEquals("macApp", needed.getValue("folder").jsonPrimitive.content)
        assertEquals("base-has-no-pods", needed.getValue("reason").jsonPrimitive.content)
        assertEquals(JsonNull, pods.getValue("error"))
    }

    @Test
    fun `provision without the cocoapods option reports no pods`() {
        val executor = podsExecutor()

        cli(executor, fileManager = podsFileManager(merged), workingDirectory = merged).run(listOf("provision", "--json"))

        val pods = jsonOut().getValue("pods").jsonObject
        assertEquals(emptyList(), pods.strings("cloned"))
        assertFalse(executor.ran("git", "ls-files", "-z", "--", ":(glob)**/Podfile.lock"))
    }

    private val keysProject = listOf(project.copy(config = project.config.copy(secretFiles = listOf("keys"))))

    private fun keysFileManager() = FakeFileManager(
        existing = listOf(base, "$base/keys", "$merged/keys/old.pem"),
        directories = setOf("$base/keys"),
    ).also {
        it.directoryFiles["$base/keys"] = listOf("a.pem")
        it.directoryLinks["$base/keys"] = listOf("shared.pem")
    }

    private fun keysRecords() = FakeProvisioningRecordStore(mapOf(merged to mapOf("keys" to listOf("a.pem", "old.pem"))))

    @Test
    fun `provision lists the files it removed and the links it skipped`() {
        val exitCode = cli(repositoryExecutor(), projects = keysProject, fileManager = keysFileManager(), workingDirectory = merged, records = keysRecords())
            .run(listOf("provision"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            "keys/a.pem\nkeys/old.pem (removed: deleted from the base folder)\nkeys/shared.pem (skipped: symbolic link)\n",
            out.toString(),
        )
    }

    @Test
    fun `provision json lists the removed files and skipped links`() {
        cli(repositoryExecutor(), projects = keysProject, fileManager = keysFileManager(), workingDirectory = merged, records = keysRecords())
            .run(listOf("provision", "--json"))

        val json = jsonOut()
        assertEquals(listOf("keys/old.pem"), json.strings("removed"))
        assertEquals(listOf("keys/shared.pem"), json.strings("skippedLinks"))
    }

    @Test
    fun `provision check reports files deleted from the base folder`() {
        val fileManager = keysFileManager()

        val exitCode = cli(repositoryExecutor(), projects = keysProject, fileManager = fileManager, workingDirectory = merged, records = keysRecords())
            .run(listOf("provision", "--check"))

        assertEquals(3, exitCode)
        assertTrue("keys/old.pem: deleted in base\n" in out.toString(), out.toString())
        assertTrue(fileManager.deletedFiles.isEmpty())
    }

    @Test
    fun `provision check json reports deleted-in-base`() {
        val exitCode = cli(repositoryExecutor(), projects = keysProject, fileManager = keysFileManager(), workingDirectory = merged, records = keysRecords())
            .run(listOf("provision", "--check", "--json"))

        assertEquals(3, exitCode)
        val states = jsonOut().getValue("drift").jsonArray.associate {
            it.jsonObject.getValue("path").jsonPrimitive.content to it.jsonObject.getValue("state").jsonPrimitive.content
        }
        assertEquals("deleted-in-base", states["keys/old.pem"])
    }

    @Test
    fun `new notes the skipped links on standard error only`() {
        val fileManager = keysFileManager()

        val exitCode = cli(repositoryExecutor(), projects = keysProject, fileManager = fileManager).run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue("skipped the symbolic link keys/shared.pem" in err.toString(), err.toString())
    }

    @Test
    fun `provision json skips unapproved commands instead of asking`() {
        val executor = linkingExecutor()

        val exitCode = cli(executor, provisioning = linkingProvisioning, workingDirectory = merged, answer = "y")
            .run(listOf("provision", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(1, jsonOut().getValue("skippedPostCreateCommands").jsonArray.size)
        assertFalse(executor.calls.any { it.first.first() == "npm" })
        assertFalse(err.contains("Approve them"), err.toString())
    }

    @Test
    fun `provision json reports the failed command with empty file lists`() {
        val executor = linkingExecutor { Executor.fail(it, stderr = "ENOTFOUND", exitCode = 4) }

        val exitCode = cli(executor, provisioning = linkingProvisioning, workingDirectory = merged, trust = approvedInstall)
            .run(listOf("provision", "--json"))

        assertEquals(1, exitCode)
        assertEquals(JsonPrimitive(4), jsonOut().getValue("postCreateFailure").jsonObject.getValue("exitCode"))
    }

    @Test
    fun `provision check json lists the stale file and exits with 3`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$merged/local.properties", "$base/token.txt", "$merged/.env", "$merged/token.txt"))
        fileManager.contents["$base/.env"] = "KEY=1"
        fileManager.contents["$base/local.properties"] = "A=1"
        fileManager.contents["$merged/local.properties"] = "A=1"
        fileManager.contents["$merged/.env"] = "KEY=0"
        fileManager.symbolicLinks["$merged/token.txt"] = "$base/token.txt"

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision", "--check", "--json"))

        assertEquals(3, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("path", "drift"), json.keys)
        val drift = json.getValue("drift").jsonArray.single().jsonObject
        assertEquals(setOf("path", "state"), drift.keys)
        assertEquals(".env", (drift.getValue("path") as JsonPrimitive).content)
        assertEquals("differs", (drift.getValue("state") as JsonPrimitive).content)
    }

    @Test
    fun `provision check json with nothing stale prints an empty list and exits with 0`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/local.properties", "$merged/local.properties", "$base/token.txt", "$merged/.env", "$merged/token.txt"))
        fileManager.contents["$base/.env"] = "KEY=1"
        fileManager.contents["$base/local.properties"] = "A=1"
        fileManager.contents["$merged/local.properties"] = "A=1"
        fileManager.contents["$merged/.env"] = "KEY=1"
        fileManager.symbolicLinks["$merged/token.txt"] = "$base/token.txt"

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, fileManager = fileManager, workingDirectory = merged)
            .run(listOf("provision", "--check", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(emptyList(), jsonOut().getValue("drift").jsonArray.toList())
    }

    @Test
    fun `trust json only reports commands that aren't approved`() {
        val trust = FakeRepositoryTrust()

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust, answer = "y").run(listOf("trust", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("repository", "commands", "env", "envFile", "pools", "nodeInstall", "pythonInstall", "approved", "changed"), json.keys)
        assertEquals(base, (json.getValue("repository") as JsonPrimitive).content)
        assertEquals(JsonPrimitive(false), json.getValue("approved"))
        assertEquals(JsonPrimitive(false), json.getValue("changed"))
        assertEquals(listOf("npm", "install"), json.getValue("commands").jsonArray.single().jsonArray.map { (it as JsonPrimitive).content })
        assertFalse(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
        assertFalse(err.contains("Approve them"), err.toString())
    }

    @Test
    fun `trust json with yes approves and says it changed`() {
        val trust = FakeRepositoryTrust()

        val exitCode = cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust).run(listOf("trust", "--yes", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(JsonPrimitive(true), jsonOut().getValue("approved"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("changed"))
        assertTrue(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    @Test
    fun `trust json reports already approved commands and revoking`() {
        val trust = approvedInstall

        cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust).run(listOf("trust", "--json"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("approved"))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("changed"))
        out.clear()

        cli(linkingExecutor(), provisioning = linkingProvisioning, trust = trust).run(listOf("trust", "--revoke", "--json"))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("approved"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("changed"))
        assertFalse(trust.isApproved(base, RepositoryApprovalSubject(installCommands)))
    }

    @Test
    fun `trust json without declared commands is approved with an empty list`() {
        val exitCode = cli(linkingExecutor()).run(listOf("trust", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(JsonPrimitive(true), jsonOut().getValue("approved"))
        assertEquals(emptyList(), jsonOut().getValue("commands").jsonArray.toList())
    }

    @Test
    fun `clean json dry run lists the candidates and removes nothing`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("clean", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(
            setOf("dryRun", "candidates", "keptForAgents", "skipped", "removed", "deletedBranches", "failures", "providers"),
            json.keys,
        )
        assertEquals(JsonPrimitive(true), json.getValue("dryRun"))
        val candidate = json.getValue("candidates").jsonArray.single().jsonObject
        assertEquals(setOf("path", "branch", "reason"), candidate.keys)
        assertEquals(merged, (candidate.getValue("path") as JsonPrimitive).content)
        assertEquals("feature/TASK-1", (candidate.getValue("branch") as JsonPrimitive).content)
        assertEquals("merged", (candidate.getValue("reason") as JsonPrimitive).content)
        assertEquals(emptyList(), json.strings("removed"))
        assertEquals(
            setOf("gradleDaemonsStopped", "mavenDaemonsStopped", "emulatorsStopped", "simulatorsDeleted", "avdsDeleted", "derivedDataDeleted"),
            json.getValue("providers").jsonObject.keys,
        )
        assertFalse(executor.calls.any { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `clean json lists a worktree kept because an agent runs in it`() {
        val exitCode = cli(agentRunningIn(merged)).run(listOf("clean", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(emptyList(), json.getValue("candidates").jsonArray.toList())
        val kept = json.getValue("keptForAgents").jsonArray.single().jsonObject
        assertEquals(merged, (kept.getValue("path") as JsonPrimitive).content)
        assertEquals(listOf("claude"), kept.strings("agents"))
    }

    @Test
    fun `clean json lists the worktrees whose status couldn't be read`() {
        val executor = repositoryExecutor { command, directory ->
            if ("status" in command && directory == merged) Executor.fail(command, "fatal: not a git repository") else null
        }

        cli(executor).run(listOf("clean", "--json"))

        val skipped = jsonOut().getValue("skipped").jsonArray.single().jsonObject
        assertEquals(setOf("path", "reason"), skipped.keys)
        assertEquals(merged, (skipped.getValue("path") as JsonPrimitive).content)
    }

    @Test
    fun `clean json with yes reports the removal and the deleted branches`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor).run(listOf("clean", "--yes", "--delete-branches", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(JsonPrimitive(false), json.getValue("dryRun"))
        assertEquals(listOf(merged), json.strings("removed"))
        assertEquals(listOf("feature/TASK-1"), json.strings("deletedBranches"))
        assertTrue(executor.ran("git", "worktree", "remove", merged))
    }

    @Test
    fun `clean json reports the failures and exits with 1`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) Executor.fail(command, "is dirty") else null
        }

        val exitCode = cli(executor).run(listOf("clean", "--yes", "--json"))

        assertEquals(1, exitCode)
        val failure = jsonOut().getValue("failures").jsonArray.single().jsonObject
        assertEquals(setOf("path", "message"), failure.keys)
        assertEquals(merged, (failure.getValue("path") as JsonPrimitive).content)
        assertEquals(emptyList(), jsonOut().strings("removed"))
    }

    @Test
    fun `clean json with nothing to remove prints empty lists`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, porcelain.substringBefore("worktree $merged")) else null
        }

        val exitCode = cli(executor).run(listOf("clean", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(emptyList(), jsonOut().getValue("candidates").jsonArray.toList())
    }

    @Test
    fun `clean json stops the emulators of removed worktrees`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING

        val exitCode = cli(executorWithAdminDirectories(), provisioning = emulatorProvisioning)
            .run(listOf("clean", "--yes", "--stop-emulators", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("emulator-5556"), jsonOut().getValue("providers").jsonObject.strings("emulatorsStopped"))
    }

    @Test
    fun `clean json outside a repository prints nothing on standard output`() {
        val executor = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }

        val exitCode = cli(executor, workingDirectory = "/tmp/elsewhere").run(listOf("clean", "--json"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.startsWith("shogun: "), err.toString())
    }

    @Test
    fun `gradle json lists the daemons with their state and owner`() {
        val daemons = FakeGradleDaemonSource(
            listOf(
                gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged, memoryBytes = 1_073_741_824),
                gradleDaemon(11, DaemonState.Busy, lastBuildDirectory = "/home/dev/projects/gone", memoryBytes = 1_073_741_824),
                kotlinDaemon(12, memoryBytes = 536_870_912),
            ),
        )
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager, daemons = daemons).run(listOf("gradle", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("daemons", "totalMemoryBytes"), json.keys)
        assertEquals(JsonPrimitive(2_684_354_560L), json.getValue("totalMemoryBytes"))
        val first = json.getValue("daemons").jsonArray[0].jsonObject
        assertEquals(setOf("pid", "kind", "version", "memoryBytes", "state", "idleSince", "worktree", "holder"), first.keys)
        assertEquals(JsonPrimitive(10), first.getValue("pid"))
        assertEquals("idle", (first.getValue("state") as JsonPrimitive).content)
        assertEquals(merged, (first.getValue("worktree") as JsonPrimitive).content)
        assertEquals("removed", (json.getValue("daemons").jsonArray[1].jsonObject.getValue("worktree") as JsonPrimitive).content)
        val kotlin = json.getValue("daemons").jsonArray[2].jsonObject
        assertEquals("kotlin", (kotlin.getValue("kind") as JsonPrimitive).content)
        assertEquals(JsonNull, kotlin.getValue("idleSince"))
    }

    @Test
    fun `gradle json leaves an untraced holding build's start, client and session null`() {
        val daemons = FakeGradleDaemonSource(
            listOf(gradleDaemon(10, DaemonState.Busy, lastBuildDirectory = merged).copy(holder = HoldingBuild(merged, null, null))),
        )

        val exitCode = cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base, merged)), daemons = daemons).run(listOf("gradle", "--json"))

        assertEquals(0, exitCode, err.toString())
        val holder = jsonOut().getValue("daemons").jsonArray[0].jsonObject.getValue("holder").jsonObject
        assertEquals(merged, holder.getValue("directory").jsonPrimitive.content)
        listOf("startedAt", "clientPid", "tasks", "session").forEach { assertEquals(JsonNull, holder.getValue(it), it) }
    }

    @Test
    fun `gradle json adds the holding build of a busy daemon and null for an idle one`() {
        val daemons = heldDaemons(GradleClient(81234, listOf("benchRun"), listOf(81200, 700, 500)))

        val exitCode = cli(appsExecutor(), projects = listOf(project, appsProject), fileManager = FakeFileManager(existing = listOf(base, merged, appsProject.config.baseRepositoryPath)), daemons = daemons, sessionStore = heldSessions)
            .run(listOf("gradle", "--json"))

        assertEquals(0, exitCode, err.toString())
        val entries = jsonOut().getValue("daemons").jsonArray
        val holder = entries[0].jsonObject.getValue("holder").jsonObject
        assertEquals(merged, holder.getValue("directory").jsonPrimitive.content)
        assertEquals("2026-10-16T08:46:00Z", holder.getValue("startedAt").jsonPrimitive.content)
        assertEquals(JsonPrimitive(81234), holder.getValue("clientPid"))
        assertEquals(listOf("benchRun"), holder.getValue("tasks").jsonArray.map { it.jsonPrimitive.content })
        val session = holder.getValue("session").jsonObject
        assertEquals("963d9441", session.getValue("id").jsonPrimitive.content)
        assertEquals(apps, session.getValue("worktree").jsonPrimitive.content)
        assertEquals(JsonNull, entries[1].jsonObject.getValue("holder"))
    }

    @Test
    fun `gradle json without daemons prints an empty list`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("gradle", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(emptyList(), jsonOut().getValue("daemons").jsonArray.toList())
        assertEquals(JsonPrimitive(0), jsonOut().getValue("totalMemoryBytes"))
    }

    @Test
    fun `gradle stop json lists the stopped and kept daemons`() {
        val daemons = FakeGradleDaemonSource(
            listOf(
                gradleDaemon(10, idleSinceTenMinutes),
                gradleDaemon(12, DaemonState.Busy),
            ),
        )

        val exitCode = cli(repositoryExecutor(), daemons = daemons).run(listOf("gradle", "stop", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("stopped", "kept", "notDaemons", "failures"), json.keys)
        assertEquals(listOf(JsonPrimitive(10)), json.getValue("stopped").jsonArray.toList())
        val kept = json.getValue("kept").jsonArray.single().jsonObject
        assertEquals(setOf("pid", "kind", "reason"), kept.keys)
        assertEquals("busy", (kept.getValue("reason") as JsonPrimitive).content)
    }

    @Test
    fun `gradle stop json of a process that isn't a daemon exits with 1`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("gradle", "stop", "99", "--json"))

        assertEquals(1, exitCode)
        assertEquals(listOf(JsonPrimitive(99)), jsonOut().getValue("notDaemons").jsonArray.toList())
    }

    private fun xcodeProvisioning() = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider(compilationCache = true)))),
    )

    @Test
    fun `xcode json lists the folders of the worktrees and the orphans`() {
        val firstProject = "$base/iosApp/iosApp.xcodeproj"
        val orphanProject = "/home/dev/projects/gone/Gone.xcodeproj"
        val derivedData = FakeDerivedDataSource(
            existing = listOf(
                FakeDerivedDataSource.derivedData("Main-hash", firstProject, sizeBytes = 1_073_741_824L),
                FakeDerivedDataSource.derivedData("Gone-hash", orphanProject, sizeBytes = 2_147_483_648L),
            ),
            existingProjects = setOf(firstProject),
        )
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(repositoryExecutor(), fileManager = fileManager, provisioning = xcodeProvisioning(), derivedDataSource = derivedData)
            .run(listOf("xcode", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("active", "folders", "orphans", "unavailableVolumeFolders", "compilationCacheBytes", "swiftPmCacheBytes", "cocoaPodsCacheBytes"), json.keys)
        assertEquals(JsonPrimitive(true), json.getValue("active"))
        val folder = json.getValue("folders").jsonArray.single().jsonObject
        assertEquals(setOf("kind", "path", "sizeBytes", "sourcePackagesBytes", "worktree"), folder.keys)
        assertEquals(base, (folder.getValue("worktree") as JsonPrimitive).content)
        assertEquals(JsonPrimitive(1_073_741_824L), folder.getValue("sizeBytes"))
        val orphan = json.getValue("orphans").jsonArray.single().jsonObject
        assertEquals(setOf("path", "sizeBytes", "sourcePackagesBytes"), orphan.keys)
        assertEquals(JsonPrimitive(2_147_483_648L), orphan.getValue("sizeBytes"))
    }

    @Test
    fun `xcode json says when the provider isn't active`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("xcode", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(JsonPrimitive(false), jsonOut().getValue("active"))
        assertEquals(JsonNull, jsonOut().getValue("compilationCacheBytes"))
    }

    @Test
    fun `xcode clean json lists the deleted folders and the freed bytes`() {
        val first = FakeDerivedDataSource.derivedData("Gone1-hash", "/home/dev/projects/gone1/App.xcodeproj", 1_073_741_824L)
        val second = FakeDerivedDataSource.derivedData("Gone2-hash", "/home/dev/projects/gone2/App.xcodeproj", 1_073_741_824L)
        val derivedData = FakeDerivedDataSource(existing = listOf(first, second))

        val exitCode = cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = derivedData)
            .run(listOf("xcode", "clean", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("active", "deleted", "freedBytes", "failures"), json.keys)
        assertEquals(listOf(first.path, second.path), json.strings("deleted"))
        assertEquals(JsonPrimitive(2_147_483_648L), json.getValue("freedBytes"))
    }

    @Test
    fun `remove json reports the removal and what was released`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING

        val exitCode = cli(executorWithAdminDirectories(), provisioning = emulatorProvisioning).run(listOf("remove", "TASK-1", "--delete-branch", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("path", "branch", "branchDeleted", "branchKeptReason", "providers", "failures"), json.keys)
        assertEquals(merged, (json.getValue("path") as JsonPrimitive).content)
        assertEquals("feature/TASK-1", (json.getValue("branchDeleted") as JsonPrimitive).content)
        assertEquals(
            setOf("emulatorsStopped", "simulatorsStopped", "gradleDaemonsStopped", "avdsDeleted"),
            json.getValue("providers").jsonObject.keys,
        )
        assertEquals(listOf("emulator-5556"), json.getValue("providers").jsonObject.strings("emulatorsStopped"))
    }

    @Test
    fun `remove json leaves the branch null when it isn't deleted`() {
        val exitCode = cli(executorWithAdminDirectories()).run(listOf("remove", "TASK-1", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(JsonNull, jsonOut().getValue("branchDeleted"))
        assertEquals(JsonNull, jsonOut().getValue("branchKeptReason"))
    }

    @Test
    fun `remove json prints nothing on standard output when the worktree has changes`() {
        val exitCode = cli(executorWithAdminDirectories()).run(listOf("remove", "spike", "--json"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
    }

    @Test
    fun `repair json lists the re-linked worktrees`() {
        val moved = "/home/dev/old-place/TASK-1"
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, porcelain.replace(merged, moved)) else null
        }
        val fileManager = FakeFileManager(existing = listOf(base, merged))

        val exitCode = cli(executor, fileManager = fileManager).run(listOf("repair", "--json"))

        assertEquals(0, exitCode, err.toString())
        val json = jsonOut()
        assertEquals(setOf("repaired"), json.keys)
        assertEquals(listOf(merged), json.strings("repaired"))
    }

    @Test
    fun `repair json with nothing to repair prints an empty list`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("repair", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(emptyList(), jsonOut().strings("repaired"))
    }

    private val userSettings = "/home/dev/.claude/settings.json"
    private val projectSettings = "$base/.claude/settings.json"

    @Test
    fun `hooks install writes the hooks after confirming`() {
        val files = FakeFileManager(existing = listOf(base))

        val exitCode = cli(repositoryExecutor(), fileManager = files, answer = "y").run(listOf("hooks", "install"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("+ Stop: shogun hook agent-state"), out.toString())
        assertTrue(err.contains("Install them? [y/N]"), err.toString())
        assertTrue(files.writtenTexts.getValue(userSettings).contains("shogun hook agent-state"))
        assertEquals(setOf(userSettings), files.writtenTexts.keys)
    }

    @Test
    fun `hooks install declined writes nothing and exits with 0`() {
        val files = FakeFileManager(existing = listOf(base))

        val exitCode = cli(repositoryExecutor(), fileManager = files, answer = "n").run(listOf("hooks", "install"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(files.writtenTexts.isEmpty())
        assertTrue(out.contains("Nothing written."), out.toString())
    }

    @Test
    fun `hooks install with yes does not ask`() {
        val files = FakeFileManager(existing = listOf(base))

        val exitCode = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertFalse(err.contains("[y/N]"), err.toString())
        assertTrue(files.writtenTexts.containsKey(userSettings))
    }

    @Test
    fun `hooks install in a repository writes the project settings only`() {
        val files = FakeFileManager(existing = listOf(base))

        val exitCode = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--project", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(setOf(projectSettings), files.writtenTexts.keys)
    }

    @Test
    fun `hooks follow CLAUDE_CONFIG_DIR`() {
        val files = FakeFileManager(existing = listOf(base))

        cli(repositoryExecutor(), fileManager = files, environment = mapOf("CLAUDE_CONFIG_DIR" to "/custom/claude"))
            .run(listOf("hooks", "install", "--yes"))

        assertEquals(setOf("/custom/claude/settings.json"), files.writtenTexts.keys)
    }

    @Test
    fun `hooks install with broken settings exits with 1 and leaves the file`() {
        val files = FakeFileManager(existing = listOf(base))
        files.writeText(userSettings, "{ nope")

        val exitCode = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--yes"))

        assertEquals(1, exitCode)
        assertTrue(err.contains(userSettings), err.toString())
        assertEquals("{ nope", files.writtenTexts[userSettings])
    }

    @Test
    fun `hooks uninstall removes the hooks`() {
        val files = FakeFileManager(existing = listOf(base))
        cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--yes"))
        out.clear()

        val exitCode = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "uninstall", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("{}\n", files.writtenTexts.getValue(userSettings))
    }

    @Test
    fun `hooks install --json previews without asking and applies with --yes`() {
        val files = FakeFileManager(existing = listOf(base))
        files.writeText(userSettings, """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"shogun hook old-name"}]}]}}""")

        val previewed = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--json"))
        val preview = out.toString()
        out.clear()
        val applied = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--json", "--yes"))

        assertEquals(0, previewed)
        assertTrue(preview.contains("\"applied\":false"), preview)
        assertTrue(preview.contains("\"replaced\":[{\"event\":\"Stop\",\"from\":[\"shogun hook old-name\"],\"to\":\"shogun hook agent-state\"}]"), preview)
        assertTrue(preview.contains("{\"event\":\"WorktreeCreate\",\"command\":\"shogun hook worktree-create\"}"), preview)
        assertFalse(err.contains("[y/N]"), err.toString())
        assertEquals(0, applied)
        assertTrue(out.contains("\"applied\":true"), out.toString())
    }

    @Test
    fun `hooks already in place are reported up to date as text or JSON`() {
        val files = FakeFileManager(existing = listOf(base))
        cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--yes"))
        out.clear()

        cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install"))
        val installed = out.toString()
        out.clear()
        cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--json"))
        val json = out.toString()
        out.clear()
        cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base))).run(listOf("hooks", "uninstall"))

        assertEquals("ShogunAi's hooks are already installed in $userSettings\n", installed)
        assertTrue(json.contains("\"applied\":false,\"added\":[],\"removed\":[],\"replaced\":[]"), json)
        assertEquals("There are no ShogunAi hooks in $userSettings\n", out.toString())
    }

    @Test
    fun `hooks status names the missing events`() {
        val files = FakeFileManager(existing = listOf(base))
        files.writeText(userSettings, """{"hooks":{"WorktreeCreate":[{"hooks":[{"type":"command","command":"shogun hook worktree-create"}]}]}}""")

        val exitCode = cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "status"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().any { it.startsWith("user: outdated (WorktreeRemove, SessionStart, UserPromptSubmit, Notification, Stop, SessionEnd, PreToolUse)") }, out.toString())
        assertTrue(out.lines().any { it.startsWith("project: missing") }, out.toString())
    }

    @Test
    fun `hooks status json describes both scopes`() {
        cli(repositoryExecutor(), fileManager = FakeFileManager(existing = listOf(base))).run(listOf("hooks", "status", "--json"))

        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("missing", json.getValue("user").jsonObject.getValue("state").jsonPrimitive.content)
        assertEquals(projectSettings, json.getValue("project").jsonObject.getValue("path").jsonPrimitive.content)
    }

    private fun withoutHerdr(): HerdrClient = object : HerdrClient by FakeHerdrClient() {
        override fun isInstalled() = false
    }

    private val brokenLink = HerdrPlugin(
        HerdrPlugin.SHOGUN_PLUGIN_ID,
        enabled = true,
        sourceKind = "local",
        root = "/home/dev/projects/worktrees/TASK-7/integrations/herdr",
        warnings = listOf("manifest unavailable: No such file or directory (os error 2)"),
    )

    private val herdrInstall = HerdrPluginStep.Install("CiroFeliu/ShogunAi/integrations/herdr")

    @Test
    fun `hooks status reports a broken Herdr plugin with its warning and the fix`() {
        val exitCode = cli(repositoryExecutor(), herdr = FakeHerdrClient(plugins = listOf(brokenLink))).run(listOf("hooks", "status"))

        assertEquals(0, exitCode, err.toString())
        val lines = out.lines()
        assertTrue("herdr plugin: broken  local:/home/dev/projects/worktrees/TASK-7/integrations/herdr" in lines, out.toString())
        assertTrue("  warning: manifest unavailable: No such file or directory (os error 2)" in lines, out.toString())
        assertTrue("  reinstall it from the repository with: shogun hooks install --herdr" in lines, out.toString())
    }

    @Test
    fun `hooks status reports a missing, installed, disabled or unchecked Herdr plugin`() {
        val gitHub = HerdrPlugin(HerdrPlugin.SHOGUN_PLUGIN_ID, enabled = true, sourceKind = "github", root = "/home/dev/plugins/checkout")
        val unchecked = FakeHerdrClient(pluginsFailure = WorktreeError.HerdrCommandFailed(listOf("herdr"), "no server running"))
        val bare = HerdrPlugin(HerdrPlugin.SHOGUN_PLUGIN_ID, enabled = false, sourceKind = null, root = null)

        val outputs = listOf(FakeHerdrClient(), FakeHerdrClient(plugins = listOf(gitHub)), FakeHerdrClient(plugins = listOf(bare)), unchecked).map {
            out.clear()
            assertEquals(0, cli(repositoryExecutor(), herdr = it).run(listOf("hooks", "status")), err.toString())
            out.lines().filter { line -> line.startsWith("herdr plugin:") || line.startsWith("  ") }
        }

        assertEquals(
            listOf(
                listOf("herdr plugin: missing", "  reinstall it from the repository with: shogun hooks install --herdr"),
                listOf("herdr plugin: installed  github:/home/dev/plugins/checkout"),
                listOf("herdr plugin: disabled"),
                listOf("herdr plugin: unknown (no server running)"),
            ),
            outputs,
        )
    }

    @Test
    fun `hooks status json describes the Herdr plugin, or null without Herdr`() {
        cli(repositoryExecutor(), herdr = FakeHerdrClient(plugins = listOf(brokenLink))).run(listOf("hooks", "status", "--json"))
        val herdr = Json.parseToJsonElement(out.toString()).jsonObject.getValue("herdr").jsonObject
        out.clear()
        cli(repositoryExecutor(), herdr = withoutHerdr()).run(listOf("hooks", "status", "--json"))
        val absent = Json.parseToJsonElement(out.toString()).jsonObject.getValue("herdr")
        out.clear()
        cli(repositoryExecutor(), herdr = FakeHerdrClient(pluginsFailure = WorktreeError.HerdrCommandFailed(listOf("herdr"), "no server running"))).run(listOf("hooks", "status", "--json"))
        val unknown = Json.parseToJsonElement(out.toString()).jsonObject.getValue("herdr").jsonObject

        assertEquals("broken", herdr.getValue("state").jsonPrimitive.content)
        assertEquals("local", herdr.getValue("source").jsonPrimitive.content)
        assertEquals(brokenLink.root, herdr.getValue("root").jsonPrimitive.content)
        assertEquals(brokenLink.warnings, herdr.getValue("warnings").jsonArray.map { it.jsonPrimitive.content })
        assertEquals(JsonNull, herdr.getValue("error"))
        assertEquals(JsonNull, absent)
        assertEquals("unknown", unknown.getValue("state").jsonPrimitive.content)
        assertEquals("no server running", unknown.getValue("error").jsonPrimitive.content)
        assertEquals(JsonNull, unknown.getValue("source"))
    }

    @Test
    fun `hooks install --herdr shows the commands and reinstalls a broken link after confirming`() {
        val herdr = FakeHerdrClient(plugins = listOf(brokenLink))

        val exitCode = cli(repositoryExecutor(), herdr = herdr, answer = "y").run(listOf("hooks", "install", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(HerdrPluginStep.Unlink("shogunai.worktrees"), herdrInstall), herdr.pluginSteps)
        val lines = out.lines()
        assertTrue("Herdr's plugin is broken; ShogunAi will run:" in lines, out.toString())
        assertTrue("  $ herdr plugin unlink shogunai.worktrees" in lines, out.toString())
        assertTrue("  $ herdr plugin install CiroFeliu/ShogunAi/integrations/herdr --yes" in lines, out.toString())
        assertTrue(lines.any { it.startsWith("herdr plugin: installed") }, out.toString())
        assertTrue(err.contains("Run them? [y/N] "), err.toString())
    }

    @Test
    fun `hooks install --herdr uninstalls a broken GitHub install and installs a missing one with yes`() {
        val brokenGitHub = brokenLink.copy(sourceKind = "github")
        val broken = FakeHerdrClient(plugins = listOf(brokenGitHub))
        val missing = FakeHerdrClient()

        assertEquals(0, cli(repositoryExecutor(), herdr = broken).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertEquals(0, cli(repositoryExecutor(), herdr = missing).run(listOf("hooks", "install", "--herdr", "--yes")))

        assertEquals(listOf(HerdrPluginStep.Uninstall("shogunai.worktrees"), herdrInstall), broken.pluginSteps)
        assertEquals(listOf<HerdrPluginStep>(herdrInstall), missing.pluginSteps)
        assertFalse(err.contains("Run them?"), err.toString())
    }

    @Test
    fun `hooks install --herdr declined runs nothing`() {
        val herdr = FakeHerdrClient(plugins = listOf(brokenLink))

        val exitCode = cli(repositoryExecutor(), herdr = herdr, answer = "n").run(listOf("hooks", "install", "--herdr"))

        assertEquals(0, exitCode)
        assertTrue(herdr.pluginSteps.isEmpty())
        assertTrue("Nothing changed." in out.lines(), out.toString())
    }

    @Test
    fun `hooks install --herdr runs nothing when the plugin is installed or disabled`() {
        val installed = FakeHerdrClient(plugins = listOf(brokenLink.copy(warnings = emptyList())))
        val disabled = FakeHerdrClient(plugins = listOf(brokenLink.copy(warnings = emptyList(), enabled = false)))

        assertEquals(0, cli(repositoryExecutor(), herdr = installed).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertEquals(0, cli(repositoryExecutor(), herdr = disabled).run(listOf("hooks", "install", "--herdr", "--yes")))

        assertTrue(installed.pluginSteps.isEmpty() && disabled.pluginSteps.isEmpty())
        assertEquals(
            listOf("Herdr's plugin is already installed", "Herdr's plugin is disabled; enable it with: herdr plugin enable shogunai.worktrees"),
            out.lines().filter { it.isNotBlank() },
        )
    }

    @Test
    fun `hooks install --herdr fails when Herdr is missing, can't be checked or a command fails`() {
        val failing = FakeHerdrClient(
            plugins = listOf(brokenLink),
            pluginStepFailures = mapOf(herdrInstall to WorktreeError.HerdrCommandFailed(listOf("herdr"), "network unreachable")),
        )
        val crashing = FakeHerdrClient(pluginStepFailures = mapOf(herdrInstall to IllegalStateException("socket closed")))
        val unchecked = FakeHerdrClient(pluginsFailure = WorktreeError.HerdrCommandFailed(listOf("herdr"), "no server running"))

        assertEquals(1, cli(repositoryExecutor(), herdr = withoutHerdr()).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertEquals(1, cli(repositoryExecutor(), herdr = failing).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertEquals(1, cli(repositoryExecutor(), herdr = crashing).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertEquals(1, cli(repositoryExecutor(), herdr = unchecked).run(listOf("hooks", "install", "--herdr", "--yes")))

        assertEquals(listOf<HerdrPluginStep>(HerdrPluginStep.Unlink("shogunai.worktrees")), failing.pluginSteps)
        assertEquals(
            listOf(
                "shogun: Herdr isn't installed; get it from https://herdr.dev",
                "shogun: couldn't reinstall Herdr's plugin: network unreachable",
                "shogun: couldn't reinstall Herdr's plugin: socket closed",
                "shogun: couldn't check Herdr's plugin: no server running",
            ),
            err.lines().filter { it.isNotBlank() },
        )
    }

    @Test
    fun `hooks install --herdr --json previews without running and reports the result`() {
        val previewed = FakeHerdrClient(plugins = listOf(brokenLink))
        cli(repositoryExecutor(), herdr = previewed).run(listOf("hooks", "install", "--herdr", "--json"))
        val preview = Json.parseToJsonElement(out.toString()).jsonObject
        out.clear()
        val applied = FakeHerdrClient(plugins = listOf(brokenLink))
        cli(repositoryExecutor(), herdr = applied).run(listOf("hooks", "install", "--herdr", "--json", "--yes"))
        val result = Json.parseToJsonElement(out.toString()).jsonObject
        out.clear()
        cli(repositoryExecutor(), herdr = FakeHerdrClient(plugins = listOf(brokenLink.copy(warnings = emptyList())))).run(listOf("hooks", "install", "--herdr", "--json"))
        val unchanged = Json.parseToJsonElement(out.toString()).jsonObject

        assertTrue(previewed.pluginSteps.isEmpty())
        assertEquals(false, preview.getValue("applied").jsonPrimitive.boolean)
        assertEquals(
            listOf("herdr plugin unlink shogunai.worktrees", "herdr plugin install CiroFeliu/ShogunAi/integrations/herdr --yes"),
            preview.getValue("steps").jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals("broken", preview.getValue("herdr").jsonObject.getValue("state").jsonPrimitive.content)
        assertEquals(true, result.getValue("applied").jsonPrimitive.boolean)
        assertEquals("installed", result.getValue("herdr").jsonObject.getValue("state").jsonPrimitive.content)
        assertTrue(unchanged.getValue("steps").jsonArray.isEmpty())
        assertEquals("installed", unchanged.getValue("herdr").jsonObject.getValue("state").jsonPrimitive.content)
    }

    @Test
    fun `hooks install --herdr says nothing more when Herdr disappears during the reinstall`() {
        val fake = FakeHerdrClient()
        val vanishing = object : HerdrClient by fake {
            override fun isInstalled() = fake.pluginSteps.isEmpty()
        }

        assertEquals(0, cli(repositoryExecutor(), herdr = vanishing).run(listOf("hooks", "install", "--herdr", "--yes")))
        assertFalse(out.lines().any { it.startsWith("herdr plugin:") }, out.toString())
        out.clear()
        val again = FakeHerdrClient()
        val vanishingJson = object : HerdrClient by again {
            override fun isInstalled() = again.pluginSteps.isEmpty()
        }
        cli(repositoryExecutor(), herdr = vanishingJson).run(listOf("hooks", "install", "--herdr", "--json", "--yes"))
        assertEquals(JsonNull, Json.parseToJsonElement(out.toString()).jsonObject.getValue("herdr"))
    }

    @Test
    fun `hooks help describes the three subcommands`() {
        val exitCode = cli(repositoryExecutor()).run(listOf("hooks", "--help"))

        assertEquals(0, exitCode)
        assertTrue(out.contains("hooks install|uninstall"), out.toString())
        assertTrue(out.contains("hooks status"), out.toString())
    }

    private val flutterTemplate = FakeFileManager(
        existing = listOf(
            base,
            "$base/pubspec.yaml",
            "$base/android/settings.gradle.kts",
            "$base/android/build.gradle.kts",
            "$base/ios/Runner.xcodeproj",
        ),
        directories = setOf("$base/android", "$base/ios"),
    ).also {
        it.writeText("$base/pubspec.yaml", "name: sample_app\ndependencies:\n  flutter:\n    sdk: flutter\n")
        it.writeText("$base/android/settings.gradle.kts", "plugins {\n    id(\"com.android.application\") version \"8.7.0\" apply false\n}\n")
        it.writeText("$base/android/build.gradle.kts", "allprojects { repositories { google() } }\n")
    }

    @Test
    fun `stacks lists a flutter repository and its suggestions`() {
        val exitCode = cli(repositoryExecutor(), projects = noLocalFiles, fileManager = flutterTemplate).run(listOf("stacks"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            listOf(
                "Flutter  evidence=pubspec.yaml  flutter=suggested",
                "Gradle  evidence=android/settings.gradle.kts  gradle=suggested",
                "Android  evidence=android/settings.gradle.kts  emulator=suggested",
                "Xcode  evidence=ios/Runner.xcodeproj  ios-simulator=suggested  xcode=suggested",
            ),
            out.lines().filter { it.isNotEmpty() },
        )
    }

    @Test
    fun `stacks json lists the flutter stack with its provider`() {
        cli(repositoryExecutor(), projects = noLocalFiles, fileManager = flutterTemplate).run(listOf("stacks", "--json"))

        val flutter = Json.parseToJsonElement(out.toString()).jsonObject.getValue("stacks").jsonArray.first().jsonObject
        assertEquals("flutter", flutter.getValue("stack").jsonPrimitive.content)
        assertEquals("flutter", flutter.getValue("providers").jsonArray.single().jsonObject.getValue("id").jsonPrimitive.content)
    }

    private val flutterProvisioning = declaring(RepositoryProviders(flutter = FlutterProvider))

    private fun flutterExecutor(flutter: (List<String>) -> CommandResult) =
        repositoryExecutor { command, _ -> if (command.firstOrNull() == "flutter") flutter(command) else null }

    @Test
    fun `new notes on stderr that flutter pub get is needed and why`() {
        val executor = flutterExecutor { throw CommandExecutionException(it, java.io.IOException("No such file or directory")) }

        val exitCode = cli(executor, provisioning = flutterProvisioning).run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/TASK-123\n", out.toString())
        assertTrue(err.contains("shogun: flutter pub get needed: flutter wasn't found"), err.toString())
    }

    @Test
    fun `new json reports the flutter packages resolved`() {
        val executor = flutterExecutor { Executor.ok(it) }

        cli(executor, provisioning = flutterProvisioning).run(listOf("new", "TASK-123", "--json"))

        val pubGet = jsonOut().getValue("flutter").jsonObject.getValue("pubGet").jsonObject
        assertEquals("resolved", pubGet.getValue("status").jsonPrimitive.content)
        assertFalse("reason" in pubGet)
        assertTrue(executor.calls.any { it.first == listOf("flutter", "pub", "get") && it.second == "$worktreesRoot/TASK-123" })
    }

    @Test
    fun `provision reports the flutter packages in text and json`() {
        cli(flutterExecutor { Executor.ok(it) }, provisioning = flutterProvisioning, workingDirectory = merged).run(listOf("provision"))
        assertTrue(out.contains("flutter pub get: packages resolved\n"), out.toString())

        out.clear()
        cli(flutterExecutor { Executor.fail(it, stderr = "pub failed", exitCode = 69) }, provisioning = flutterProvisioning, workingDirectory = merged)
            .run(listOf("provision", "--json"))
        val pubGet = jsonOut().getValue("flutter").jsonObject.getValue("pubGet").jsonObject
        assertEquals("needed", pubGet.getValue("status").jsonPrimitive.content)
        assertEquals("exited with code 69: pub failed", pubGet.getValue("reason").jsonPrimitive.content)
    }

    private val nodeProvisioning = declaring(RepositoryProviders(node = NodeProvider))

    private fun nodeFiles(worktree: String) = FakeFileManager(existing = listOf(base, "$base/local.properties", "$worktree/package.json", "$worktree/package-lock.json"))

    @Test
    fun `stacks lists a node repository and its suggestion`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/package.json", "$base/pnpm-lock.yaml"))

        cli(repositoryExecutor(), projects = noLocalFiles, fileManager = fileManager).run(listOf("stacks"))
        assertEquals(listOf("Node  evidence=package.json,pnpm-lock.yaml  node=suggested"), out.lines().filter { it.isNotEmpty() })

        out.clear()
        cli(repositoryExecutor(), projects = noLocalFiles, fileManager = fileManager).run(listOf("stacks", "--json"))
        assertEquals("node", jsonOut().getValue("stacks").jsonArray.single().jsonObject.getValue("stack").jsonPrimitive.content)
    }

    @Test
    fun `new notes that node dependencies need an approval and the command to run`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor, provisioning = nodeProvisioning, fileManager = nodeFiles("$worktreesRoot/TASK-123")).run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            err.contains(
                "shogun: node dependencies needed: the repository isn't approved on this machine (review it with 'shogun trust'); run 'npm ci' in the worktree",
            ),
            err.toString(),
        )
        assertFalse(executor.ran("npm", "ci"))
    }

    @Test
    fun `new json reports node dependencies installed once the repository is approved`() {
        val executor = repositoryExecutor()
        val trust = FakeRepositoryTrust(approvesEverything = true)

        cli(executor, provisioning = nodeProvisioning, fileManager = nodeFiles("$worktreesRoot/TASK-123"), trust = trust)
            .run(listOf("new", "TASK-123", "--json"))

        val dependencies = jsonOut().getValue("node").jsonObject.getValue("dependencies").jsonObject
        assertEquals("installed", dependencies.getValue("status").jsonPrimitive.content)
        assertEquals("npm", dependencies.getValue("manager").jsonPrimitive.content)
        assertTrue(executor.calls.any { it.first == listOf("npm", "ci") && it.second == "$worktreesRoot/TASK-123" })
    }

    @Test
    fun `provision reports node dependencies in text and json`() {
        val trust = FakeRepositoryTrust(approvesEverything = true)
        cli(repositoryExecutor(), provisioning = nodeProvisioning, fileManager = nodeFiles(merged), workingDirectory = merged, trust = trust)
            .run(listOf("provision"))
        assertTrue(out.contains("node dependencies: installed with npm\n"), out.toString())

        out.clear()
        val failing = repositoryExecutor { command, _ -> if (command.firstOrNull() == "npm") Executor.fail(command, stderr = "npm ERR! missing lockfile", exitCode = 1) else null }
        cli(failing, provisioning = nodeProvisioning, fileManager = nodeFiles(merged), workingDirectory = merged, trust = trust).run(listOf("provision", "--json"))
        val dependencies = jsonOut().getValue("node").jsonObject.getValue("dependencies").jsonObject
        assertEquals("needed", dependencies.getValue("status").jsonPrimitive.content)
        assertEquals("exited with code 1: npm ERR! missing lockfile", dependencies.getValue("reason").jsonPrimitive.content)
        assertEquals(listOf("npm", "ci"), dependencies.getValue("command").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `trust shows the node install and reports it in json`() {
        cli(linkingExecutor(), provisioning = nodeProvisioning, answer = "n").run(listOf("trust"))
        assertTrue(out.contains("Installs Node dependencies with the repository's package manager"), out.toString())
        assertTrue(out.contains("not approved on this machine"), out.toString())

        out.clear()
        cli(linkingExecutor(), provisioning = nodeProvisioning).run(listOf("trust", "--json"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("nodeInstall"))
    }

    private val pythonProvisioning = declaring(RepositoryProviders(python = PythonProvider))

    private fun pythonFiles(worktree: String, lockfile: String = "uv.lock") =
        FakeFileManager(existing = listOf(base, "$base/local.properties", "$worktree/pyproject.toml", "$worktree/$lockfile"))

    @Test
    fun `stacks lists a python repository and its suggestion`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/pyproject.toml", "$base/uv.lock"))

        cli(repositoryExecutor(), projects = noLocalFiles, fileManager = fileManager).run(listOf("stacks"))
        assertEquals(listOf("Python  evidence=pyproject.toml,uv.lock  python=suggested"), out.lines().filter { it.isNotEmpty() })

        out.clear()
        cli(repositoryExecutor(), projects = noLocalFiles, fileManager = fileManager).run(listOf("stacks", "--json"))
        assertEquals("python", jsonOut().getValue("stacks").jsonArray.single().jsonObject.getValue("stack").jsonPrimitive.content)
    }

    @Test
    fun `new notes that the python environment needs an approval and the command to run`() {
        val executor = repositoryExecutor()

        val exitCode = cli(executor, provisioning = pythonProvisioning, fileManager = pythonFiles("$worktreesRoot/TASK-123", "poetry.lock"))
            .run(listOf("new", "TASK-123"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(
            err.contains(
                "shogun: python environment needed: the repository isn't approved on this machine (review it with 'shogun trust'); " +
                    "run 'poetry install --no-interaction' in the worktree",
            ),
            err.toString(),
        )
        assertFalse(executor.ran("poetry", "install", "--no-interaction"))
    }

    @Test
    fun `new json reports the python environment created once the repository is approved`() {
        val executor = repositoryExecutor()
        val trust = FakeRepositoryTrust(approvesEverything = true)

        cli(executor, provisioning = pythonProvisioning, fileManager = pythonFiles("$worktreesRoot/TASK-123"), trust = trust)
            .run(listOf("new", "TASK-123", "--json"))

        val environment = jsonOut().getValue("python").jsonObject.getValue("environment").jsonObject
        assertEquals("created", environment.getValue("status").jsonPrimitive.content)
        assertEquals("uv", environment.getValue("tool").jsonPrimitive.content)
        assertTrue(executor.calls.any { it.first == listOf("uv", "sync", "--locked") && it.second == "$worktreesRoot/TASK-123" })
    }

    @Test
    fun `provision reports the python environment in text and json`() {
        val trust = FakeRepositoryTrust(approvesEverything = true)
        cli(repositoryExecutor(), provisioning = pythonProvisioning, fileManager = pythonFiles(merged), workingDirectory = merged, trust = trust)
            .run(listOf("provision"))
        assertTrue(out.contains("python environment: .venv created with uv\n"), out.toString())

        out.clear()
        val failing = repositoryExecutor { command, _ -> if (command.firstOrNull() == "uv") Executor.fail(command, stderr = "error: the lockfile needs to be updated", exitCode = 1) else null }
        cli(failing, provisioning = pythonProvisioning, fileManager = pythonFiles(merged), workingDirectory = merged, trust = trust).run(listOf("provision", "--json"))
        val environment = jsonOut().getValue("python").jsonObject.getValue("environment").jsonObject
        assertEquals("needed", environment.getValue("status").jsonPrimitive.content)
        assertEquals("exited with code 1: error: the lockfile needs to be updated", environment.getValue("reason").jsonPrimitive.content)
        assertEquals(
            listOf(listOf("uv", "sync", "--locked")),
            environment.getValue("commands").jsonArray.map { command -> command.jsonArray.map { it.jsonPrimitive.content } },
        )
    }

    @Test
    fun `trust shows the python install and reports it in json`() {
        cli(linkingExecutor(), provisioning = pythonProvisioning, answer = "n").run(listOf("trust"))
        assertTrue(out.contains("Creates a Python virtual environment in .venv and installs its dependencies"), out.toString())
        assertTrue(out.contains("not approved on this machine"), out.toString())

        out.clear()
        cli(linkingExecutor(), provisioning = pythonProvisioning).run(listOf("trust", "--json"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("pythonInstall"))
    }

    private fun failingProjects(error: Exception) = object : ProjectRepository {
        override fun list(): List<Project> = throw error
        override fun save(project: Project) = Unit
        override fun delete(id: String) = Unit
    }

    @Test
    fun `an unexpected failure without a readable message names its type`() {
        assertEquals(1, cli(repositoryExecutor(), projectRepository = failingProjects(IllegalStateException())).run(listOf("status")))
        assertEquals(1, cli(repositoryExecutor(), projectRepository = failingProjects(IllegalStateException(" \n "))).run(listOf("status")))

        assertEquals("shogun: IllegalStateException\nshogun: IllegalStateException\n", err.toString())
    }

    @Test
    fun `new counts several skipped post-creation commands`() {
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(postCreateCommands = listOf(listOf("npm", "install"), listOf("npm", "run", "build")))),
        )

        assertEquals(0, cli(linkingExecutor(), provisioning = provisioning).run(listOf("new", "TASK-123")), err.toString())

        assertTrue(err.contains("skipped 2 post-creation commands not approved on this machine"), err.toString())
    }

    @Test
    fun `trust of another repository names its environment file`() {
        val provisioning = FakeRepositoryProvisioningSource(
            byRepository = mapOf(base to RepositoryProvisioning(environment = EnvironmentDeclaration(envFile = ".env.local"))),
        )

        assertEquals(0, cli(repositoryExecutor(), provisioning = provisioning, workingDirectory = "/tmp").run(listOf("trust", base, "--yes")), err.toString())

        assertTrue(out.contains("Environment file: .env.local\n"), out.toString())
    }

    @Test
    fun `trust json revokes even an unreadable declaration and approves only what isn't approved yet`() {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(base))
        val approved = FakeRepositoryTrust(mapOf(base to RepositoryApprovalSubject(installCommands)))

        assertEquals(0, cli(repositoryExecutor(), provisioning = unreadable).run(listOf("trust", "--revoke", "--json")))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("changed"))
        out.clear()
        assertEquals(0, cli(linkingExecutor(), provisioning = linkingProvisioning, trust = approved).run(listOf("trust", "--yes", "--json")))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("changed"))
        assertEquals(JsonPrimitive(true), jsonOut().getValue("approved"))
        out.clear()
        assertEquals(0, cli(linkingExecutor(), provisioning = linkingProvisioning, trust = FakeRepositoryTrust()).run(listOf("trust", "--revoke", "--json")))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("changed"))
    }

    private fun mainBranchUnreadable() = repositoryExecutor { command, _ ->
        if (command.take(2) == listOf("git", "symbolic-ref")) throw CommandExecutionException(command, IllegalStateException("git timed out")) else null
    }

    @Test
    fun `status still lists the worktrees when the main branch can't be read`() {
        assertEquals(0, cli(mainBranchUnreadable()).run(listOf("status", "--json")), err.toString())

        assertEquals(JsonNull, jsonOut().getValue("mainBranch"))
    }

    @Test
    fun `base json of a detached worktree has no branch nor base`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, porcelain.replace("branch refs/heads/feature/TASK-1", "detached")) else null
        }

        assertEquals(1, cli(executor, workingDirectory = merged).run(listOf("base", "--json")))

        assertEquals(JsonNull, jsonOut().getValue("branch"))
    }

    @Test
    fun `remove says when running agents couldn't be checked and goes on`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.first() == "ps") Executor.fail(command, "ps: not found", 127) else null
        }

        assertEquals(0, cli(executor).run(listOf("remove", "TASK-1")), err.toString())

        assertTrue(err.contains("couldn't check for running agents, so none were taken into account"), err.toString())
    }

    @Test
    fun `remove of a detached worktree deletes no branch`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, porcelain.replace("branch refs/heads/feature/TASK-1", "detached")) else null
        }

        assertEquals(0, cli(executor).run(listOf("remove", merged, "--delete-branch")), err.toString())

        assertFalse(executor.calls.any { it.first.take(2) == listOf("git", "branch") })
        assertEquals("removed $merged\n", out.toString())
    }

    @Test
    fun `remove with force-delete-branch deletes the branch`() {
        val executor = repositoryExecutor()

        assertEquals(0, cli(executor).run(listOf("remove", "TASK-1", "--force-delete-branch")), err.toString())

        assertTrue(executor.calls.any { it.first.take(3) == listOf("git", "branch", "-D") }, executor.calls.toString())
    }

    @Test
    fun `remove passes on a Git failure other than local changes`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) Executor.fail(command, "fatal: permission denied") else null
        }

        assertEquals(1, cli(executor).run(listOf("remove", "TASK-1")))

        assertTrue(err.contains("permission denied"), err.toString())
    }

    @Test
    fun `remove reports a failing Herdr close`() {
        val herdr = FakeHerdrClient(openWorkspaces = mapOf(merged to "w1"), closeFailures = mapOf("w1" to IllegalStateException("herdr is busy")))

        assertEquals(0, cli(repositoryExecutor(), herdr = herdr).run(listOf("remove", "TASK-1")), err.toString())

        assertTrue(err.contains("herdr is busy"), err.toString())
    }

    @Test
    fun `open falls back to the default runner when the chosen one can't be read`() {
        val runner = object : app.luxion.shogunai.domain.io.ToolPreferenceRepository by FakeToolPreferenceRepository() {
            override fun loadRunner(): RunnerId? = throw IllegalStateException("settings are unreadable")
        }

        assertEquals(0, cli(repositoryExecutor(), runner = runner).run(listOf("open", "TASK-1")), err.toString())
    }

    @Test
    fun `open in orca names an agent it started in an open terminal`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)), terminals = mapOf(merged to listOf(OrcaTerminal("term_9", merged))))

        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca")), err.toString())

        assertTrue(out.contains("opened $merged in Orca with "), out.toString())
    }

    @Test
    fun `a target whose path can't be canonicalized is matched as given`() {
        val canonicalPath: (String) -> String = { if (it == merged) throw java.io.IOException("unreadable") else it.trimEnd('/') }

        assertEquals(0, cli(repositoryExecutor(), canonicalPath = canonicalPath).run(listOf("remove", merged)), err.toString())
    }

    @Test
    fun `clean still offers the merged worktrees when the main branch can't be read`() {
        assertEquals(0, cli(mainBranchUnreadable()).run(listOf("clean")), err.toString())
    }

    @Test
    fun `clean compares a detached worktree with the main branch and names a missing folder`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, porcelain.replace("branch refs/heads/feature/TASK-1", "detached\nprunable gitdir file points to non-existent location"))
            } else {
                null
            }
        }

        assertEquals(0, cli(executor).run(listOf("clean")), err.toString())

        assertTrue(out.contains("would remove $merged (folder missing)"), out.toString())
    }

    @Test
    fun `the dry run hint repeats compose volumes`() {
        cli(repositoryExecutor()).run(listOf("clean", "--down-compose-projects", "--compose-volumes"))

        assertTrue(out.contains("--down-compose-projects --compose-volumes --yes"), out.toString())
    }

    @Test
    fun `a failure reason falls back to the message or the type when Git says nothing`() {
        val blankGit = repositoryExecutor { command, directory ->
            if (directory == merged && "status" in command) Executor.fail(command, " ", 128) else null
        }

        cli(blankGit).run(listOf("status"))

        assertTrue(out.contains("$merged  feature/TASK-1  origin=shogunai  status-unavailable ("), out.toString())
    }

    @Test
    fun `a failure without a message or a named type leaves the reason empty`() {
        val executor = repositoryExecutor { command, directory ->
            if (directory == merged && "status" in command) throw object : RuntimeException() {} else null
        }

        cli(executor).run(listOf("status"))

        assertTrue(out.contains("$merged  feature/TASK-1  origin=shogunai  status-unavailable ()"), out.toString())
    }

    @Test
    fun `remove of a worktree whose folder is missing doesn't look for agents`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, porcelain.replace("branch refs/heads/feature/TASK-1", "branch refs/heads/feature/TASK-1\nprunable gitdir file points to non-existent location"))
            } else {
                null
            }
        }

        assertEquals(0, cli(executor).run(listOf("remove", "TASK-1")), err.toString())

        assertFalse(executor.calls.any { it.first.first() == "ps" })
    }

    @Test
    fun `remove passes on a failure that isn't Git's`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "remove")) throw CommandExecutionException(command, IllegalStateException("git is missing")) else null
        }

        assertEquals(1, cli(executor).run(listOf("remove", "TASK-1", "--force")))
    }

    @Test
    fun `remove exits with 1 when it can't release the worktree's resources`() {
        val exitCode = cli(repositoryExecutor(), provisioning = FakeRepositoryProvisioningSource(unreadable = setOf(base))).run(listOf("remove", "TASK-1", "--force"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("couldn't read the repository's providers"), err.toString())
    }

    @Test
    fun `open in orca says when it focused the running agent`() {
        val orca = FakeOrcaClient(
            repos = listOf(OrcaRepo("r1", base)),
            terminals = mapOf(merged to listOf(OrcaTerminal("term_9", merged))),
            agents = mapOf("term_9" to "claude"),
        )

        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca")), err.toString())

        assertTrue(out.contains("focused $merged's running agent in Orca (terminal term_9)"), out.toString())
    }

    @Test
    fun `open in orca says when it started the agent`() {
        val orca = FakeOrcaClient(repos = listOf(OrcaRepo("r1", base)))

        assertEquals(0, cli(repositoryExecutor(), orca = orca).run(listOf("open", "TASK-1", "--orca")), err.toString())

        assertTrue(out.contains("opened $merged in Orca with "), out.toString())
    }

    @Test
    fun `clean compares a detached worktree with the main branch`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, porcelain.replace("branch refs/heads/feature/TASK-1", "detached")) else null
        }

        assertEquals(0, cli(executor).run(listOf("clean")), err.toString())

        assertTrue(out.contains("would remove $merged"), out.toString())
    }

    private val notMerged = repositoryExecutor { command, directory ->
        if ("rev-list" in command && directory == merged) Executor.ok(command, "0\t1") else null
    }

    @Test
    fun `clean with delete derived data and nothing to remove still deletes the orphans`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val derivedData = FakeDerivedDataSource(existing = listOf(orphan))

        assertEquals(0, cli(notMerged, provisioning = xcodeProvisioning(), derivedDataSource = derivedData).run(listOf("clean", "--yes", "--delete-derived-data")), err.toString())

        assertEquals(listOf(orphan.path), derivedData.deleted)
    }

    @Test
    fun `clean with delete derived data skips it without the Xcode provider or DerivedData`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj")
        val unsupported = FakeDerivedDataSource(supported = false, existing = listOf(orphan))
        val undeclared = FakeDerivedDataSource(existing = listOf(orphan))

        cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = unsupported).run(listOf("clean", "--yes", "--delete-derived-data"))
        cli(repositoryExecutor(), derivedDataSource = undeclared).run(listOf("clean", "--yes", "--delete-derived-data"))

        assertTrue(unsupported.deleted.isEmpty() && undeclared.deleted.isEmpty())
    }

    @Test
    fun `clean with delete derived data goes on when DerivedData can't be listed`() {
        val derivedData = FakeDerivedDataSource().also { it.onFolders = { throw java.io.IOException("DerivedData is unreadable") } }

        cli(notMerged, provisioning = xcodeProvisioning(), derivedDataSource = derivedData).run(listOf("clean", "--delete-derived-data"))

        assertTrue(err.contains("shogun: couldn't list DerivedData: DerivedData is unreadable"), err.toString())
        assertTrue(out.contains("Nothing to clean up."), out.toString())
    }

    @Test
    fun `clean down compose projects reports what it couldn't take down, a missing Docker and json`() {
        val failing = FakeComposeProjectSource(listOf(composeProject("main-repo-task-1", "$merged/compose.yaml")), failingDowns = mapOf("main-repo-task-1" to "container is busy"))
        val noDocker = FakeComposeProjectSource(unavailable = "docker isn't running")
        val working = FakeComposeProjectSource(listOf(composeProject("main-repo-task-1", "$merged/compose.yaml")))

        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = failing).run(listOf("clean", "--yes", "--down-compose-projects"))
        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = noDocker).run(listOf("clean", "--yes", "--down-compose-projects"))
        out.clear()
        cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = working).run(listOf("clean", "--yes", "--down-compose-projects", "--json"))

        assertTrue(err.contains("couldn't take down Compose project main-repo-task-1: container is busy"), err.toString())
        assertTrue(err.contains("Docker isn't available (docker isn't running)"), err.toString())
        assertEquals(listOf("main-repo-task-1"), jsonOut().getValue("providers").jsonObject.getValue("composeProjectsDown").jsonArray.map { it.jsonPrimitive.content })
    }

    private val simulatorsDeclared = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
    )

    @Test
    fun `clean delete simulators goes on when the simulators can't be read or deleted`() {
        environmentStore.resourcesByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("ios-simulator" to "SIM-MERGED")
        appleSimulators.addExisting("SIM-MERGED", "ShogunAi · main-repo · TASK-1")
        appleSimulators.devicesFailure = IllegalStateException("simctl is broken")

        cli(environmentExecutor(), provisioning = simulatorsDeclared).run(listOf("clean", "--yes", "--delete-simulators"))

        assertTrue(err.contains("shogun: couldn't read simulators: simctl is broken"), err.toString())
        assertTrue(err.contains("shogun: couldn't look for orphaned simulators: simctl is broken"), err.toString())
        appleSimulators.devicesFailure = null
        appleSimulators.deleteFailure = IllegalStateException("simctl can't delete")
        err.clear()
        cli(environmentExecutor(), provisioning = simulatorsDeclared).run(listOf("clean", "--yes", "--delete-simulators"))
        assertTrue(err.contains("shogun: couldn't delete simulators: simctl can't delete"), err.toString())
    }

    @Test
    fun `clean delete simulators with no simulator deletes nothing`() {
        assertEquals(0, cli(environmentExecutor(), provisioning = simulatorsDeclared).run(listOf("clean", "--yes", "--delete-simulators")), err.toString())

        assertTrue(appleSimulators.deleted.isEmpty())
    }

    @Test
    fun `a failure without a message is named by its type`() {
        val executor = repositoryExecutor { command, directory ->
            if (directory == merged && "status" in command) throw UnsupportedOperationException() else null
        }

        cli(executor).run(listOf("status"))

        assertTrue(out.contains("$merged  feature/TASK-1  origin=shogunai  status-unavailable (UnsupportedOperationException)"), out.toString())
    }

    @Test
    fun `provision names the pods of a repository's root folder`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.lastOrNull() == ":(glob)**/Podfile.lock") Executor.ok(command, "Podfile.lock\u0000") else null
        }

        assertEquals(0, cli(executor, provisioning = podsProvisioning, fileManager = podsFileManager(merged), workingDirectory = merged).run(listOf("provision")), err.toString())

        assertTrue(out.contains("Pods: pod install needed (the base has no pods)\n"), out.toString())
    }

    @Test
    fun `provision says when the pods couldn't be prepared`() {
        val executor = repositoryExecutor { command, _ ->
            if (command.lastOrNull() == ":(glob)**/Podfile.lock") throw CommandExecutionException(command, IllegalStateException("git is missing")) else null
        }

        assertEquals(0, cli(executor, provisioning = podsProvisioning, fileManager = podsFileManager(merged), workingDirectory = merged).run(listOf("provision")), err.toString())

        assertTrue(out.contains("couldn't prepare the pods: "), out.toString())
    }

    private fun failingInstallThenListing(listing: (List<String>) -> CommandResult): Executor {
        var installed = false
        return linkingExecutor { command ->
            installed = true
            Executor.fail(command, stderr = "ENOTFOUND", exitCode = 2)
        }.let { linking ->
            Executor { command, directory ->
                if (installed && command.take(3) == listOf("git", "worktree", "list")) listing(command) else runBlocking { linking.respond(command, directory) }
            }
        }
    }

    @Test
    fun `new json leaves the branch null when the failed worktree can't be listed again`() {
        val unlisted = failingInstallThenListing { Executor.fail(it, "fatal: boom") }
        val missing = failingInstallThenListing { Executor.ok(it, porcelain) }
        val detached = failingInstallThenListing { Executor.ok(it, porcelain + "\n\nworktree $worktreesRoot/TASK-123\nHEAD 4444444444444444444444444444444444444444\ndetached\n") }

        listOf(unlisted, missing, detached).forEach { executor ->
            out.clear()
            assertEquals(1, cli(executor, provisioning = linkingProvisioning, trust = approvedInstall).run(listOf("new", "TASK-123", "--json")))
            assertEquals(JsonNull, jsonOut().getValue("branch"))
        }
    }

    private fun emulatorsOfWorktrees() = repositoryExecutor { command, directory ->
        if ("--git-dir" in command) {
            val admin = when (directory) {
                merged -> "$base/.git/worktrees/TASK-1"
                dirty -> "$base/.git/worktrees/spike"
                else -> "$base/.git"
            }
            Executor.ok(command, "$admin\n$base/.git\n")
        } else {
            null
        }
    }

    private val emulatorsDeclared = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))),
    )

    @Test
    fun `clean stop emulators goes on when the emulators can't be read or stopped and skips a stopped one`() {
        environmentStore.portsByAdminDirectory["$base/.git/worktrees/TASK-1"] = mapOf("emulator" to 5556)
        androidSdk.missing = true

        assertEquals(0, cli(emulatorsOfWorktrees(), provisioning = emulatorsDeclared).run(listOf("clean", "--yes", "--stop-emulators")), err.toString())
        assertTrue(err.contains("shogun: couldn't read emulators: "), err.toString())

        androidSdk.missing = false
        androidSdk.states["emulator-5556"] = EmulatorState.STOPPED
        out.clear()
        cli(emulatorsOfWorktrees(), provisioning = emulatorsDeclared).run(listOf("clean", "--stop-emulators"))
        assertFalse(out.contains("would stop emulator"), out.toString())

        androidSdk.states["emulator-5556"] = EmulatorState.RUNNING
        androidSdk.stopFailure = IllegalStateException("adb is gone")
        err.clear()
        cli(emulatorsOfWorktrees(), provisioning = emulatorsDeclared).run(listOf("clean", "--yes", "--stop-emulators"))
        assertTrue(err.contains("shogun: couldn't stop emulators: adb is gone"), err.toString())
    }

    @Test
    fun `clean stop daemons goes on when the daemons can't be listed or stopped`() {
        val gradle = FakeGradleDaemonSource(failure = WorktreeError.ProcessListingFailed(listOf("jps"), 1))
        val maven = FakeMavenDaemonSource(failure = WorktreeError.ProcessListingFailed(listOf("ps"), 1))

        cli(repositoryExecutor(), daemons = gradle, mavenDaemons = maven).run(listOf("clean", "--yes", "--stop-gradle-daemons", "--stop-maven-daemons"))

        assertTrue(err.contains("shogun: couldn't list Gradle daemons: "), err.toString())
        assertTrue(err.contains("shogun: couldn't list Maven daemons: "), err.toString())
    }

    @Test
    fun `clean stop daemons says when stopping them failed`() {
        val gradle = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes, lastBuildDirectory = merged)), laterFailure = WorktreeError.ProcessListingFailed(listOf("jps"), 1))
        val maven = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes, workingDirectory = merged)), laterFailure = WorktreeError.ProcessListingFailed(listOf("ps"), 1))

        cli(repositoryExecutor(), daemons = gradle, mavenDaemons = maven).run(listOf("clean", "--yes", "--stop-gradle-daemons", "--stop-maven-daemons", "--json"))

        assertTrue(err.contains("shogun: couldn't stop Gradle daemons: "), err.toString())
        assertTrue(err.contains("shogun: couldn't stop Maven daemons: "), err.toString())
        assertEquals(emptyList(), jsonOut().getValue("providers").jsonObject.getValue("gradleDaemonsStopped").jsonArray.toList())
    }

    @Test
    fun `compose commands need the provider, also when the declaration can't be read`() {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(base))

        assertEquals(1, cli(repositoryExecutor(), provisioning = unreadable).run(listOf("compose")))
        assertEquals(1, cli(repositoryExecutor()).run(listOf("compose", "up")))
        assertEquals(1, cli(repositoryExecutor()).run(listOf("compose", "prune")))

        assertEquals(3, err.lines().count { it.contains("doesn't declare the docker-compose provider") }, err.toString())
    }

    @Test
    fun `compose names a project without a status as unknown and prunes leftovers without volumes plainly`() {
        val projects = FakeComposeProjectSource(
            listOf(ComposeProject("main-repo-task-1", "", listOf("$merged/compose.yaml"))),
            resources = listOf(leftover(ComposeResourceKind.NETWORK, "main-repo-task-9_default")),
        )

        assertEquals(0, cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = projects, composeRegistry = removedRegistry).run(listOf("compose")), err.toString())

        assertTrue(out.contains("main-repo-task-1  status=unknown  worktree=$merged"), out.toString())
        assertTrue(out.contains("Run 'shogun compose prune' to see what it removes"), out.toString())
    }

    @Test
    fun `compose up prints Compose's standard output and reports a failure in json`() {
        val projects = FakeComposeProjectSource(standardOutput = "api listening")
        val failing = FakeComposeProjectSource(failingRun = "port is already allocated")

        assertEquals(0, cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = projects, workingDirectory = merged).run(listOf("compose", "up")))
        assertTrue(out.contains("api listening\n"), out.toString())
        out.clear()
        assertEquals(1, cli(environmentExecutor(), provisioning = composeDeclared, composeProjects = failing, workingDirectory = merged).run(listOf("compose", "up", "--json")))
        assertEquals(JsonPrimitive(false), jsonOut().getValue("succeeded"))
    }

    @Test
    fun `compose prune without yes plans the volumes too with volumes and says how when only volumes are left`() {
        val volume = leftover(ComposeResourceKind.VOLUME, "main-repo-task-9_db-data")

        cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = FakeComposeProjectSource(resources = listOf(volume)), composeRegistry = removedRegistry).run(listOf("compose", "prune"))
        assertTrue(out.contains("Run 'shogun compose prune --volumes --yes' to remove the volumes."), out.toString())
        out.clear()
        cli(repositoryExecutor(), provisioning = composeDeclared, composeProjects = FakeComposeProjectSource(resources = listOf(volume)), composeRegistry = removedRegistry).run(listOf("compose", "prune", "--volumes"))
        assertTrue(out.contains("would remove volume main-repo-task-9_db-data"), out.toString())
    }

    @Test
    fun `compose down with nothing to take down answers in json`() {
        assertEquals(0, cli(repositoryExecutor(), provisioning = composeDeclared).run(listOf("compose", "down", "--json")), err.toString())

        assertEquals(emptyList(), jsonOut().getValue("takenDown").jsonArray.toList())
    }

    @Test
    fun `clean without yes lists no Compose project when Docker isn't available`() {
        val projects = FakeComposeProjectSource(unavailable = "docker isn't running")

        assertEquals(0, cli(cleanableExecutor(), provisioning = composeDeclared, composeProjects = projects).run(listOf("clean", "--down-compose-projects")), err.toString())

        assertFalse(out.contains("would take down"), out.toString())
    }

    private val listingFails = repositoryExecutor { command, _ ->
        if (command.take(3) == listOf("git", "worktree", "list")) Executor.fail(command, "fatal: boom") else null
    }

    @Test
    fun `gradle and maven list the daemons unattributed when the worktrees can't be listed`() {
        val gradle = FakeGradleDaemonSource(listOf(gradleDaemon(10, DaemonState.Unknown, lastBuildDirectory = merged)))
        val maven = FakeMavenDaemonSource(listOf(mavenDaemon(20, DaemonState.Unknown, workingDirectory = merged)))

        assertEquals(0, cli(listingFails, daemons = gradle).run(listOf("gradle", "--json")), err.toString())
        assertEquals(JsonNull, jsonOut().getValue("daemons").jsonArray.single().jsonObject.getValue("worktree"))
        out.clear()
        assertEquals(0, cli(listingFails, mavenDaemons = maven).run(listOf("maven", "--json")), err.toString())
        assertEquals(JsonNull, jsonOut().getValue("daemons").jsonArray.single().jsonObject.getValue("worktree"))
    }

    @Test
    fun `maven names daemons of removed worktrees, other projects and unknown states`() {
        val project = project.copy(config = project.config.copy(worktreesRoot = ""))
        val maven = FakeMavenDaemonSource(
            listOf(
                mavenDaemon(20, DaemonState.Unknown, workingDirectory = "$worktreesRoot/TASK-9"),
                mavenDaemon(21, DaemonState.Untracked, workingDirectory = "/home/dev/elsewhere"),
            ),
        )

        assertEquals(0, cli(repositoryExecutor(), projects = listOf(project), mavenDaemons = maven).run(listOf("maven")), err.toString())

        assertTrue(out.lines().any { it.startsWith("20  ") && it.contains("state=unknown") && it.contains("worktree=removed") }, out.toString())
        assertTrue(out.lines().any { it.startsWith("21  ") && it.contains("worktree=other-project") }, out.toString())
    }

    @Test
    fun `maven without a worktrees folder nor linked worktrees attributes nothing to removed worktrees`() {
        val project = project.copy(config = project.config.copy(worktreesRoot = ""))
        val onlyMain = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) Executor.ok(command, "worktree $base\nHEAD 1111111111111111111111111111111111111111\nbranch refs/heads/main\n") else null
        }
        val topLevel = repositoryExecutor { command, _ ->
            if (command.take(3) == listOf("git", "worktree", "list")) {
                Executor.ok(command, "worktree $base\nHEAD 1111111111111111111111111111111111111111\nbranch refs/heads/main\n\nworktree /TASK-1\nHEAD 2222222222222222222222222222222222222222\nbranch refs/heads/feature/TASK-1\n")
            } else {
                null
            }
        }
        val maven = FakeMavenDaemonSource(listOf(mavenDaemon(20, DaemonState.Unknown, workingDirectory = "$worktreesRoot/TASK-9")))

        assertEquals(0, cli(onlyMain, projects = listOf(project), mavenDaemons = maven).run(listOf("maven")), err.toString())
        assertEquals(0, cli(topLevel, projects = listOf(project), mavenDaemons = maven).run(listOf("maven")), err.toString())

        assertFalse(out.contains("worktree=removed"), out.toString())
    }

    @Test
    fun `maven stop names a process that isn't a Maven daemon`() {
        assertEquals(1, cli(repositoryExecutor()).run(listOf("maven", "stop", "99")))

        assertTrue(err.contains("shogun: 99 isn't a Maven daemon"), err.toString())
    }

    @Test
    fun `status lines show detached and missing worktrees, the upstream and agents without details`() {
        val executor = repositoryExecutor { command, directory ->
            when {
                command.take(3) == listOf("git", "worktree", "list") ->
                    Executor.ok(command, porcelain.replace("branch refs/heads/worktree-spike\nlocked claude session", "detached\nprunable gitdir file points to non-existent location") + "\n\nworktree $worktreesRoot/TASK-2\nHEAD 4444444444444444444444444444444444444444\ndetached\n")
                "rev-list" in command && command.last() == "@{upstream}...HEAD" && directory == merged -> Executor.ok(command, "1\t0")
                command.first() == "lsof" -> Executor.ok(command, "p4242\nn$merged\n")
                command.first() == "ps" -> Executor.ok(command, "4242 /usr/local/bin/claude\n")
                else -> null
            }
        }

        assertEquals(0, cli(executor).run(listOf("status")), err.toString())

        val lines = out.lines()
        assertTrue(lines.any { it.startsWith("$dirty  (detached)") && it.endsWith("folder-missing") }, out.toString())
        assertTrue(lines.any { it.startsWith("$worktreesRoot/TASK-2  (detached)") }, out.toString())
        assertTrue(lines.any { it.startsWith(merged) && it.contains("agents=claude") && it.contains("ahead=0 behind=1  base-ahead") }, out.toString())
    }

    @Test
    fun `paths that can't be canonicalized are compared as given`() {
        val canonicalPath: (String) -> String = { throw java.io.IOException("unreadable") }

        assertEquals(1, cli(repositoryExecutor(), canonicalPath = canonicalPath, workingDirectory = merged).run(listOf("base")))
        assertTrue(err.contains("no base is recorded for feature/TASK-1"), err.toString())
    }

    @Test
    fun `gradle names daemons in an unknown state and of other projects`() {
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, DaemonState.Unknown, lastBuildDirectory = "/home/dev/elsewhere")))

        val fileManager = FakeFileManager(existing = listOf(base, "/home/dev/elsewhere"))

        assertEquals(0, cli(repositoryExecutor(), daemons = daemons, fileManager = fileManager).run(listOf("gradle")), err.toString())

        assertTrue(out.lines().any { it.startsWith("10  ") && it.contains("state=unknown") && it.contains("worktree=other-project") }, out.toString())
    }

    @Test
    fun `gradle outside a repository and with an unlistable project still lists the daemons`() {
        val outside = Executor { command, directory -> if (directory == "/tmp" || directory == "/home/dev/projects/other") Executor.fail(command, "fatal: not a git repository", 128) else null }
        val other = Project("other", "Other", ProjectConfig(baseRepositoryPath = "/home/dev/projects/other", worktreesRoot = "", secretFiles = emptyList()))
        val holder = HoldingBuild("/home/dev/elsewhere", null, GradleClient(99, listOf("build"), ancestors = listOf(1L)))
        val daemons = FakeGradleDaemonSource(listOf(gradleDaemon(10, DaemonState.Busy, lastBuildDirectory = "/home/dev/elsewhere").copy(holder = holder)))
        val fileManager = FakeFileManager(existing = listOf(base, "/home/dev/elsewhere"))

        assertEquals(0, cli(outside, projects = listOf(other, project), workingDirectory = "/tmp", daemons = daemons, fileManager = fileManager).run(listOf("gradle")), err.toString())

        assertTrue(out.lines().any { it.startsWith("10  ") }, out.toString())
    }

    @Test
    fun `hooks uninstall asks before removing them and hooks status outside a repository shows the user scope only`() {
        val files = FakeFileManager(existing = listOf(base))
        cli(repositoryExecutor(), fileManager = files).run(listOf("hooks", "install", "--yes"))
        err.clear()

        assertEquals(0, cli(repositoryExecutor(), fileManager = files, answer = "y").run(listOf("hooks", "uninstall")))
        assertTrue(err.contains("Remove them? [y/N] "), err.toString())
        out.clear()
        val outside = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }
        assertEquals(0, cli(outside, fileManager = files, workingDirectory = "/tmp", herdr = withoutHerdr()).run(listOf("hooks", "status")), err.toString())
        assertEquals(1, out.lines().count { it.isNotBlank() }, out.toString())
    }

    @Test
    fun `gradle and xcode treat an unreadable declaration as no provider`() {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(base))

        assertEquals(0, cli(repositoryExecutor(), provisioning = unreadable).run(listOf("gradle")), err.toString())
        assertEquals(0, cli(repositoryExecutor(), provisioning = unreadable).run(listOf("xcode")), err.toString())

        assertFalse(out.contains(ShogunCli.BUILD_CACHE_NOTICE), out.toString())
        assertTrue(out.contains("The Xcode provider isn't active."), out.toString())
    }

    @Test
    fun `gradle reminds a repository declaring Gradle to turn on the build cache`() {
        assertEquals(0, cli(repositoryExecutor(), provisioning = declaring(RepositoryProviders(gradle = GradleProvider()))).run(listOf("gradle")), err.toString())

        assertTrue(out.contains(ShogunCli.BUILD_CACHE_NOTICE), out.toString())
    }

    private val outsideRepository = Executor { command, _ -> Executor.fail(command, "fatal: not a git repository", 128) }

    @Test
    fun `xcode commands outside a repository or without DerivedData say the provider isn't active`() {
        val unsupported = FakeDerivedDataSource(supported = false)

        listOf(listOf("xcode"), listOf("xcode", "clean"), listOf("xcode", "trim")).forEach { args ->
            assertEquals(0, cli(outsideRepository, workingDirectory = "/tmp").run(args), err.toString())
            assertEquals(0, cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = unsupported).run(args), err.toString())
        }
        assertEquals(0, cli(outsideRepository, workingDirectory = "/tmp").run(listOf("xcode", "trim", "--json")), err.toString())

        assertEquals(6, out.lines().count { it == "The Xcode provider isn't active." }, out.toString())
    }

    @Test
    fun `xcode counts folders without a measured size or packages as empty`() {
        val project = "$base/iosApp/iosApp.xcodeproj"
        val main = FakeDerivedDataSource.derivedData("Main-hash", project, sizeBytes = null)
        val gone = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/Gone.xcodeproj", sizeBytes = null)
        val derivedData = FakeDerivedDataSource(existing = listOf(main, gone), existingProjects = setOf(project), cacheBytes = null)
        derivedData.failSizeFor = setOf(main.path, gone.path)

        assertEquals(0, cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = derivedData).run(listOf("xcode")), err.toString())

        assertTrue(out.lines().contains("$base  0 B"), out.toString())
        assertTrue(out.lines().contains("orphans: 1 (0 B)"), out.toString())
        assertTrue(out.lines().contains("compilation cache: 0 B"), out.toString())
    }

    @Test
    fun `xcode trim uses the default settings when they can't be read`() {
        resourceLimits.loadFailure = IllegalStateException("settings are unreadable")

        assertEquals(0, cli(repositoryExecutor(), provisioning = xcodeProvisioning(), derivedDataSource = FakeDerivedDataSource()).run(listOf("xcode", "trim")), err.toString())
    }

    @Test
    fun `xcode trim keeps the folders of worktrees whose agents work or wait and reports what it couldn't delete`() {
        val gigabyte = 1_073_741_824L
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", null)
        val stuck = FakeDerivedDataSource.derivedData("Stuck-hash", "/home/dev/projects/stuck/App.xcodeproj", 2 * gigabyte)
        val working = FakeDerivedDataSource.derivedData("Merged-hash", "$merged/App.xcodeproj", 10 * gigabyte)
        val waiting = FakeDerivedDataSource.derivedData("Spike-hash", "$dirty/App.xcodeproj", 10 * gigabyte)
        val (derivedData, provisioning) = trimSetup(1, orphan, stuck, working, waiting)
        derivedData.existingProjects = setOf("$merged/App.xcodeproj", "$dirty/App.xcodeproj")
        derivedData.failDeletionFor = setOf(stuck.path)
        val agents = repositoryExecutor { command, _ ->
            when (command.first()) {
                "lsof" -> Executor.ok(command, "p4242\ncclaude\nfcwd\nn$merged\np4243\ncclaude\nfcwd\nn$dirty\np4244\ncclaude\nfcwd\nn$base\n")
                "ps" -> Executor.ok(command, "4242 /home/dev/.local/bin/claude\n4243 /home/dev/.local/bin/claude\n4244 /home/dev/.local/bin/claude\n")
                else -> null
            }
        }
        val sessions = FakeAgentSessionStore(
            mapOf(
                merged to listOf(AgentSessionRecord("s1", "claude", AgentState.WORKING, now.toEpochMilli(), null, 4242L)),
                dirty to listOf(AgentSessionRecord("s2", "claude", AgentState.BLOCKED, now.toEpochMilli(), null, 4243L)),
                base to listOf(AgentSessionRecord("s3", "claude", AgentState.DONE, now.toEpochMilli(), null, 4244L)),
            ),
        )

        val exitCode = cli(agents, provisioning = provisioning, derivedDataSource = derivedData, sessionStore = sessions).run(listOf("xcode", "trim"))

        assertEquals(1, exitCode)
        assertTrue(out.contains("released ${orphan.path}  0 B"), out.toString())
        assertTrue(out.contains("quota still exceeded; worktrees in use: "), out.toString())
        assertTrue(err.contains("couldn't delete ${stuck.path}"), err.toString())
    }

    @Test
    fun `xcode trim goes on when running agents or another project's worktrees can't be read`() {
        val other = Project("other", "Other", ProjectConfig(baseRepositoryPath = "/home/dev/projects/other", worktreesRoot = "", secretFiles = emptyList()))
        val failing = repositoryExecutor { command, directory ->
            when {
                command.first() == "ps" -> throw CommandExecutionException(command, IllegalStateException("ps is missing"))
                directory == "/home/dev/projects/other" && command.take(3) == listOf("git", "worktree", "list") -> Executor.fail(command, "fatal: boom")
                else -> null
            }
        }
        val (derivedData, provisioning) = trimSetup(12)

        assertEquals(0, cli(failing, projects = listOf(project, other), provisioning = provisioning, derivedDataSource = derivedData).run(listOf("xcode", "trim")), err.toString())
    }

    @Test
    fun `stacks shows a stack without providers by its evidence alone`() {
        val fileManager = FakeFileManager(existing = listOf(base, "$base/Package.swift"))

        cli(repositoryExecutor(), fileManager = fileManager, derivedDataSource = FakeDerivedDataSource(supported = false)).run(listOf("stacks"))

        assertEquals("Xcode  evidence=Package.swift\n", out.toString())
    }

    @Test
    fun `stop with nothing running says so and names what it couldn't stop`() {
        assertEquals(0, cli(repositoryExecutor()).run(listOf("gradle", "stop")), err.toString())
        assertEquals(0, cli(repositoryExecutor()).run(listOf("maven", "stop")), err.toString())

        assertTrue(out.contains("No Maven daemons running."), out.toString())
    }

    @Test
    fun `compose down with nothing to take down says so`() {
        assertEquals(0, cli(repositoryExecutor(), provisioning = composeDeclared).run(listOf("compose", "down")), err.toString())

        assertEquals("No Compose projects to take down.\n", out.toString())
    }

    @Test
    fun `xcode trim counts and releases folders whose size can't be measured as empty`() {
        val orphan = FakeDerivedDataSource.derivedData("Gone-hash", "/home/dev/projects/gone/App.xcodeproj", null)
        val big = FakeDerivedDataSource.derivedData("Big-hash", "/home/dev/projects/big/App.xcodeproj", 20 * 1_073_741_824L)
        val (derivedData, provisioning) = trimSetup(1, orphan, big)
        derivedData.failSizeFor = setOf(orphan.path)

        assertEquals(0, cli(repositoryExecutor(), provisioning = provisioning, derivedDataSource = derivedData).run(listOf("xcode", "trim")), err.toString())

        assertTrue(out.contains("released ${orphan.path}  0 B"), out.toString())
    }

    @Test
    fun `stop without process ids reports what it stopped, kept or couldn't stop`() {
        val gradle = FakeGradleDaemonSource(listOf(gradleDaemon(10, idleSinceTenMinutes), gradleDaemon(11, DaemonState.Busy), gradleDaemon(12, idleSinceTenMinutes)))
        val maven = FakeMavenDaemonSource(listOf(mavenDaemon(20, idleSinceTenMinutes), mavenDaemon(21, DaemonState.Busy), mavenDaemon(22, idleSinceTenMinutes)))
        val killing = repositoryExecutor { command, _ -> if (command == listOf("kill", "12") || command == listOf("kill", "22")) Executor.fail(command, "operation not permitted") else null }

        assertEquals(1, cli(killing, daemons = gradle).run(listOf("gradle", "stop")))
        assertEquals(1, cli(killing, mavenDaemons = maven).run(listOf("maven", "stop")))
        assertEquals(1, cli(repositoryExecutor(), daemons = gradle).run(listOf("gradle", "stop", "99")))

        assertFalse(out.contains("No Gradle or Kotlin daemons running.") || out.contains("No Maven daemons running."), out.toString())
        assertTrue(err.contains("shogun: 99 isn't a Gradle or Kotlin daemon"), err.toString())
    }

    @Test
    fun `clean deletes orphaned simulators even when no worktree is removed`() {
        appleSimulators.addExisting("SIM-ORPHAN", "ShogunAi · main-repo · TASK-0")
        val executor = repositoryExecutor { command, directory ->
            when {
                "rev-list" in command && directory == merged -> Executor.ok(command, "0\t1")
                command.contains("--path-format=absolute") && directory != null -> {
                    val admin = if (directory == base) "$base/.git" else "$base/.git/worktrees/${directory.substringAfterLast('/')}"
                    Executor.ok(command, "$admin\n$base/.git\n")
                }
                else -> null
            }
        }

        assertEquals(0, cli(executor, provisioning = simulatorsDeclared).run(listOf("clean", "--yes", "--delete-simulators")), err.toString())

        assertEquals(listOf("SIM-ORPHAN"), appleSimulators.deleted)
    }

    @Test
    fun `stop without process ids says nothing is running only when it neither stopped, kept nor failed one`() {
        val killing = repositoryExecutor { command, _ -> if (command.first() == "kill") Executor.fail(command, "operation not permitted") else null }

        cli(repositoryExecutor(), daemons = FakeGradleDaemonSource(listOf(gradleDaemon(11, DaemonState.Busy)))).run(listOf("gradle", "stop"))
        cli(killing, daemons = FakeGradleDaemonSource(listOf(gradleDaemon(12, idleSinceTenMinutes)))).run(listOf("gradle", "stop"))
        cli(repositoryExecutor(), mavenDaemons = FakeMavenDaemonSource(listOf(mavenDaemon(21, DaemonState.Busy)))).run(listOf("maven", "stop"))
        cli(killing, mavenDaemons = FakeMavenDaemonSource(listOf(mavenDaemon(22, idleSinceTenMinutes)))).run(listOf("maven", "stop"))

        assertFalse(out.contains("No Gradle or Kotlin daemons running.") || out.contains("No Maven daemons running."), out.toString())
    }
}
