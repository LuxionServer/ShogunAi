package app.luxion.shogunai.infrastructure

import app.luxion.shogunai.domain.model.PythonProvider
import app.luxion.shogunai.domain.model.RepositoryApprovalSubject
import app.luxion.shogunai.domain.model.RepositoryProviders
import app.luxion.shogunai.domain.model.RepositoryProvisioning
import app.luxion.shogunai.domain.model.approvalSubject
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PythonInstallApprovalTest {

    private val home: Path = Files.createTempDirectory("trust-home")
    private val trust = JsonRepositoryTrust(home.resolve(".shogunai").resolve("trust.json"))
    private val repository = home.resolve("main-repo").also { it.createDirectories() }.toString()
    private val migrate = RepositoryApprovalSubject(commands = listOf(listOf("uv", "run", "python", "manage.py", "migrate")))

    @AfterTest
    fun cleanUp() {
        home.toFile().deleteRecursively()
    }

    @Test
    fun `declaring the python provider puts the install in the approval`() {
        val subject = RepositoryProvisioning(providers = RepositoryProviders(python = PythonProvider)).approvalSubject

        assertTrue(subject.pythonInstall)
        assertTrue(subject.installsDependencies)
        assertFalse(subject.isEmpty)
        assertFalse(RepositoryProvisioning().approvalSubject.pythonInstall)
    }

    @Test
    fun `a repository with only the provider needs an approval`() {
        val onlyPython = RepositoryApprovalSubject(pythonInstall = true)

        assertFalse(trust.isApproved(repository, onlyPython))
        trust.approve(repository, onlyPython)
        assertTrue(trust.isApproved(repository, onlyPython))
        assertTrue(home.resolve(".shogunai/trust.json").readText().contains("\"pythonInstall\": true"))
    }

    @Test
    fun `a pull that declares the provider invalidates the earlier approval`() {
        val node = RepositoryApprovalSubject(nodeInstall = true)
        trust.approve(repository, node)

        assertFalse(trust.isApproved(repository, node.copy(pythonInstall = true)))
    }

    @Test
    fun `approvals without the provider keep their digest`() {
        trust.approve(repository, migrate)

        val digest = MessageDigest.getInstance("SHA-256").digest("""[["uv","run","python","manage.py","migrate"]]""".toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertTrue(home.resolve(".shogunai/trust.json").readText().contains(digest))
    }
}
