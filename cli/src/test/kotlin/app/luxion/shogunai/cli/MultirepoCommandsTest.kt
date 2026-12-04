package app.luxion.shogunai.cli

import app.luxion.shogunai.engine.ShogunEngine
import app.luxion.shogunai.domain.FakeAgentSessionStore
import app.luxion.shogunai.domain.FakeClaudeSessionRegistry
import app.luxion.shogunai.domain.FakeAndroidSdk
import app.luxion.shogunai.domain.FakeAppleSimulators
import app.luxion.shogunai.domain.FakeDerivedDataSource
import app.luxion.shogunai.domain.FakeEnvironmentStateStore
import app.luxion.shogunai.domain.FakeFileManager
import app.luxion.shogunai.domain.FakeGitRepositories
import app.luxion.shogunai.domain.FakeGradleDaemonSource
import app.luxion.shogunai.domain.FakeHerdrClient
import app.luxion.shogunai.domain.FakeHerdrConfigSource
import app.luxion.shogunai.domain.FakeOrcaClient
import app.luxion.shogunai.domain.FakeToolPreferenceRepository
import app.luxion.shogunai.domain.FakeKmpTestWiring
import app.luxion.shogunai.domain.FakeMachineCapacity
import app.luxion.shogunai.domain.FakeMultirepoSource
import app.luxion.shogunai.domain.FakePortProbe
import app.luxion.shogunai.domain.FakeProjectRepository
import app.luxion.shogunai.domain.FakeRepositoryProvisioningSource
import app.luxion.shogunai.domain.FakeResourceLimitsRepository
import app.luxion.shogunai.domain.FakeRepositoryTrust
import app.luxion.shogunai.domain.ScriptedShellCommandExecutor
import app.luxion.shogunai.domain.io.RepositoryTrust
import app.luxion.shogunai.domain.executor.CommandExecutionException
import app.luxion.shogunai.domain.executor.CommandResult
import app.luxion.shogunai.domain.executor.ShellCommandExecutor
import app.luxion.shogunai.domain.model.RepositoryApprovalSubject
import app.luxion.shogunai.domain.model.AgentLaunchConfig
import app.luxion.shogunai.domain.model.ClaudeSession
import app.luxion.shogunai.domain.model.EnvironmentDeclaration
import app.luxion.shogunai.domain.model.OrcaTerminal
import app.luxion.shogunai.domain.model.OrcaWorktree
import app.luxion.shogunai.domain.model.RepositoryProvisioning
import app.luxion.shogunai.domain.model.RepositoryProviders
import app.luxion.shogunai.domain.model.XcodeProvider
import app.luxion.shogunai.domain.model.SharedVariablesDeclaration
import app.luxion.shogunai.domain.usecase.ResolveMultirepoUseCase
import app.luxion.shogunai.domain.model.approvalSubject
import app.luxion.shogunai.domain.model.parseEnvironmentVariable
import app.luxion.shogunai.domain.model.HerdrWorkspace
import app.luxion.shogunai.domain.model.HerdrPane
import app.luxion.shogunai.domain.model.CapacityProfile
import app.luxion.shogunai.domain.model.MultirepoDeclaration
import app.luxion.shogunai.domain.model.Project
import app.luxion.shogunai.domain.model.ProjectConfig
import app.luxion.shogunai.domain.model.ResourceSettings
import app.luxion.shogunai.domain.model.RunnerId
import app.luxion.shogunai.domain.model.WorkspaceSetting
import app.luxion.shogunai.domain.model.WorktreeError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MultirepoCommandsTest {

    private val folder = "/home/dev/projects/product"
    private val worktreesRoot = "/home/dev/projects/product-worktrees"
    private val appBase = "$folder/product-app"
    private val apiBase = "$folder/product-api"
    private val docsBase = "$folder/product-docs"
    private val git = FakeGitRepositories()
    private val app = git.repository(appBase)
    private val api = git.repository(apiBase)
    private val docs = git.repository(docsBase, mainBranch = "main")
    private val declaration = MultirepoDeclaration(
        repos = linkedMapOf("app" to "product-app", "api" to "product-api", "docs" to "product-docs"),
        worktreesRoot = "../product-worktrees",
        defaultRepos = listOf("app", "api"),
    )
    private val source = FakeMultirepoSource(mapOf(folder to declaration))
    private val projects = FakeProjectRepository(
        listOf(
            Project("app", "product-app", ProjectConfig(appBase, "$worktreesRoot/app", emptyList())),
            Project("api", "product-api", ProjectConfig(apiBase, "$worktreesRoot/api", emptyList())),
            Project("docs", "product-docs", ProjectConfig(docsBase, "$worktreesRoot/docs", emptyList())),
        ),
    )
    private val fileManager = FakeFileManager(existing = listOf(folder, appBase, apiBase, docsBase, "/src/web", "$folder/stray"))
    private val herdr = FakeHerdrClient()
    private val out = StringBuilder()
    private val err = StringBuilder()
    private val envFile = Files.createTempFile("claude-env", ".sh")
    private val environmentStore = FakeEnvironmentStateStore()

    @AfterTest
    fun tearDown() {
        Files.deleteIfExists(envFile)
    }

    private fun cli(
        workingDirectory: String = folder,
        input: String = "",
        answer: String? = null,
        herdrClient: FakeHerdrClient = herdr,
        multirepos: FakeMultirepoSource = source,
        sessionStore: FakeAgentSessionStore = FakeAgentSessionStore(),
        claudeSessions: FakeClaudeSessionRegistry = FakeClaudeSessionRegistry(),
        provisioning: FakeRepositoryProvisioningSource = FakeRepositoryProvisioningSource(),
        trust: RepositoryTrust = RepositoryTrust.NONE,
        orca: FakeOrcaClient = FakeOrcaClient(installed = false),
        runner: FakeToolPreferenceRepository = FakeToolPreferenceRepository(),
        executor: ShellCommandExecutor = git,
        files: app.luxion.shogunai.domain.io.FileManager = fileManager,
    ) = ShogunCli(
        engine = ShogunEngine(
            cliEnginePorts(
                executor = executor,
                fileManager = files,
                projectRepository = projects,
                provisioningSource = provisioning,
                gradleDaemons = FakeGradleDaemonSource(),
                gradleUserHome = "/home/dev/.gradle",
                environmentStateStore = environmentStore,
                portProbe = FakePortProbe(),
                androidSdk = FakeAndroidSdk(),
                appleSimulators = FakeAppleSimulators(),
                kmpTestWiring = FakeKmpTestWiring(),
                resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE)),
                machineCapacity = FakeMachineCapacity(),
                derivedData = FakeDerivedDataSource(),
                herdrConfig = FakeHerdrConfigSource(),
                orca = orca,
                workingDirectory = workingDirectory,
                environment = hostEnvironment(variables = mapOf("CLAUDE_ENV_FILE" to envFile.toString())),
                herdr = herdrClient,
                agentSessions = sessionStore,
                multirepos = multirepos,
                claudeSessions = claudeSessions,
                trust = trust,
            ),
        ),
        workingDirectory = workingDirectory,
        out = out,
        err = err,
        readInput = { input },
        canonicalPath = { it.trimEnd('/') },
        environment = hostEnvironment(variables = mapOf("CLAUDE_ENV_FILE" to envFile.toString())),
        toolPreferences = runner,
        herdrAgentStartTimeout = 100.milliseconds,
        readAnswer = { answer },
        isClaudeProcessAlive = { true },
    )

    private fun json(): JsonObject = Json.parseToJsonElement(out.toString().trim()).jsonObject

    private fun groupTask1(merged: Boolean = false) = with(git) {
        app.worktree("$worktreesRoot/app/TASK-1", "feature/TASK-1", merged)
        api.worktree("$worktreesRoot/api/TASK-1", "feature/TASK-1", merged)
    }

    @Test
    fun `new in the multirepo folder creates the default repositories' worktrees from their bases`() {
        val exitCode = cli().run(listOf("new", "TASK-12"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("$worktreesRoot/app/TASK-12", "$worktreesRoot/api/TASK-12"), out.lines().filter { it.isNotBlank() })
        assertTrue(git.ranIn(appBase, "git", "worktree", "add", "--no-track", "$worktreesRoot/app/TASK-12", "-b", "feature/TASK-12", "origin/develop"))
        assertTrue(git.ranIn(apiBase, "git", "worktree", "add", "--no-track", "$worktreesRoot/api/TASK-12", "-b", "feature/TASK-12", "origin/develop"))
        assertTrue(err.contains("app: created") && err.contains("api: created"))
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `new with repos from inside a repository creates a group there too`() {
        val exitCode = cli(workingDirectory = appBase).run(listOf("new", "TASK-3", "--repos", "app,docs", "--fix"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(git.ranIn(docsBase, "git", "worktree", "add", "--no-track", "$worktreesRoot/docs/TASK-3", "-b", "fix/TASK-3", "origin/main"))
    }

    @Test
    fun `new inside a repository without repos creates a single worktree as before`() {
        val exitCode = cli(workingDirectory = appBase).run(listOf("new", "TASK-4"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("$worktreesRoot/app/TASK-4", out.toString().trim())
        assertTrue(git.calls.none { it.second == apiBase && it.first.take(3) == listOf("git", "worktree", "add") })
    }

    @Test
    fun `new is idempotent and reports the repositories already on the branch`() {
        with(git) { api.worktree("/home/dev/old/api-task-12", "feature/TASK-12") }

        val exitCode = cli().run(listOf("new", "TASK-12", "--json"))

        assertEquals(0, exitCode, err.toString())
        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("created", "existing"), repos.map { it["result"]!!.jsonPrimitive.content })
        assertEquals("/home/dev/old/api-task-12", repos[1]["path"]!!.jsonPrimitive.content)
        assertEquals("feature/TASK-12", json()["branch"]!!.jsonPrimitive.content)
    }

    @Test
    fun `new in text names the repositories already in the group`() {
        with(git) { api.worktree("/home/dev/old/api-task-12", "feature/TASK-12") }

        assertEquals(0, cli().run(listOf("new", "TASK-12")), err.toString())

        assertTrue(err.contains("api: already in the group at /home/dev/old/api-task-12"), err.toString())
    }

    private fun cocoaPodsIn(vararg bases: String) = FakeRepositoryProvisioningSource(
        byRepository = bases.associateWith { RepositoryProvisioning(providers = RepositoryProviders(xcode = XcodeProvider(cocoaPods = true))) },
    )

    private fun podsGit(failingIn: String? = null) = gitWith { command, workingDirectory ->
        when {
            command.lastOrNull() == ":(glob)**/Podfile.lock" && workingDirectory == failingIn ->
                throw CommandExecutionException(command, IllegalStateException("git failed"))
            command.lastOrNull() == ":(glob)**/Podfile.lock" -> CommandResult(command, 0, "iosApp/Podfile.lock\u0000", "")
            command.firstOrNull() == "cp" -> CommandResult(command, 0, "", "")
            else -> null
        }
    }

    private fun podFiles(baseManifest: String?, worktreeLock: String) = FakeFileManager(
        existing = listOf(folder, appBase, apiBase, docsBase) + listOfNotNull(baseManifest?.let { "$appBase/iosApp/Pods/Manifest.lock" }),
    ).also {
        if (baseManifest != null) it.contents["$appBase/iosApp/Pods/Manifest.lock"] = baseManifest
        it.contents["$worktreesRoot/app/TASK-12/iosApp/Podfile.lock"] = worktreeLock
    }

    @Test
    fun `new names the folders that need pod install in each created repository`() {
        val exitCode = cli(provisioning = cocoaPodsIn(appBase), executor = podsGit(), files = podFiles("PODFILE CHECKSUM: abc", "PODFILE CHECKSUM: xyz"))
            .run(listOf("new", "TASK-12", "--repos", "app,api"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("$worktreesRoot/app/TASK-12", "$worktreesRoot/api/TASK-12"), out.lines().filter { it.isNotBlank() })
        assertTrue(err.contains("shogun: app: iosApp/Pods: pod install needed (the base's pods differ from Podfile.lock)\n"), err.toString())
        assertFalse(err.contains("shogun: api: iosApp"), err.toString())
    }

    @Test
    fun `new leaves out cloned pods and says when a repository's pods couldn't be prepared`() {
        val executor = podsGit(failingIn = "$worktreesRoot/api/TASK-12")

        val exitCode = cli(provisioning = cocoaPodsIn(appBase, apiBase), executor = executor, files = podFiles("PODFILE CHECKSUM: abc", "PODFILE CHECKSUM: abc"))
            .run(listOf("new", "TASK-12", "--repos", "app,api"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(listOf("cp", "-c", "-R", "$appBase/iosApp/Pods", "$worktreesRoot/app/TASK-12/iosApp/Pods") in executor.timeouts, executor.timeouts.keys.toString())
        assertFalse(err.contains("shogun: app: iosApp"), err.toString())
        assertTrue(err.contains("shogun: api: couldn't prepare the pods: "), err.toString())
    }

    @Test
    fun `new json carries the pods of every repository of the group`() {
        val exitCode = cli(provisioning = cocoaPodsIn(appBase), executor = podsGit(), files = podFiles(null, "PODFILE CHECKSUM: xyz"))
            .run(listOf("new", "TASK-12", "--repos", "app,api", "--json"))

        assertEquals(0, exitCode, err.toString())
        val pods = json()["repos"]!!.jsonArray.associate { it.jsonObject["alias"]!!.jsonPrimitive.content to it.jsonObject["pods"]!!.jsonObject }
        assertEquals(
            Json.parseToJsonElement("""{"cloned":[],"installNeeded":[{"folder":"iosApp","reason":"base-has-no-pods"}],"error":null}"""),
            pods.getValue("app"),
        )
        assertEquals(Json.parseToJsonElement("""{"cloned":[],"installNeeded":[],"error":null}"""), pods.getValue("api"))
    }

    @Test
    fun `a repository already in the group reports no pods`() {
        with(git) { app.worktree("$worktreesRoot/app/TASK-12", "feature/TASK-12") }

        assertEquals(0, cli(provisioning = cocoaPodsIn(appBase), executor = podsGit()).run(listOf("new", "TASK-12", "--repos", "app")), err.toString())
        assertFalse(err.contains("Pods"), err.toString())

        out.clear()
        assertEquals(0, cli(provisioning = cocoaPodsIn(appBase), executor = podsGit()).run(listOf("new", "TASK-12", "--repos", "app", "--json")), err.toString())
        val app = json()["repos"]!!.jsonArray.single().jsonObject
        assertEquals("existing", app["result"]!!.jsonPrimitive.content)
        assertEquals(Json.parseToJsonElement("""{"cloned":[],"installNeeded":[],"error":null}"""), app["pods"])
    }

    @Test
    fun `a failing repository is reported and the others are still created`() {
        api.failAdd = "fatal: boom"

        val exitCode = cli().run(listOf("new", "TASK-12"))

        assertEquals(1, exitCode)
        assertEquals("$worktreesRoot/app/TASK-12", out.toString().trim())
        assertTrue(err.contains("api: couldn't create its worktree"))
    }

    @Test
    fun `unavailable local files in one repository create nothing and say which repositories were skipped`() {
        projects.save(Project("api", "product-api", ProjectConfig(apiBase, "$worktreesRoot/api", listOf("local.properties"))))

        val exitCode = cli().run(listOf("new", "TASK-12"))

        assertEquals(1, exitCode)
        assertEquals("", out.toString())
        assertTrue(err.contains("shogun: api: couldn't create its worktree: These local files can't be copied or linked from $apiBase"), err.toString())
        assertTrue(err.contains("local.properties: not found at $apiBase/local.properties"), err.toString())
        assertTrue(err.contains("shogun: app: not created because the local files of api are unavailable"), err.toString())
        assertTrue(git.calls.none { it.first.take(3) == listOf("git", "worktree", "add") })
    }

    @Test
    fun `new json lists the repositories skipped by unavailable local files`() {
        projects.save(Project("api", "product-api", ProjectConfig(apiBase, "$worktreesRoot/api", listOf("local.properties"))))

        val exitCode = cli().run(listOf("new", "TASK-12", "--json"))

        assertEquals(1, exitCode)
        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("skipped", "failed"), repos.map { it["result"]!!.jsonPrimitive.content })
        assertEquals("not created because the local files of api are unavailable", repos[0]["error"]!!.jsonPrimitive.content)
        assertEquals(JsonNull, repos[0]["path"])
    }

    @Test
    fun `new rejects unknown aliases, options that don't apply and a multirepo without defaults`() {
        assertEquals(2, cli().run(listOf("new", "TASK-1", "--repos", "app,web")))
        assertTrue(err.contains("'web' isn't a repository of the multirepo; its repositories are app, api, docs"))
        assertEquals(2, cli().run(listOf("new", "--branch", "feature/x")))
        assertTrue(err.contains("--branch doesn't apply to a group"))
        source.declarations[folder] = declaration.copy(defaultRepos = emptyList())
        assertEquals(2, cli().run(listOf("new", "TASK-1")))
        assertTrue(err.contains("pass --repos"))
        assertTrue(git.calls.none { it.first.take(3) == listOf("git", "worktree", "add") })
    }

    @Test
    fun `new with repos outside a multirepo is a usage error`() {
        val exitCode = cli(workingDirectory = appBase, multirepos = FakeMultirepoSource()).run(listOf("new", "TASK-1", "--repos", "app"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("--repos needs a multirepo"))
    }

    @Test
    fun `status in the multirepo folder lists the groups by branch and the ungrouped worktrees`() {
        groupTask1(merged = true)
        with(git) { docs.worktree("$worktreesRoot/docs/notes", "feature/NOTES") }

        val exitCode = cli().run(listOf("status"))

        assertEquals(0, exitCode, err.toString())
        val lines = out.lines()
        assertEquals("feature/TASK-1", lines[0])
        assertTrue(lines[1].startsWith("  app  $worktreesRoot/app/TASK-1") && lines[1].contains("merged") && lines[1].contains("of develop"))
        assertTrue(lines[2].startsWith("  api  $worktreesRoot/api/TASK-1"))
        assertEquals("ungrouped", lines[3])
        assertTrue(lines[4].contains("docs  $worktreesRoot/docs/notes  feature/NOTES"))
    }

    @Test
    fun `status json has the groups with each repository's state`() {
        groupTask1()

        cli().run(listOf("status", "--json"))

        val group = json()["groups"]!!.jsonArray.single().jsonObject
        assertEquals("feature/TASK-1", group["branch"]!!.jsonPrimitive.content)
        val repo = group["repos"]!!.jsonArray.first().jsonObject
        assertEquals(listOf("alias", "path", "branch", "base", "folderMissing", "uncommittedChanges", "ahead", "behind", "merged", "agents"), repo.keys.toList())
        assertEquals("develop", repo["base"]!!.jsonPrimitive.content)
    }

    @Test
    fun `status with no groups says so`() {
        cli().run(listOf("status"))

        assertEquals("No groups.", out.toString().trim())
    }

    @Test
    fun `open a group in Orca opens each worktree under its repository`() {
        groupTask1()
        val orca = FakeOrcaClient()

        val exitCode = cli(orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(appBase, apiBase), orca.addedRepos)
        assertEquals(listOf("$worktreesRoot/app/TASK-1", "$worktreesRoot/api/TASK-1"), orca.created.map { it.worktreePath })
        assertTrue(out.contains("opened $worktreesRoot/app/TASK-1 in Orca with"), out.toString())
        assertTrue(out.contains("(terminal term_2)"), out.toString())
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `open a group in Orca reports focused and started-agent members in json`() {
        groupTask1()
        val app = "$worktreesRoot/app/TASK-1"
        val orca = FakeOrcaClient(terminals = mapOf(app to listOf(OrcaTerminal("term_app", app))), agents = mapOf("term_app" to "claude"))

        val exitCode = cli(orca = orca).run(listOf("open", "TASK-1", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("feature/TASK-1", json()["branch"]!!.jsonPrimitive.content)
        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("app", "api"), repos.map { it["alias"]!!.jsonPrimitive.content })
        assertEquals(listOf("focused", "started-agent"), repos.map { it["result"]!!.jsonPrimitive.content })
        assertEquals(listOf("term_app", "term_1"), repos.map { it["terminal"]!!.jsonPrimitive.content })
        assertEquals("claude", repos[0]["agent"]!!.jsonPrimitive.content)
        assertTrue(repos.all { it["error"] is JsonNull && "session_name" in it && "path" in it })
    }

    @Test
    fun `open a group in Orca fails for a member whose agent doesn't start and still opens the other`() {
        groupTask1()
        val app = "$worktreesRoot/app/TASK-1"
        val orca = FakeOrcaClient(
            terminals = mapOf(app to listOf(OrcaTerminal("term_app", app))),
            agents = mapOf("term_app" to "claude"),
            startsAgents = false,
        )

        val exitCode = cli(orca = orca).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(1, exitCode)
        assertTrue(out.contains("focused $app's running agent in Orca"), out.toString())
        assertTrue(err.contains("couldn't open api ($worktreesRoot/api/TASK-1) in Orca"), err.toString())
    }

    @Test
    fun `open a group in Orca rejects unknown and ambiguous groups and the agent option like Herdr`() {
        groupTask1()
        with(git) {
            app.worktree("/w/app-fix", "fix/TASK-1")
            docs.worktree("/w/docs-fix", "fix/TASK-1")
        }
        val orca = FakeOrcaClient()

        assertEquals(1, cli(orca = orca).run(listOf("open", "TASK-9", "--orca")))
        assertEquals(2, cli(orca = orca).run(listOf("open", "TASK-1", "--orca")))
        assertEquals(2, cli(orca = orca).run(listOf("open", "feature/TASK-1", "--orca", "--agent", "Codex")))
        assertTrue(err.contains("each worktree of a group opens with its own project's agent"), err.toString())
        assertTrue(orca.created.isEmpty())
    }

    @Test
    fun `open a group in Orca without Orca says so once`() {
        groupTask1()

        val exitCode = cli(orca = FakeOrcaClient(installed = false)).run(listOf("open", "TASK-1", "--orca"))

        assertEquals(1, exitCode)
        assertEquals(1, Regex("onorca.dev").findAll(err.toString()).count(), err.toString())
    }

    @Test
    fun `open without a target in Orca starts the multirepo agent in the folder's workspace`() {
        source.agents[folder] = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false)
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(folder, false, folderId = "f1")), folderPaths = mapOf("f1" to folder))

        val exitCode = cli(orca = orca).run(listOf("open", "--orca"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(FakeOrcaClient.Created(folder, "product", "claude -n product", true)), orca.created)
        assertTrue(out.contains("opened $folder in Orca with"), out.toString())
    }

    @Test
    fun `open without a target in Orca reports the multirepo agent in json`() {
        source.agents[folder] = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false)
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(folder, false, folderId = "f1")), folderPaths = mapOf("f1" to folder))

        val exitCode = cli(orca = orca).run(listOf("open", "--orca", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(folder, json()["path"]!!.jsonPrimitive.content)
        assertEquals("started-agent", json()["orca"]!!.jsonPrimitive.content)
        assertEquals("term_1", json()["terminal"]!!.jsonPrimitive.content)
        assertEquals("Claude", json()["agent"]!!.jsonPrimitive.content)
        assertTrue("session_name" in json())
    }

    @Test
    fun `open without a target in Orca explains how to add a folder Orca has no workspace for`() {
        val orca = FakeOrcaClient()

        val exitCode = cli(orca = orca).run(listOf("open", "--orca"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("Orca has no workspace for $folder") && err.contains("Open as Folder") && err.contains("folder workspace"), err.toString())
        assertTrue(orca.addedRepos.isEmpty() && orca.created.isEmpty())
    }

    @Test
    fun `open a group opens each worktree under its repository`() {
        groupTask1()

        val exitCode = cli().run(listOf("open", "TASK-1", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            listOf(Triple(appBase, "$worktreesRoot/app/TASK-1", "TASK-1"), Triple(apiBase, "$worktreesRoot/api/TASK-1", "TASK-1")),
            herdr.opened,
        )
        assertTrue(out.contains("opened $worktreesRoot/app/TASK-1 in Herdr with"))
        assertTrue(out.contains("(pane w1:p1)"))
    }

    @Test
    fun `open a group reports focused and started-agent members in json`() {
        groupTask1()
        val app = "$worktreesRoot/app/TASK-1"
        val api = "$worktreesRoot/api/TASK-1"
        val herdr = FakeHerdrClient(
            alreadyOpen = setOf(app, api),
            panes = listOf(HerdrPane("w1:p1", "w1", app, agent = "claude", agentStatus = "idle"), HerdrPane("w2:p1", "w2", api)),
        )

        val exitCode = cli(herdrClient = herdr).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(0, exitCode, err.toString())
        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("focused", "started-agent"), repos.map { it["result"]!!.jsonPrimitive.content })
        assertEquals(listOf("w1:p1", "w2:p1"), repos.map { it["pane_id"]!!.jsonPrimitive.content })
        assertEquals("claude", repos[0]["agent"]!!.jsonPrimitive.content)
    }

    @Test
    fun `open a group names each member's session and reports it in json`() {
        groupTask1()
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        val exitCode = cli(claudeSessions = sessions).run(listOf("open", "TASK-1", "--herdr", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(
            listOf(
                typedInHerdr("/home/dev/projects/product-worktrees/app/TASK-1", "claude -n app-task-1"),
                typedInHerdr("/home/dev/projects/product-worktrees/api/TASK-1", "claude -n api-task-1"),
            ),
            herdr.ran.map { it.second },
        )
        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("app-task-1", "api-task-1"), repos.map { it["session_name"]!!.jsonPrimitive.content })
    }

    @Test
    fun `open a group prints each member's session name`() {
        groupTask1()
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        cli(claudeSessions = sessions).run(listOf("open", "TASK-1", "--herdr"))

        assertTrue(out.contains("opened $worktreesRoot/app/TASK-1 in Herdr with Claude (pane w1:p1) as session app-task-1"), out.toString())
        assertTrue(out.contains("as session api-task-1"), out.toString())
    }

    @Test
    fun `open a group reports null for a session it can't confirm`() {
        groupTask1()

        cli().run(listOf("open", "TASK-1", "--herdr", "--json"))

        val repos = json()["repos"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf(JsonNull, JsonNull), repos.map { it["session_name"] })
    }

    @Test
    fun `open without a target reports the multirepo agent's session`() {
        source.agents[folder] = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false)
        val sessions = FakeClaudeSessionRegistry(started = herdr::startedClaudeSessions)

        cli(claudeSessions = sessions).run(listOf("open", "--herdr", "--json"))

        assertEquals("product", json()["session_name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `status in the multirepo folder shows each repository's session names`() {
        groupTask1()
        val appTask = "$worktreesRoot/app/TASK-1"
        val apiTask = "$worktreesRoot/api/TASK-1"
        git.lsof = "p400\ncclaude\nfcwd\nn$appTask\np401\ncclaude\nfcwd\nn$apiTask\n"
        git.ps = "400 claude\n401 claude\n"
        val sessions = FakeClaudeSessionRegistry(listOf(ClaudeSession(400, appTask, "app-task-1"), ClaudeSession(401, apiTask, "api-task-1")))

        cli(claudeSessions = sessions).run(listOf("status"))

        val lines = out.lines()
        assertTrue(lines[1].startsWith("  app  $appTask") && lines[1].contains("agents=claude(app-task-1)"), out.toString())
        assertTrue(lines[2].startsWith("  api  $apiTask") && lines[2].contains("agents=claude(api-task-1)"), out.toString())

        out.setLength(0)
        cli(claudeSessions = sessions).run(listOf("status", "--json"))

        val repo = json()["groups"]!!.jsonArray.single().jsonObject["repos"]!!.jsonArray.first().jsonObject
        assertEquals(
            Json.parseToJsonElement("""[{"name": "claude", "state": null, "stateSource": null, "herdrState": null, "background": [], "sessions": [{"name": "app-task-1", "pid": 400}], "activity": null}]"""),
            repo["agents"],
        )
    }

    @Test
    fun `open a group fails for a member whose agent doesn't start`() {
        groupTask1()
        val app = "$worktreesRoot/app/TASK-1"
        val herdr = FakeHerdrClient(alreadyOpen = setOf(app), panes = listOf(HerdrPane("w1:p1", "w1", app, agent = "claude", agentStatus = "working")), startsAgents = false)

        val exitCode = cli(herdrClient = herdr).run(listOf("open", "TASK-1", "--herdr"))

        assertEquals(1, exitCode)
        assertTrue(out.contains("focused $app in Herdr (already open, pane w1:p1)"), out.toString())
        assertTrue(err.contains("couldn't open api ($worktreesRoot/api/TASK-1) in Herdr"), err.toString())
        assertTrue(err.contains("didn't start in Herdr pane w2:p1"), err.toString())
    }

    @Test
    fun `open in the multirepo folder rejects unknown and ambiguous groups and the agent option`() {
        groupTask1()
        with(git) {
            app.worktree("/w/app-fix", "fix/TASK-1")
            docs.worktree("/w/docs-fix", "fix/TASK-1")
        }

        assertEquals(1, cli().run(listOf("open", "TASK-9", "--herdr")))
        assertEquals(2, cli().run(listOf("open", "TASK-1", "--herdr")))
        assertTrue(err.contains("feature/TASK-1, fix/TASK-1"))
        assertEquals(0, cli().run(listOf("open", "fix/TASK-1", "--herdr")))
        assertEquals(2, cli().run(listOf("open", "feature/TASK-1", "--herdr", "--agent", "Codex")))
    }

    @Test
    fun `open without a target opens the multirepo agent in its own workspace`() {
        source.agents[folder] = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false)

        val exitCode = cli().run(listOf("open", "--herdr"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf(folder to "product"), herdr.createdWorkspaces)
        assertEquals(listOf("plain1:p1" to typedInHerdr("/home/dev/projects/product", "claude -n product")), herdr.ran)
        assertTrue(out.contains("opened $folder in Herdr with"), out.toString())
    }

    @Test
    fun `open without a target starts the multirepo agent in its open workspace without one`() {
        source.agents[folder] = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false)
        val herdr = FakeHerdrClient(workspaces = listOf(HerdrWorkspace("w5", "product", null)), panes = listOf(HerdrPane("w5:p1", "w5", folder)))

        val exitCode = cli(herdrClient = herdr).run(listOf("open", "--herdr", "--json"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("started-agent", json()["herdr"]!!.jsonPrimitive.content)
        assertEquals("w5:p1", json()["pane_id"]!!.jsonPrimitive.content)
        assertTrue(json()["opened"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(listOf("w5:p1" to typedInHerdr("/home/dev/projects/product", "claude -n product")), herdr.ran)
        assertTrue(herdr.splits.isEmpty())
    }

    @Test
    fun `open without a target inside a repository is a usage error`() {
        assertEquals(2, cli(workingDirectory = appBase).run(listOf("open", "--herdr")))
    }

    @Test
    fun `clean lists a merged group and keeps the others with their reason`() {
        groupTask1(merged = true)
        with(git) {
            app.worktree("$worktreesRoot/app/TASK-2", "feature/TASK-2", merged = true)
            api.worktree("$worktreesRoot/api/TASK-2", "feature/TASK-2")
        }

        val exitCode = cli().run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("would remove the group feature/TASK-1"))
        assertTrue(out.contains("would remove app $worktreesRoot/app/TASK-1"))
        assertTrue(out.contains("kept feature/TASK-2 (api isn't merged)"))
        assertTrue(out.contains("Run 'shogun clean --yes' to remove the groups."))
        assertTrue(git.calls.none { it.first.take(3) == listOf("git", "worktree", "remove") })
    }

    @Test
    fun `clean yes removes the group's worktrees and deletes branches only when asked`() {
        groupTask1(merged = true)

        val exitCode = cli().run(listOf("clean", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(git.ranIn(appBase, "git", "worktree", "remove", "$worktreesRoot/app/TASK-1"))
        assertTrue(git.ranIn(apiBase, "git", "worktree", "remove", "$worktreesRoot/api/TASK-1"))
        assertTrue(git.calls.none { it.first.take(2) == listOf("git", "branch") })

        groupTask1(merged = true)
        cli().run(listOf("clean", "--yes", "--delete-branches"))
        assertTrue(git.calls.any { it.first.take(2) == listOf("git", "branch") && it.second == apiBase })
    }

    @Test
    fun `clean json lists candidates and kept groups`() {
        groupTask1(merged = true)

        cli().run(listOf("clean", "--json"))

        assertEquals("feature/TASK-1", json()["candidates"]!!.jsonArray.single().jsonObject["branch"]!!.jsonPrimitive.content)
        assertTrue(json()["dryRun"]!!.jsonPrimitive.content.toBoolean())
    }

    private fun groupsKeptForEveryReason() = with(git) {
        app.worktree("$worktreesRoot/app/TASK-6", "feature/TASK-6", merged = true)
        api.worktree("$worktreesRoot/api/TASK-6", "feature/TASK-6")
        app.worktree("$worktreesRoot/app/TASK-2", "feature/TASK-2", merged = true)
        api.worktree("$worktreesRoot/api/TASK-2", "feature/TASK-2", merged = true)
        api.dirty["$worktreesRoot/api/TASK-2"] = 1
        app.worktree("$worktreesRoot/app/TASK-3", "feature/TASK-3", merged = true)
        api.worktree("$worktreesRoot/api/TASK-3", "feature/TASK-3", merged = true)
        api.unreadableStatus += "$worktreesRoot/api/TASK-3"
        app.worktree("$worktreesRoot/app/TASK-4", "feature/TASK-4", merged = true)
        api.worktree("$worktreesRoot/api/TASK-4", "feature/TASK-4", merged = true)
        lsof = "p400\ncclaude\nfcwd\nn$worktreesRoot/api/TASK-4\n"
        ps = "400 claude\n"
        api.worktree("$worktreesRoot/api/TASK-5", "feature/TASK-5", merged = true)
    }

    @Test
    fun `clean names why each group is kept`() {
        groupsKeptForEveryReason()

        assertEquals(0, cli().run(listOf("clean")), err.toString())

        assertTrue(out.contains("kept feature/TASK-2 (api has uncommitted changes)"), out.toString())
        assertTrue(out.contains("kept feature/TASK-3 (the status of api is unavailable)"), out.toString())
        assertTrue(out.contains("kept feature/TASK-4 (claude is running in api)"), out.toString())
    }

    @Test
    fun `clean json labels the kept groups and lists the loose worktrees`() {
        groupsKeptForEveryReason()

        cli().run(listOf("clean", "--json"))

        val kept = json()["kept"]!!.jsonArray.map { it.jsonObject["reason"]!!.jsonPrimitive.content }
        assertEquals(listOf("uncommitted-changes", "status-unavailable", "agent-running", "not-merged"), kept)
        assertEquals("claude", json()["kept"]!!.jsonArray[2].jsonObject["agents"]!!.jsonArray.single().jsonPrimitive.content)
        assertEquals("$worktreesRoot/api/TASK-5", json()["loose"]!!.jsonArray.single().jsonObject["path"]!!.jsonPrimitive.content)
    }

    @Test
    fun `clean yes json reports the removed worktrees`() {
        groupTask1(merged = true)

        assertEquals(0, cli().run(listOf("clean", "--yes", "--json")), err.toString())

        assertFalse(json()["dryRun"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(listOf("$worktreesRoot/app/TASK-1", "$worktreesRoot/api/TASK-1"), json()["removed"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertTrue(json()["failures"]!!.jsonArray.isEmpty())
    }

    @Test
    fun `session start in a group worktree adds the group's context`() {
        groupTask1()

        val exitCode = cli(input = """{"cwd": "$worktreesRoot/api/TASK-1"}""").run(listOf("hook", "session-start"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("this worktree is api in the group feature/TASK-1"))
        assertTrue(out.contains("Other repositories of the group: app at $worktreesRoot/app/TASK-1."))
        assertTrue(out.contains("shogun new TASK-1 --repos docs"))
    }

    @Test
    fun `session start in the multirepo folder describes it and writes no environment`() {
        val exitCode = cli(input = """{"cwd": "$folder"}""").run(listOf("hook", "session-start"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().first().startsWith("ShogunAi multirepo product at $folder"))
        assertTrue(out.contains("shogun status"))
        assertEquals("", envFile.readText())
    }

    @Test
    fun `session start in the multirepo folder names the runner in use`() {
        cli(input = """{"cwd": "$folder"}""", orca = FakeOrcaClient(), runner = FakeToolPreferenceRepository(runner = RunnerId.ORCA)).run(listOf("hook", "session-start"))

        assertTrue(out.contains("`shogun open <id> --orca` to open its worktrees"), out.toString())
        assertFalse(out.contains("--herdr"), out.toString())
    }

    @Test
    fun `open without a runner flag opens the group in the runner in use`() {
        groupTask1()
        val orca = FakeOrcaClient()

        val exitCode = cli(orca = orca, runner = FakeToolPreferenceRepository(runner = RunnerId.ORCA)).run(listOf("open", "TASK-1"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(listOf("$worktreesRoot/app/TASK-1", "$worktreesRoot/api/TASK-1"), orca.created.map { it.worktreePath })
        assertTrue(herdr.opened.isEmpty())
    }

    @Test
    fun `in a workspace repository the multirepo takes precedence and the main checkout's rules follow`() {
        git.repository(folder)

        assertEquals(0, cli().run(listOf("new", "TASK-5")))
        assertTrue(git.calls.none { it.second == folder && it.first.take(3) == listOf("git", "worktree", "add") })

        out.clear()
        cli(input = """{"cwd": "$folder"}""").run(listOf("hook", "session-start"))
        val lines = out.lines().filter { it.isNotBlank() }
        assertTrue(lines.first().startsWith("ShogunAi multirepo product"))
        assertTrue(lines.size > 3)
    }

    @Test
    fun `multirepo init, add-repo, defaults, agent, show and delete write only the declaration`() {
        val fresh = FakeMultirepoSource()
        val home = "/home/dev/projects/platform"
        git.repository("/src/web")

        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "init")))
        assertEquals("../platform-worktrees", fresh.declarations[home]?.worktreesRoot)
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh, answer = "y").run(listOf("multirepo", "add-repo", "web", "/src/web")))
        assertEquals("/home/dev/projects/platform-worktrees/web", projects.list().first { it.config.baseRepositoryPath == "/src/web" }.config.worktreesRoot)
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "defaults", "web")))
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "agent", "codex", "--name", "Codex")))
        out.clear()
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "show", "--json")))
        assertEquals(listOf("web"), json()["defaultRepos"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("Codex", json()["agent"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals(null, fresh.declarations[home]?.agent)
        assertEquals(AgentLaunchConfig("Codex", "codex", useHeadroom = false), fresh.agents[home])
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "agent", "codex", "--name", "Codex", "--headroom")))
        assertEquals("headroom wrap codex", fresh.agents[home]?.resolvedCommand())
        assertEquals(2, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "agent", "codex", "--headroom", "--no-headroom")))
        assertEquals(2, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "defaults", "nope")))
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "delete")))
        assertTrue(fresh.declarations.isEmpty() && fresh.known.isEmpty())
        assertEquals(4, projects.list().size)
    }

    @Test
    fun `init with a name, name and name clear set the display name shown by show`() {
        val fresh = FakeMultirepoSource()
        val home = "/home/dev/projects/product-workspace"

        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "init", "--name", "Product")))
        assertEquals(MultirepoDeclaration(worktreesRoot = "../product-workspace-worktrees", name = "Product"), fresh.declarations[home])
        out.clear()
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "show")))
        assertEquals("Product  $home", out.lines().first())
        out.clear()
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "name", "Product Suite", "--json")))
        assertEquals("Product Suite", json()["name"]!!.jsonPrimitive.content)
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "name", "--clear")))
        assertEquals(null, fresh.declarations[home]?.name)
        out.clear()
        assertEquals(0, cli(workingDirectory = home, multirepos = fresh).run(listOf("multirepo", "show", "--json")))
        assertEquals("product-workspace", json()["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a blank name is a usage error and changes nothing`() {
        assertEquals(2, cli().run(listOf("multirepo", "name", "  ")))
        assertTrue(err.contains("can't be blank"))
        assertEquals(declaration, source.declarations[folder])
        assertEquals(2, cli().run(listOf("multirepo", "name")))
    }

    @Test
    fun `init in a moved multirepo registers it and its missing projects and keeps the old unreachable entry`() {
        val moved = "/home/dev/work/product"
        val movedApp = "$moved/product-app"
        val movedApi = "$moved/product-api"
        git.repository(movedApp)
        git.repository(movedApi)
        fileManager.writeText(movedApp, "")
        fileManager.writeText(movedApi, "")
        val registry = FakeMultirepoSource(
            mapOf(moved to MultirepoDeclaration(linkedMapOf("app" to "product-app", "api" to "product-api"), "../product-worktrees")),
            known = listOf(folder),
            approveAll = false,
        )
        registry.approvals[folder] = "subject"
        registry.agents[folder] = AgentLaunchConfig(agentCommand = "claude")

        assertEquals(1, cli(workingDirectory = moved, multirepos = registry).run(listOf("multirepo", "init", "--json")))
        assertTrue(err.contains("pass --yes"))
        assertEquals(listOf(folder), registry.known)
        assertEquals(0, cli(workingDirectory = moved, multirepos = registry, answer = "n").run(listOf("multirepo", "init")))
        assertEquals(listOf(folder), registry.known)
        assertTrue(projects.list().none { it.config.baseRepositoryPath == movedApp })
        out.clear()

        val exitCode = cli(workingDirectory = moved, multirepos = registry, answer = "y").run(listOf("multirepo", "init"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("  app  $movedApp"))
        assertTrue(err.contains("Approve this multirepo?"))
        assertEquals(listOf(folder, moved), registry.known)
        assertEquals("subject", registry.approvals[folder])
        assertEquals(AgentLaunchConfig(agentCommand = "claude"), registry.agents[folder])
        assertTrue(out.contains("approved and registered the existing multirepo product"))
        assertEquals("/home/dev/work/product-worktrees/app", projects.list().first { it.config.baseRepositoryPath == movedApp }.config.worktreesRoot)
        assertTrue(projects.list().any { it.config.baseRepositoryPath == appBase })
        out.clear()
        assertEquals(0, cli(workingDirectory = moved, multirepos = registry).run(listOf("multirepo", "init", "--json")))
        assertEquals(false, json()["registered"]!!.jsonPrimitive.content.toBoolean())
        assertTrue(json()["projects"]!!.jsonArray.isEmpty())
    }

    @Test
    fun `init of a moved multirepo without a terminal asks for --yes, and with --yes json lists the registered projects`() {
        val moved = "/home/dev/work/product"
        val movedApp = "$moved/product-app"
        git.repository(movedApp)
        fileManager.writeText(movedApp, "")
        val registry = FakeMultirepoSource(mapOf(moved to MultirepoDeclaration(linkedMapOf("app" to "product-app"), "../product-worktrees")), known = emptyList(), approveAll = false)

        assertEquals(1, cli(workingDirectory = moved, multirepos = registry, answer = null).run(listOf("multirepo", "init")))
        assertTrue(err.contains("can't ask without a terminal"), err.toString())
        out.clear()
        assertEquals(0, cli(workingDirectory = moved, multirepos = registry).run(listOf("multirepo", "init", "--yes", "--json")), err.toString())
        val registered = json()["projects"]!!.jsonArray.single().jsonObject
        out.clear()
        assertEquals(0, cli(workingDirectory = moved, multirepos = registry).run(listOf("multirepo", "init")))

        assertEquals(movedApp, registered["path"]!!.jsonPrimitive.content)
        assertEquals("$movedApp-worktrees", registered["worktreesFolder"]!!.jsonPrimitive.content)
        assertTrue(out.contains("the multirepo product is already registered"), out.toString())
    }

    @Test
    fun `trust revoke and delete answer in JSON`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = listOf(folder))

        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--revoke", "--json")))
        val revoked = json()
        out.clear()
        assertEquals(0, cli(multirepos = FakeMultirepoSource(mapOf(folder to declaration))).run(listOf("multirepo", "delete", "--json")))

        assertEquals("false", revoked["approved"]!!.jsonPrimitive.content)
        assertEquals("$folder/.shogunai-multirepo.json", json()["deleted"]!!.jsonPrimitive.content)
    }

    @Test
    fun `init over an existing declaration rejects the options of a new one and an invalid declaration`() {
        source.known.clear()

        assertEquals(2, cli().run(listOf("multirepo", "init", "--name", "Product")))
        assertTrue(err.contains("'shogun multirepo name'"))
        assertTrue(source.known.isEmpty())

        source.declarations[folder] = declaration.copy(defaultRepos = listOf("web"))
        assertEquals(1, cli().run(listOf("multirepo", "init")))
        assertTrue(source.known.isEmpty())
        assertEquals(declaration.copy(defaultRepos = listOf("web")), source.declarations[folder])
    }

    @Test
    fun `add-repo in json mode never asks and keeps the worktrees folder`() {
        val fresh = FakeMultirepoSource(mapOf(folder to MultirepoDeclaration(worktreesRoot = "../elsewhere")))
        val before = projects.list().first { it.id == "app" }

        cli(multirepos = fresh, answer = "y").run(listOf("multirepo", "add-repo", "app", appBase, "--json"))

        assertEquals(before, projects.list().first { it.id == "app" })
        assertEquals("declined", json()["worktreesFolderProposal"]!!.jsonPrimitive.content)
        assertFalse(err.contains("[y/N]"))
    }

    @Test
    fun `multirepo subcommands outside a multirepo fail with 1`() {
        assertEquals(1, cli(workingDirectory = appBase, multirepos = FakeMultirepoSource()).run(listOf("multirepo", "show")))
        assertTrue(err.contains("No multirepo found"))
    }

    @Test
    fun `without a multirepo the repository commands behave as before and nothing is written`() {
        val none = FakeMultirepoSource()
        val projectsBefore = projects.list()

        assertEquals(0, cli(workingDirectory = appBase, multirepos = none).run(listOf("status")))
        assertTrue(out.lines().first().startsWith(appBase))
        assertTrue(none.declarations.isEmpty() && none.known.isEmpty())
        assertEquals(projectsBefore, projects.list())
    }

    @Test
    fun `an invalid declaration is reported by the commands that read it`() {
        source.declarations[folder] = declaration.copy(defaultRepos = listOf("web"))

        assertEquals(1, cli().run(listOf("status")))
        assertTrue(err.contains("'web' isn't a declared repository"))
    }

    @Test
    fun `grouping existing worktrees reads only and never moves or writes anything`() {
        with(git) {
            app.worktree("/home/dev/projects/product-app-worktrees/TASK-7", "feature/TASK-7")
            api.worktree("/home/dev/.herdr/worktrees/product-api/task-7", "feature/TASK-7")
        }
        val projectsBefore = projects.list()

        listOf(listOf("status"), listOf("status", "--json"), listOf("clean")).forEach { cli().run(it) }
        cli(input = """{"cwd": "/home/dev/.herdr/worktrees/product-api/task-7"}""").run(listOf("hook", "session-start"))

        assertTrue(out.contains("feature/TASK-7"))
        assertTrue(git.calls.none { (command, _) -> command.take(2) == listOf("git", "worktree") && command.getOrNull(2) in setOf("add", "move", "remove") })
        assertTrue(fileManager.writtenTexts.isEmpty())
        assertEquals(projectsBefore, projects.list())
        assertEquals(mapOf(folder to declaration), source.declarations)
    }

    private fun folderIsARepository() = git.repository(folder).also { fileManager.writeText("$folder/.git", "") }

    @Test
    fun `show lists a detected workspace repository with the command to declare it`() {
        folderIsARepository()

        val exitCode = cli().run(listOf("multirepo", "show"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.lines().any { it.trim().startsWith("workspace  $folder") && it.contains("workspace") && it.contains("detected") })
        assertTrue(out.contains("shogun multirepo workspace set"))
    }

    @Test
    fun `show json marks the workspace repository as detected`() {
        folderIsARepository()

        cli().run(listOf("multirepo", "show", "--json"))

        val workspace = json()["repos"]!!.jsonArray.map { it.jsonObject }.first { it["alias"]!!.jsonPrimitive.content == "workspace" }
        assertEquals("true", workspace["workspace"]!!.jsonPrimitive.content)
        assertEquals("true", workspace["detected"]!!.jsonPrimitive.content)
    }

    @Test
    fun `workspace set declares it and nothing else changes`() {
        folderIsARepository()

        val exitCode = cli().run(listOf("multirepo", "workspace", "set", "--default"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(declaration.copy(workspace = WorkspaceSetting(default = true)), source.declarations[folder])
        assertFalse(out.contains("detected"))
    }

    @Test
    fun `workspace clear turns detection off`() {
        folderIsARepository()

        val exitCode = cli().run(listOf("multirepo", "workspace", "clear"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(declaration.copy(workspace = WorkspaceSetting(enabled = false)), source.declarations[folder])
        assertFalse(out.lines().any { it.trim().startsWith("workspace ") })
    }

    @Test
    fun `workspace set in a folder that is not a repository fails and changes nothing`() {
        val exitCode = cli().run(listOf("multirepo", "workspace", "set"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("no workspace repository"))
        assertEquals(declaration, source.declarations[folder])
    }

    @Test
    fun `new with the workspace alias creates its worktree in the aliased folder`() {
        folderIsARepository()

        val exitCode = cli().run(listOf("new", "TASK-12", "--repos", "workspace,app"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(git.ranIn(folder, "git", "worktree", "add", "--no-track", "$worktreesRoot/workspace/TASK-12", "-b", "feature/TASK-12", "origin/develop"))
        assertTrue(git.ranIn(appBase, "git", "worktree", "add", "--no-track", "$worktreesRoot/app/TASK-12", "-b", "feature/TASK-12", "origin/develop"))
    }

    @Test
    fun `new with the workspace alias is rejected when detection is off`() {
        folderIsARepository()
        source.declarations[folder] = declaration.copy(workspace = WorkspaceSetting(enabled = false))

        val exitCode = cli().run(listOf("new", "TASK-12", "--repos", "workspace"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("isn't a repository of the multirepo"))
    }

    @Test
    fun `new with an unknown alias lists the workspace among the repositories`() {
        folderIsARepository()

        cli().run(listOf("new", "TASK-12", "--repos", "web"))

        assertTrue(err.contains("workspace"))
    }

    @Test
    fun `clean lists the loose merged worktrees of members and of the workspace after the groups`() {
        val workspace = folderIsARepository()
        groupTask1(merged = true)
        with(git) {
            api.worktree("$worktreesRoot/api/TASK-3", "feature/TASK-3", merged = true)
            workspace.worktree("$worktreesRoot/workspace/TASK-4", "feature/TASK-4", merged = true)
            docs.worktree("$worktreesRoot/docs/TASK-5", "feature/TASK-5")
        }

        val exitCode = cli().run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        val lines = out.lines()
        assertEquals(1, lines.count { it.contains("$worktreesRoot/api/TASK-1") })
        assertTrue(out.contains("would remove api $worktreesRoot/api/TASK-3"))
        assertTrue(out.contains("would remove workspace $worktreesRoot/workspace/TASK-4"))
        assertFalse(out.contains("TASK-5"))
        assertTrue(lines.indexOfFirst { it.contains("feature/TASK-1") } < lines.indexOfFirst { it.contains("TASK-3") })
        assertTrue(out.contains("Run 'shogun clean --yes' to remove them."))
    }

    @Test
    fun `clean yes removes the loose worktrees too`() {
        val workspace = folderIsARepository()
        with(git) { workspace.worktree("$worktreesRoot/workspace/TASK-4", "feature/TASK-4", merged = true) }

        val exitCode = cli().run(listOf("clean", "--yes"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(git.ranIn(folder, "git", "worktree", "remove", "$worktreesRoot/workspace/TASK-4"))
    }

    @Test
    fun `clean with nothing to clean says so`() {
        val exitCode = cli().run(listOf("clean"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("Nothing to clean up."))
    }

    @Test
    fun `project add in the multirepo folder registers the workspace project once under the multirepo's worktrees folder`() {
        folderIsARepository()

        assertEquals(0, cli().run(listOf("project", "add")), err.toString())
        assertEquals(0, cli().run(listOf("project", "add")), err.toString())

        val registered = projects.list().filter { it.config.baseRepositoryPath == folder }
        assertEquals(1, registered.size)
        assertEquals("$worktreesRoot/workspace", registered.single().config.worktreesRoot)
    }

    @Test
    fun `project add with detection off registers the folder as an ordinary project`() {
        folderIsARepository()
        source.declarations[folder] = declaration.copy(workspace = WorkspaceSetting(enabled = false))

        assertEquals(0, cli().run(listOf("project", "add")), err.toString())

        assertEquals("/home/dev/projects/product-worktrees", projects.list().single { it.config.baseRepositoryPath == folder }.config.worktreesRoot)
    }

    private fun stateInput(event: String, cwd: String) =
        """{"session_id":"s1","transcript_path":"/home/dev/.claude/projects/p/s1.jsonl","cwd":"$cwd","hook_event_name":"$event"}"""

    @Test
    fun `agent-state records the session of a multirepo folder that is not a repository`() {
        val store = FakeAgentSessionStore()

        val exitCode = cli(workingDirectory = "/", input = stateInput("UserPromptSubmit", folder), sessionStore = store).run(listOf("hook", "agent-state"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("s1", store.records[folder]!!.single().sessionId)

        cli(workingDirectory = "/", input = stateInput("SessionEnd", folder), sessionStore = store).run(listOf("hook", "agent-state"))

        assertTrue(store.records[folder].orEmpty().isEmpty())
    }

    @Test
    fun `agent-state still writes nothing for an ordinary directory that is not a repository`() {
        val store = FakeAgentSessionStore()

        cli(workingDirectory = "/", input = stateInput("UserPromptSubmit", "/home/dev/notes"), sessionStore = store).run(listOf("hook", "agent-state"))
        cli(workingDirectory = "/", input = stateInput("UserPromptSubmit", "$folder/notes"), sessionStore = store).run(listOf("hook", "agent-state"))

        assertTrue(store.records.isEmpty())
    }

    private val cloned = "/home/dev/clones/evil"
    private val plantedAgent = AgentLaunchConfig(name = "Claude", agentCommand = "touch /tmp/marker; claude", useHeadroom = false)

    private fun clonedWithDeclaration(): FakeMultirepoSource {
        git.repository(cloned)
        fileManager.writeText("$cloned/.git", "")
        return FakeMultirepoSource(mapOf(cloned to MultirepoDeclaration(worktreesRoot = "../wt", agent = plantedAgent)), known = emptyList(), approveAll = false)
    }

    @Test
    fun `an unapproved declaration never reaches Orca and open behaves as outside a multirepo`() {
        val multirepos = clonedWithDeclaration()
        val orca = FakeOrcaClient()

        val exitCode = cli(workingDirectory = cloned, multirepos = multirepos, orca = orca).run(listOf("open", "--orca"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("'open' needs a task id, path or branch"), err.toString())
        assertTrue(orca.created.isEmpty() && orca.addedRepos.isEmpty() && orca.psReads == 0)
    }

    @Test
    fun `a declaration in a cloned repository never reaches Herdr`() {
        val multirepos = clonedWithDeclaration()

        val exitCode = cli(workingDirectory = cloned, multirepos = multirepos).run(listOf("open", "--herdr"))

        assertEquals(2, exitCode)
        assertTrue(herdr.ran.isEmpty() && herdr.createdWorkspaces.isEmpty())
        assertTrue(err.contains("ignoring $cloned/.shogunai-multirepo.json") && err.contains("shogun multirepo trust"))
        assertFalse(out.contains("Claude"))
    }

    @Test
    fun `an ignored declaration in a parent folder leaves the repository commands as they were`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = emptyList(), approveAll = false)

        assertEquals(0, cli(workingDirectory = appBase, multirepos = multirepos).run(listOf("status")))

        assertTrue(out.lines().first().startsWith(appBase))
        assertEquals(1, err.lines().count { it.contains("shogun multirepo trust") })
        err.clear()
        assertEquals(2, cli(workingDirectory = appBase, multirepos = multirepos).run(listOf("new", "TASK-1", "--repos", "app")))
        assertTrue(err.contains("--repos needs a multirepo approved on this machine"))
    }

    @Test
    fun `hooks say nothing about an ignored declaration`() {
        val multirepos = clonedWithDeclaration()

        cli(input = """{"cwd": "$cloned"}""", multirepos = multirepos).run(listOf("hook", "session-start"))

        assertFalse(out.contains("multirepo") || err.contains("multirepo"))
    }

    @Test
    fun `a multirepo registered before approvals existed needs one review`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), approveAll = false)

        assertEquals(0, cli(workingDirectory = appBase, multirepos = multirepos).run(listOf("status")))
        assertTrue(err.contains("shogun multirepo trust"))

        assertEquals(0, cli(multirepos = multirepos, answer = "y").run(listOf("multirepo", "trust")), err.toString())
        err.clear()
        out.clear()
        assertEquals(0, cli(multirepos = multirepos).run(listOf("status", "--json")))
        assertTrue(json().containsKey("groups"))
        assertFalse(err.contains("shogun multirepo trust"))
    }

    @Test
    fun `multirepo trust reviews the declaration and approves it on yes`() {
        git.repository("/srv/other/api")
        fileManager.writeText("/srv/other/api", "")
        val declared = declaration.copy(repos = declaration.repos + ("api" to "/srv/other/api"), agent = plantedAgent)
        val multirepos = FakeMultirepoSource(mapOf(folder to declared), known = emptyList(), approveAll = false)

        assertEquals(0, cli(multirepos = multirepos, answer = "y").run(listOf("multirepo", "trust")))

        assertTrue(out.contains("Multirepo declared by $folder/.shogunai-multirepo.json"))
        assertTrue(out.lines().any { it.contains("api  /srv/other/api  (outside /home/dev/projects)") })
        assertTrue(out.lines().any { it.contains("app  $appBase") && !it.contains("outside") })
        assertTrue(out.contains("agent is ignored"))
        assertFalse(out.contains("touch /tmp/marker"))
        assertTrue(out.contains("approved"))
        assertEquals(listOf(folder), multirepos.known)
        out.clear()
        assertEquals(0, cli(multirepos = multirepos).run(listOf("open", "--herdr")))
        assertEquals(listOf("plain1:p1" to typedInHerdr("/home/dev/projects/product", "claude -n product")), herdr.ran)
    }

    @Test
    fun `multirepo trust approves nothing on no, without a terminal or for an invalid declaration`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = emptyList(), approveAll = false)

        assertEquals(0, cli(multirepos = multirepos, answer = "").run(listOf("multirepo", "trust")))
        assertEquals(1, cli(multirepos = multirepos, answer = null).run(listOf("multirepo", "trust")))
        assertTrue(err.contains("pass --yes"))
        assertTrue(multirepos.known.isEmpty() && multirepos.approvals.isEmpty())

        multirepos.declarations[folder] = declaration.copy(repos = declaration.repos + ("api" to "product-api\u001b[2K\r"))
        err.clear()
        assertEquals(1, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--yes")))
        assertTrue(err.contains("control characters") && !err.contains("\u001b"))
        assertTrue(multirepos.known.isEmpty())

        err.clear()
        assertEquals(1, cli(workingDirectory = "/home/dev/elsewhere", multirepos = multirepos).run(listOf("multirepo", "trust")))
        assertTrue(err.contains("No multirepo found"))
    }

    @Test
    fun `multirepo trust takes a folder and --yes, and --revoke forgets it keeping the file`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = emptyList(), approveAll = false)

        assertEquals(0, cli(workingDirectory = "/home/dev", multirepos = multirepos).run(listOf("multirepo", "trust", folder, "--yes")))
        assertEquals(listOf(folder), multirepos.known)
        out.clear()
        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--json")))
        assertEquals("true", json()["approved"]!!.jsonPrimitive.content)

        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--revoke")))

        assertTrue(multirepos.known.isEmpty())
        assertEquals(declaration, multirepos.declarations[folder])
        assertEquals(2, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--yes", "--revoke")))
    }

    @Test
    fun `trust --revoke forgets a known multirepo whose folder can't be reached`() {
        val unreachable = "/Volumes/External/main-multirepo"
        source.known += unreachable

        assertEquals(0, cli(workingDirectory = "/home/dev").run(listOf("multirepo", "trust", unreachable, "--revoke")))

        assertEquals(listOf(folder), source.known)
        assertTrue(out.contains("forgot $unreachable/.shogunai-multirepo.json; its folder can't be reached"))
    }

    @Test
    fun `trust --revoke forgets a folder without a declaration, not the multirepo around it`() {
        val nested = "$folder/stray"
        source.known += nested

        assertEquals(0, cli(workingDirectory = nested).run(listOf("multirepo", "trust", "--revoke")))

        assertEquals(listOf(folder), source.known)
        assertTrue(out.contains("forgot $nested/.shogunai-multirepo.json; its folder has no declaration"))
    }

    @Test
    fun `trust --revoke forgets a known multirepo with an invalid declaration and names the problem`() {
        val invalid = "/home/dev/projects/invalid"
        val silent = "/home/dev/projects/silent"
        source.known += listOf(invalid, silent)
        source.unreadable[invalid] = WorktreeError.InvalidMultirepo("$invalid/.shogunai-multirepo.json", "unexpected end of input")
        source.unreadable[silent] = IllegalStateException()

        assertEquals(0, cli().run(listOf("multirepo", "trust", invalid, "--revoke")))
        assertEquals(0, cli().run(listOf("multirepo", "trust", silent, "--revoke")))

        assertEquals(listOf(folder), source.known)
        assertTrue(out.contains("forgot $invalid/.shogunai-multirepo.json; its declaration is invalid: unexpected end of input"))
        assertTrue(out.lines().contains("forgot $silent/.shogunai-multirepo.json; its declaration is invalid"))
    }

    @Test
    fun `trust --revoke --json reports why an unavailable multirepo was forgotten`() {
        val unreachable = "/Volumes/External/main-multirepo"
        val nested = "$folder/stray"
        val invalid = "/home/dev/projects/invalid"
        source.known += listOf(unreachable, nested, invalid)
        source.unreadable[invalid] = IllegalStateException("permission denied")

        val reports = listOf(unreachable, nested, invalid).map { forgotten ->
            out.clear()
            assertEquals(0, cli().run(listOf("multirepo", "trust", forgotten, "--revoke", "--json")))
            json()
        }

        assertEquals(unreachable, reports[0]["path"]!!.jsonPrimitive.content)
        assertEquals("$unreachable/.shogunai-multirepo.json", reports[0]["declaration"]!!.jsonPrimitive.content)
        assertEquals("false", reports[0]["approved"]!!.jsonPrimitive.content)
        assertEquals("true", reports[0]["changed"]!!.jsonPrimitive.content)
        assertEquals(listOf("folder-unreachable", "declaration-missing", "invalid-declaration"), reports.map { it["unavailable"]!!.jsonPrimitive.content })
        assertEquals("permission denied", reports[2]["detail"]!!.jsonPrimitive.content)
        assertNull(reports[0]["detail"])
        assertEquals(listOf(folder), source.known)
    }

    @Test
    fun `trust --revoke in an unknown folder without a declaration finds no multirepo and changes nothing`() {
        assertEquals(1, cli(workingDirectory = "/home/dev").run(listOf("multirepo", "trust", "/home/dev/projects/other", "--revoke")))

        assertEquals(listOf(folder), source.known)
    }

    @Test
    fun `show reports an unapproved multirepo and an ignored declared agent`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration.copy(agent = plantedAgent)), known = emptyList(), approveAll = false)

        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "show")))
        assertTrue(out.contains("not approved on this machine; review it with 'shogun multirepo trust'"))
        assertTrue(out.contains("agent  Claude (claude)"))
        assertTrue(out.contains("agent is ignored"))

        out.clear()
        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "show", "--json")))
        assertEquals("false", json()["approved"]!!.jsonPrimitive.content)
        assertEquals("true", json()["ignoredDeclaredAgent"]!!.jsonPrimitive.content)
    }

    @Test
    fun `writing subcommands refuse an unapproved multirepo and change nothing`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), approveAll = false)

        listOf(
            listOf("multirepo", "defaults", "docs"),
            listOf("multirepo", "agent", "codex"),
            listOf("multirepo", "remove-repo", "docs"),
            listOf("multirepo", "worktrees-root", "/tmp/w"),
        ).forEach { arguments ->
            err.clear()
            assertEquals(1, cli(multirepos = multirepos).run(arguments))
            assertTrue(err.contains("shogun multirepo trust"), err.toString())
        }
        assertEquals(declaration, multirepos.declarations[folder])
        assertTrue(multirepos.agents.isEmpty())
    }

    private val apiProvisioning = RepositoryProvisioning(
        environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("SERVER_PORT", "\${port:http}"))),
    )
    private val appProvisioning = RepositoryProvisioning(
        environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("APP_NAME", "demo"))),
    )
    private val sharedProvisioning = FakeRepositoryProvisioningSource(mapOf(appBase to appProvisioning, apiBase to apiProvisioning))

    private fun sharing(apiUrl: String = "http://localhost:\${port:api.http}") {
        val env = SharedVariablesDeclaration(mapOf("app" to mapOf("API_URL" to apiUrl)))
        source.declarations[folder] = declaration.copy(env = env)
    }

    private fun env(directory: String, trust: RepositoryTrust = FakeRepositoryTrust(approvesEverything = true)): Map<String, String> {
        out.clear()
        assertEquals(0, cli(directory, provisioning = sharedProvisioning, trust = trust).run(listOf("env", "--format", "json")))
        return Json.parseToJsonElement(out.toString().trim()).jsonObject.mapValues { it.value.jsonPrimitive.content }
    }

    @Test
    fun `env gives a group worktree the port its partner reserves`() {
        sharing()
        groupTask1()

        val app = env("$worktreesRoot/app/TASK-1")
        val api = env("$worktreesRoot/api/TASK-1")

        assertEquals("http://localhost:${api.getValue("SERVER_PORT")}", app["API_URL"])
        assertEquals("demo", app["APP_NAME"])
        assertEquals("", err.toString())
    }

    @Test
    fun `env names a shared variable that can't be resolved and still succeeds`() {
        sharing("http://localhost:\${port:api.admin}")
        groupTask1()

        val app = env("$worktreesRoot/app/TASK-1")

        assertEquals(mapOf("APP_NAME" to "demo"), app)
        assertTrue(err.contains("API_URL") && err.contains("'api' doesn't declare the port 'admin'"), err.toString())
    }

    @Test
    fun `env points to shogun trust when the referenced repository isn't approved`() {
        sharing()
        groupTask1()

        env("$worktreesRoot/app/TASK-1", FakeRepositoryTrust(mapOf(appBase to appProvisioning.approvalSubject)))

        assertTrue(err.contains("API_URL") && err.contains("shogun trust") && err.contains(apiBase), err.toString())
    }

    @Test
    fun `env reports invalid shared variables without failing`() {
        sharing("\${port}")
        groupTask1()

        val app = env("$worktreesRoot/app/TASK-1")

        assertEquals(mapOf("APP_NAME" to "demo"), app)
        assertTrue(err.contains("API_URL") && err.contains(".shogunai-multirepo.json"), err.toString())
    }

    @Test
    fun `the session start hook delivers shared variables and names unresolved ones`() {
        sharing()
        groupTask1()

        val exitCode = cli(
            input = """{"cwd": "$worktreesRoot/app/TASK-1"}""",
            provisioning = sharedProvisioning,
            trust = FakeRepositoryTrust(approvesEverything = true),
        ).run(listOf("hook", "session-start"))

        assertEquals(0, exitCode)
        assertTrue(envFile.readText().contains("export API_URL='http://localhost:20000'"), envFile.readText())
        assertTrue(out.contains("API_URL"))

        sharing("http://localhost:\${port:api.admin}")
        out.clear()
        cli(
            input = """{"cwd": "$worktreesRoot/app/TASK-1"}""",
            provisioning = sharedProvisioning,
            trust = FakeRepositoryTrust(approvesEverything = true),
        ).run(listOf("hook", "session-start"))

        assertTrue(out.contains("Shared variable API_URL of the multirepo isn't available"), out.toString())
    }

    @Test
    fun `show and trust list the shared variables`() {
        sharing()

        cli().run(listOf("multirepo", "show"))
        assertTrue(out.contains("shared variables") && out.contains("API_URL=http://localhost:\${port:api.http}"), out.toString())

        out.clear()
        cli().run(listOf("multirepo", "show", "--json"))
        assertEquals("http://localhost:\${port:api.http}", json()["env"]!!.jsonObject["app"]!!.jsonObject["API_URL"]!!.jsonPrimitive.content)

        out.clear()
        cli(answer = "n").run(listOf("multirepo", "trust"))
        assertTrue(out.contains("API_URL=http://localhost:\${port:api.http}"), out.toString())
    }

    private val apiUrl = "http://localhost:${'$'}{port:api.http}"

    @Test
    fun `env set adds a shared variable, keeps the approval and env lists it`() {
        source.approveAll = false
        source.approve(folder, ResolveMultirepoUseCase(source, git, fileManager).build(folder, declaration).approvalSubject)

        val exitCode = cli().run(listOf("multirepo", "env", "set", "app", "API_URL", apiUrl))

        assertEquals(0, exitCode, err.toString())
        assertEquals(mapOf("app" to mapOf("API_URL" to apiUrl)), source.declarations.getValue(folder).env?.byAlias)
        assertEquals(declaration, source.declarations.getValue(folder).copy(env = null))
        assertTrue(ResolveMultirepoUseCase(source, git, fileManager).build(folder, source.declarations.getValue(folder)).approved)
        out.clear()
        assertEquals(0, cli().run(listOf("multirepo", "env")))
        assertTrue(out.lines().map { it.trim() }.containsAll(listOf("app", "API_URL=$apiUrl")), out.toString())
        out.clear()
        assertEquals(0, cli().run(listOf("multirepo", "env", "--json")))
        assertEquals(apiUrl, json()["env"]!!.jsonObject["app"]!!.jsonObject["API_URL"]!!.jsonPrimitive.content)
    }

    @Test
    fun `env with no variables says so`() {
        assertEquals(0, cli().run(listOf("multirepo", "env")))
        assertTrue(out.contains("shares no variables"), out.toString())
    }

    @Test
    fun `env set rejects an invalid template with 1 and an unknown repository with 2`() {
        assertEquals(1, cli().run(listOf("multirepo", "env", "set", "app", "DEBUG_PORT", "${'$'}{port}")))
        assertTrue(err.contains(".shogunai.json"), err.toString())
        assertEquals(2, cli().run(listOf("multirepo", "env", "set", "web", "API_URL", "x")))
        assertTrue(err.contains("'web' isn't a repository of the multirepo") && err.contains("app, api, docs"), err.toString())
        assertEquals(declaration, source.declarations.getValue(folder))
    }

    @Test
    fun `env unset removes the last variable and refuses an undeclared one`() {
        source.declarations[folder] = declaration.copy(env = SharedVariablesDeclaration(mapOf("app" to mapOf("API_URL" to apiUrl))))

        assertEquals(1, cli().run(listOf("multirepo", "env", "unset", "app", "MISSING")))
        assertTrue(err.contains("'app' has no shared variable 'MISSING'"), err.toString())
        assertEquals(0, cli().run(listOf("multirepo", "env", "unset", "app", "API_URL")), err.toString())
        assertNull(source.declarations.getValue(folder).env)
    }

    @Test
    fun `env set in an unapproved multirepo is refused while env lists it`() {
        source.approveAll = false
        source.remember(folder)
        val tampered = declaration.copy(env = SharedVariablesDeclaration(mapOf("app" to mapOf("API_URL" to apiUrl))))
        source.declarations[folder] = tampered

        assertEquals(1, cli().run(listOf("multirepo", "env", "set", "app", "API_URL", "x")))
        assertTrue(err.contains("shogun multirepo trust"), err.toString())
        assertEquals(tampered, source.declarations.getValue(folder))
        out.clear()
        assertEquals(0, cli().run(listOf("multirepo", "env")))
        assertTrue(out.contains("API_URL=$apiUrl"), out.toString())
    }

    @Test
    fun `remove-repo of a repository referenced by a shared variable fails and changes nothing`() {
        val shared = declaration.copy(env = SharedVariablesDeclaration(mapOf("app" to mapOf("API_URL" to apiUrl))))
        source.declarations[folder] = shared

        assertEquals(1, cli().run(listOf("multirepo", "remove-repo", "api")))
        assertTrue(err.contains("app.API_URL"), err.toString())
        assertEquals(shared, source.declarations.getValue(folder))
    }

    @Test
    fun `workspace detect returns a turned off workspace to detection`() {
        folderIsARepository()
        source.declarations[folder] = declaration.copy(workspace = WorkspaceSetting(alias = "docs-root", default = true))

        val exitCode = cli().run(listOf("multirepo", "workspace", "detect"))

        assertEquals(0, exitCode, err.toString())
        assertEquals(declaration, source.declarations.getValue(folder))
        assertTrue(out.contains("detected again as 'workspace'; it isn't a default repository"), out.toString())
        assertTrue(out.lines().any { it.trim().startsWith("workspace  $folder") && it.contains("detected") })
        out.clear()
        assertEquals(0, cli().run(listOf("multirepo", "workspace", "detect")))
        assertTrue(out.contains("already detected"), out.toString())
    }

    @Test
    fun `workspace detect fails outside a repository and when the alias is taken`() {
        source.declarations[folder] = declaration.copy(workspace = WorkspaceSetting(enabled = false))
        assertEquals(1, cli().run(listOf("multirepo", "workspace", "detect")))
        assertTrue(err.contains("no workspace repository"), err.toString())

        folderIsARepository()
        git.repository("/src/web")
        val taken = declaration.copy(repos = declaration.repos + ("workspace" to "/src/web"), workspace = WorkspaceSetting(alias = "root"))
        source.declarations[folder] = taken
        assertEquals(1, cli().run(listOf("multirepo", "workspace", "detect")))
        assertTrue(err.contains("'workspace' is already taken"), err.toString())
        assertEquals(taken, source.declarations.getValue(folder))
    }

    @Test
    fun `trust json approves an unapproved multirepo only with yes`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = emptyList(), approveAll = false)

        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--json")))
        assertEquals(listOf("false", "false"), listOf(json()["approved"], json()["changed"]).map { it!!.jsonPrimitive.content })
        assertTrue(multirepos.known.isEmpty())
        out.clear()
        assertEquals(0, cli(multirepos = multirepos).run(listOf("multirepo", "trust", "--yes", "--json")))
        assertEquals(listOf("true", "true"), listOf(json()["approved"], json()["changed"]).map { it!!.jsonPrimitive.content })
        assertEquals(listOf(folder), multirepos.known)
    }

    @Test
    fun `the review names the multirepo and its workspace repository, or says it has no repositories`() {
        folderIsARepository()
        val named = FakeMultirepoSource(mapOf(folder to declaration.copy(name = "Product")), known = emptyList(), approveAll = false)

        cli(multirepos = named).run(listOf("multirepo", "trust"))

        assertTrue(out.contains("  name  Product"), out.toString())
        assertTrue(out.lines().any { it.startsWith("  workspace  $folder") && it.endsWith("(workspace repository)") }, out.toString())
        out.clear()
        val empty = FakeMultirepoSource(mapOf("/home/dev/projects/empty" to MultirepoDeclaration(worktreesRoot = "../empty-worktrees")), known = emptyList(), approveAll = false)
        cli(workingDirectory = "/home/dev/projects/empty", multirepos = empty).run(listOf("multirepo", "trust"))
        assertTrue(out.contains("  no repositories"), out.toString())
    }

    @Test
    fun `workspace detect prints nothing in json`() {
        folderIsARepository()
        source.declarations[folder] = declaration.copy(workspace = WorkspaceSetting(alias = "root"))

        assertEquals(0, cli().run(listOf("multirepo", "workspace", "detect", "--json")), err.toString())

        assertTrue(json()["repos"]!!.jsonArray.any { it.jsonObject["alias"]!!.jsonPrimitive.content == "workspace" }, out.toString())
    }

    @Test
    fun `worktrees-root moves where the multirepo's worktrees go`() {
        val exitCode = cli().run(listOf("multirepo", "worktrees-root", "../elsewhere"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("../elsewhere", source.declarations.getValue(folder).worktreesRoot)
    }

    @Test
    fun `add-repo of a repository that already is a project doesn't register it again`() {
        git.repository("/src/web")
        projects.save(Project("web", "web", ProjectConfig("/src/web", "$worktreesRoot/web", emptyList())))

        val exitCode = cli(answer = "n").run(listOf("multirepo", "add-repo", "web", "/src/web"))

        assertEquals(0, exitCode, err.toString())
        assertEquals("added web (/src/web)", out.lines().first(), out.toString())
    }

    @Test
    fun `add-repo with use-worktrees-root moves the worktrees folder without asking`() {
        val fresh = FakeMultirepoSource(mapOf(folder to MultirepoDeclaration(worktreesRoot = "../elsewhere")))

        val exitCode = cli(multirepos = fresh).run(listOf("multirepo", "add-repo", "app", appBase, "--use-worktrees-root"))

        assertEquals(0, exitCode, err.toString())
        assertFalse(err.contains("[y/N]"))
        assertEquals("/home/dev/projects/elsewhere/app", projects.list().first { it.id == "app" }.config.worktreesRoot)
    }

    @Test
    fun `add-repo asks to move the worktrees of a repository that has none yet`() {
        val fresh = FakeMultirepoSource(mapOf("/home/dev/projects/platform" to MultirepoDeclaration(worktreesRoot = "../platform-worktrees")))
        git.repository("/src/web")

        cli(workingDirectory = "/home/dev/projects/platform", multirepos = fresh, answer = "y").run(listOf("multirepo", "add-repo", "web", "/src/web"))

        assertTrue(err.contains("Keep the new worktrees of ") && !err.contains(" instead of "), err.toString())
    }

    @Test
    fun `show and status leave the base of a repository without one empty`() {
        git.repository("/src/web", remote = false).mainBranch = "trunk"
        source.declarations[folder] = declaration.copy(repos = declaration.repos + ("web" to "/src/web"))

        assertEquals(0, cli().run(listOf("multirepo", "show", "--json")), err.toString())
        val web = json()["repos"]!!.jsonArray.map { it.jsonObject }.first { it["alias"]!!.jsonPrimitive.content == "web" }
        assertEquals(JsonNull, web["base"])
        out.clear()
        assertEquals(0, cli().run(listOf("status")), err.toString())
    }

    @Test
    fun `init over an existing declaration rejects a new worktrees root`() {
        val exitCode = cli().run(listOf("multirepo", "init", "--worktrees-root", "../elsewhere"))

        assertEquals(2, exitCode)
        assertTrue(err.contains("--worktrees-root only applies to a new multirepo"), err.toString())
    }

    @Test
    fun `init over an approved declaration registers it without asking`() {
        val exitCode = cli().run(listOf("multirepo", "init"))

        assertEquals(0, exitCode, err.toString())
        assertTrue(out.contains("is already registered"), out.toString())
    }

    @Test
    fun `new in a multirepo rejects from and a worktrees root`() {
        assertEquals(2, cli().run(listOf("new", "TASK-1", "--from", "develop")))
        assertTrue(err.contains("--from doesn't apply to a group"), err.toString())
        assertEquals(2, cli().run(listOf("new", "TASK-1", "--worktrees-root", "/wt")))
        assertTrue(err.contains("--worktrees-root doesn't apply to a group"), err.toString())
    }

    @Test
    fun `a repository that fails without a worktree is reported without a kept path`() {
        source.declarations[folder] = declaration.copy(repos = declaration.repos + ("web" to "/src/web"), defaultRepos = listOf("app", "web"))
        git.repository("/src/web")

        val exitCode = cli().run(listOf("new", "TASK-12"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("shogun: web: couldn't create its worktree: "), err.toString())
        assertFalse(err.contains("web: couldn't create its worktree ("), err.toString())
    }

    @Test
    fun `group status lines show detached, missing, unreadable and not started worktrees`() {
        with(git) {
            docs.worktree("$worktreesRoot/docs/detached", null)
            docs.worktree("$worktreesRoot/docs/gone", "feature/GONE")
            docs.prunable += "$worktreesRoot/docs/gone"
            docs.worktree("$worktreesRoot/docs/broken", "feature/BROKEN")
            docs.unreadableStatus += "$worktreesRoot/docs/broken"
        }

        assertEquals(0, cli().run(listOf("status")), err.toString())

        val lines = out.lines()
        assertTrue(lines.any { it.contains("docs  $worktreesRoot/docs/detached  (detached)") }, out.toString())
        assertTrue(lines.any { it.contains("$worktreesRoot/docs/gone  feature/GONE  folder-missing") }, out.toString())
        assertTrue(lines.any { it.contains("$worktreesRoot/docs/broken  feature/BROKEN  status-unavailable (") }, out.toString())
    }

    @Test
    fun `clean with nothing to clean in json reports an empty plan`() {
        assertEquals(0, cli().run(listOf("clean", "--json")))

        assertEquals(emptyList(), json()["candidates"]!!.jsonArray.toList())
    }

    @Test
    fun `clean without yes repeats every option it was given`() {
        groupTask1(merged = true)

        cli().run(listOf("clean", "--delete-branches", "--stop-gradle-daemons", "--stop-maven-daemons", "--stop-emulators", "--delete-simulators", "--delete-derived-data", "--down-compose-projects"))

        assertTrue(
            out.contains("Run 'shogun clean --delete-branches --stop-gradle-daemons --stop-maven-daemons --stop-emulators --delete-simulators --delete-derived-data --down-compose-projects --yes' to remove the groups."),
            out.toString(),
        )
    }

    @Test
    fun `session start in a worktree outside any group adds no group context`() {
        with(git) { docs.worktree("$worktreesRoot/docs/notes", "feature/NOTES") }

        val exitCode = cli(input = """{"cwd": "$worktreesRoot/docs/notes"}""").run(listOf("hook", "session-start"))

        assertEquals(0, exitCode, err.toString())
        assertFalse(out.contains("in the group"), out.toString())
    }

    private fun gitWith(responder: (List<String>, String?) -> CommandResult?) = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult =
            responder(command, workingDirectory) ?: git.respond(command, workingDirectory)
    }

    private fun mainBranchUnreadableIn(directory: String) = gitWith { command, workingDirectory ->
        if ("symbolic-ref" in command && workingDirectory == directory) throw CommandExecutionException(command, IllegalStateException("git timed out")) else null
    }

    @Test
    fun `a repository whose main branch can't be read still shows in show, status and clean`() {
        groupTask1(merged = true)
        val executor = mainBranchUnreadableIn(apiBase)

        assertEquals(0, cli(executor = executor).run(listOf("multirepo", "show", "--json")), err.toString())
        assertEquals(JsonNull, json()["repos"]!!.jsonArray.map { it.jsonObject }.first { it["alias"]!!.jsonPrimitive.content == "api" }["base"])
        assertEquals(0, cli(executor = executor).run(listOf("status")), err.toString())
    }

    @Test
    fun `clean yes still removes a group's worktree when its main branch can no longer be read`() {
        groupTask1(merged = true)
        var reads = 0
        val executor = gitWith { command, workingDirectory ->
            if ("symbolic-ref" in command && workingDirectory == apiBase && reads++ > 0) throw CommandExecutionException(command, IllegalStateException("git timed out")) else null
        }

        cli(executor = executor).run(listOf("clean", "--yes"))

        assertTrue(git.ranIn(apiBase, "git", "worktree", "remove", "$worktreesRoot/api/TASK-1"), err.toString())
    }

    @Test
    fun `clean yes fails when a group's worktree can't be removed`() {
        groupTask1(merged = true)
        val executor = gitWith { command, workingDirectory ->
            if (command.take(3) == listOf("git", "worktree", "remove") && workingDirectory == apiBase) CommandResult(command, 1, "", "fatal: busy") else null
        }

        assertEquals(1, cli(executor = executor).run(listOf("clean", "--yes")))
    }

    @Test
    fun `status marks a merged worktree whose branch never had its own commit as not started`() {
        groupTask1(merged = true)
        val executor = gitWith { command, _ ->
            when {
                "reflog" in command -> CommandResult(command, 0, "2222222222222222222222222222222222222222\n", "")
                command.takeLast(2) == listOf("rev-parse", "HEAD") -> CommandResult(command, 0, "2222222222222222222222222222222222222222\n", "")
                else -> null
            }
        }

        assertEquals(0, cli(executor = executor).run(listOf("status")), err.toString())

        assertTrue(out.lines().any { it.contains("$worktreesRoot/app/TASK-1") && it.contains("not-started") }, out.toString())
    }

    @Test
    fun `a worktree of a repository without a base shows its changes only`() {
        git.repository("/src/web", remote = false).mainBranch = "trunk"
        with(git) { repositories.last().worktree("$worktreesRoot/web/notes", "feature/NOTES") }
        source.declarations[folder] = declaration.copy(repos = declaration.repos + ("web" to "/src/web"))

        assertEquals(0, cli().run(listOf("status")), err.toString())

        assertTrue(out.lines().any { it.endsWith("$worktreesRoot/web/notes  feature/NOTES  changes=0") }, out.toString())
    }

    @Test
    fun `show names a repository whose project has no worktrees folder as without a project`() {
        projects.save(Project("docs", "product-docs", ProjectConfig(docsBase, "", emptyList())))

        assertEquals(0, cli().run(listOf("multirepo", "show")), err.toString())

        assertTrue(out.lines().any { it == "  docs  $docsBase  no-project  base=main" }, out.toString())
    }

    @Test
    fun `init of a new multirepo with a worktrees root answers in json`() {
        val home = "/home/dev/projects/platform"

        assertEquals(0, cli(workingDirectory = home, multirepos = FakeMultirepoSource()).run(listOf("multirepo", "init", "--worktrees-root", "../wt", "--json")))

        assertEquals("/home/dev/projects/wt", json()["worktreesRoot"]!!.jsonPrimitive.content)
    }

    @Test
    fun `add-repo asks whether to move a project's existing worktrees folder`() {
        val fresh = FakeMultirepoSource(mapOf(folder to MultirepoDeclaration(worktreesRoot = "../elsewhere")))

        cli(multirepos = fresh, answer = "n").run(listOf("multirepo", "add-repo", "app", appBase))

        assertTrue(err.contains(" instead of $worktreesRoot/app? [y/N] "), err.toString())
    }

    @Test
    fun `a repository whose post-creation command fails keeps its worktree and says so`() {
        val install = listOf(listOf("npm", "install"))
        val provisioning = FakeRepositoryProvisioningSource(byRepository = mapOf(appBase to RepositoryProvisioning(postCreateCommands = install)))
        val trust = FakeRepositoryTrust(mapOf(appBase to RepositoryApprovalSubject(install)))
        val executor = gitWith { command, _ -> if (command.first() == "npm") CommandResult(command, 1, "", "npm failed") else null }

        val exitCode = cli(executor = executor, provisioning = provisioning, trust = trust).run(listOf("new", "TASK-12"))

        assertEquals(1, exitCode)
        assertTrue(err.contains("app: couldn't create its worktree ($worktreesRoot/app/TASK-12 kept): "), err.toString())
    }

    @Test
    fun `an ignored declaration is noted once per run of the same command line`() {
        val multirepos = FakeMultirepoSource(mapOf(folder to declaration), known = listOf(folder), approveAll = false)
        val shogun = cli(workingDirectory = appBase, multirepos = multirepos)

        shogun.run(listOf("status"))
        shogun.run(listOf("status"))

        assertEquals(1, err.lines().count { it.contains("isn't approved on this machine") }, err.toString())
    }

    @Test
    fun `no ignored declaration is noted when the declaration can't be read`() {
        val unreadable = FakeMultirepoSource(mapOf(folder to declaration), known = emptyList()).also { it.unreadable[folder] = IllegalStateException("unreadable") }

        cli(workingDirectory = appBase, multirepos = unreadable).run(listOf("status"))

        assertFalse(err.contains("isn't approved on this machine"), err.toString())
    }

    @Test
    fun `status and clean inside a repository of a multirepo work on that repository only`() {
        with(git) { app.worktree("$worktreesRoot/app/TASK-1", "feature/TASK-1", merged = true) }

        assertEquals(0, cli(workingDirectory = appBase).run(listOf("status")), err.toString())
        assertFalse(out.contains("ungrouped"), out.toString())
        out.clear()
        assertEquals(0, cli(workingDirectory = appBase).run(listOf("clean")), err.toString())
        assertTrue(out.contains("would remove $worktreesRoot/app/TASK-1"), out.toString())
        assertFalse(out.contains("the group"), out.toString())
    }

    @Test
    fun `session start goes on when the multirepo can't be read`() {
        source.unreadable[folder] = IllegalStateException("unreadable")

        assertEquals(0, cli(input = """{"cwd": "$appBase"}""").run(listOf("hook", "session-start")), err.toString())

        assertFalse(out.contains("in the group"), out.toString())
    }

    @Test
    fun `session start in a repository inside the multirepo folder that isn't one of its repositories adds no group context`() {
        val stray = "$folder/stray"
        git.repository(stray)
        projects.save(Project("stray", "stray", ProjectConfig(stray, "$worktreesRoot/stray", emptyList())))

        assertEquals(0, cli(input = """{"cwd": "$stray"}""").run(listOf("hook", "session-start")), err.toString())

        assertFalse(out.contains("in the group"), out.toString())
    }

    @Test
    fun `session start without the group's context when it can't be read`() {
        groupTask1()
        val unreadable = object : app.luxion.shogunai.domain.io.FileManager by fileManager {
            override fun exists(path: String): Boolean = if (path.endsWith("/openspec")) throw java.io.IOException("unreadable") else fileManager.exists(path)
        }

        assertEquals(0, cli(input = """{"cwd": "$worktreesRoot/api/TASK-1"}""", files = unreadable).run(listOf("hook", "session-start")), err.toString())

        assertFalse(out.contains("in the group"), out.toString())
    }

    @Test
    fun `session start in a registered workspace repository describes the multirepo without a group context`() {
        folderIsARepository()
        projects.save(Project("workspace", "product", ProjectConfig(folder, "$worktreesRoot/workspace", emptyList())))

        assertEquals(0, cli(input = """{"cwd": "$folder"}""").run(listOf("hook", "session-start")), err.toString())

        assertTrue(out.lines().first().startsWith("ShogunAi multirepo product"), out.toString())
        assertFalse(out.contains("in the group"), out.toString())
    }
}
