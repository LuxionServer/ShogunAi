package dev.taxilane.ui.projectconfig

import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.model.DetectedStack
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.PythonProvider
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryApprovalSubject
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Stack
import dev.taxilane.domain.model.SuggestedProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PythonProviderSwitchTest {

    private val basePath = "/home/dev/projects/main-repo"
    private val project = Project(
        id = "p",
        name = "Project",
        config = ProjectConfig(baseRepositoryPath = basePath, worktreesRoot = "/home/dev/projects", secretFiles = emptyList()),
    )

    private fun source(providers: RepositoryProviders = RepositoryProviders()) =
        FakeRepositoryProvisioningSource(byRepository = mapOf(basePath to RepositoryProvisioning(providers = providers)))

    private fun viewModel(
        source: FakeRepositoryProvisioningSource,
        trust: FakeRepositoryTrust = FakeRepositoryTrust(),
        stacks: List<DetectedStack> = emptyList(),
    ) = ProjectConfigViewModel(FakeProjectRepository(), source, project, trust = trust, detectStacks = { stacks })

    @Test
    fun `turning python on writes it, keeps the other providers and approves the install the user turned on`() {
        val source = source(RepositoryProviders(gradle = GradleProvider()))
        val trust = FakeRepositoryTrust()
        val viewModel = viewModel(source, trust)

        viewModel.setPythonEnabled(true)
        viewModel.submit(previewConfirmed = true)

        val providers = source.writtenEdits.single().second.providers
        assertEquals(PythonProvider, providers.python)
        assertEquals(GradleProvider(), providers.gradle)
        assertTrue(trust.isApproved(basePath, RepositoryApprovalSubject(pythonInstall = true)))
    }

    @Test
    fun `accepting the python suggestion turns the switch on without writing anything`() {
        val source = source()
        val viewModel = viewModel(source, stacks = listOf(DetectedStack(Stack.PYTHON, listOf("pyproject.toml"))))

        assertEquals(SuggestedProvider.PYTHON, viewModel.stackSuggestions.single().provider)
        viewModel.acceptSuggestion(SuggestedProvider.PYTHON)

        assertTrue(viewModel.repositoryDraft.python)
        assertTrue(viewModel.hasUnsavedChanges)
        assertTrue(source.writtenEdits.isEmpty())
    }

    @Test
    fun `turning python off removes only its provider`() {
        val source = source(RepositoryProviders(python = PythonProvider, gradle = GradleProvider()))
        val viewModel = viewModel(source)

        assertTrue(viewModel.repositoryDraft.python)
        viewModel.setPythonEnabled(false)
        viewModel.submit(previewConfirmed = true)

        val providers = source.writtenEdits.single().second.providers
        assertNull(providers.python)
        assertEquals(GradleProvider(), providers.gradle)
    }

    @Test
    fun `a save never approves a python install declared by someone else`() {
        val source = source(RepositoryProviders(python = PythonProvider))
        val trust = FakeRepositoryTrust()
        val viewModel = viewModel(source, trust)

        viewModel.setGradleEnabled(true)
        viewModel.submit(previewConfirmed = true)

        assertTrue(trust.approvals.isEmpty())
        assertFalse(viewModel.approvalSubject.isEmpty)
    }
}
