package dev.taxilane.ui.projectconfig

import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeToolDetector
import dev.taxilane.domain.FakeToolPreferenceRepository
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.ui.shell.ToolsPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorOverrideTest {

    private val dispatcher = StandardTestDispatcher()
    private val projectRepository = FakeProjectRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun project(editorOverride: EditorId? = null) = Project(
        id = "p",
        name = "App",
        config = ProjectConfig(
            baseRepositoryPath = "/home/dev/projects/android-app",
            worktreesRoot = "/home/dev/projects/worktrees",
            secretFiles = emptyList(),
            editorOverride = editorOverride,
        ),
    )

    private suspend fun viewModel(project: Project, installed: List<EditorId>): ProjectConfigViewModel {
        val tools = ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector(DetectedTools(editors = installed)))
        tools.refresh()
        return ProjectConfigViewModel(projectRepository, FakeRepositoryProvisioningSource(), project, tools = tools)
    }

    @Test
    fun `a project starts without an override and choosing one is an unsaved change`() = runTest(dispatcher) {
        val viewModel = viewModel(project(), listOf(EditorId.VS_CODE, EditorId.ANDROID_STUDIO))

        assertNull(viewModel.editorOverride)
        assertFalse(viewModel.hasUnsavedChanges)

        viewModel.editorOverride = EditorId.ANDROID_STUDIO

        assertTrue(viewModel.hasUnsavedChanges)
    }

    @Test
    fun `Xcode can be the project's IDE when it is installed`() = runTest(dispatcher) {
        val viewModel = viewModel(project(EditorId.XCODE), listOf(EditorId.VS_CODE, EditorId.XCODE))

        assertEquals(EditorId.XCODE, viewModel.editorOverride)
        assertNull(viewModel.missingEditorOverride)
    }

    @Test
    fun `an Xcode override is missing on a machine without it`() = runTest(dispatcher) {
        val viewModel = viewModel(project(EditorId.XCODE), listOf(EditorId.VS_CODE))

        assertNotNull(viewModel.missingEditorOverride)
    }

    @Test
    fun `the override is saved with the project and reloaded`() = runTest(dispatcher) {
        val viewModel = viewModel(project(), listOf(EditorId.VS_CODE, EditorId.ANDROID_STUDIO))
        viewModel.editorOverride = EditorId.ANDROID_STUDIO

        val saved = viewModel.save().getOrThrow()

        assertEquals(EditorId.ANDROID_STUDIO, saved.config.editorOverride)
        assertEquals(EditorId.ANDROID_STUDIO, projectRepository.list().single().config.editorOverride)
        assertEquals(EditorId.ANDROID_STUDIO, viewModel(project(EditorId.ANDROID_STUDIO), listOf(EditorId.ANDROID_STUDIO)).editorOverride)
    }

    @Test
    fun `going back to the default clears the override`() = runTest(dispatcher) {
        val viewModel = viewModel(project(EditorId.ANDROID_STUDIO), listOf(EditorId.ANDROID_STUDIO))
        viewModel.editorOverride = null

        assertNull(viewModel.save().getOrThrow().config.editorOverride)
    }

    @Test
    fun `an override that isn't installed is reported and kept until changed`() = runTest(dispatcher) {
        val viewModel = viewModel(project(EditorId.ANDROID_STUDIO), listOf(EditorId.VS_CODE))

        assertNotNull(viewModel.missingEditorOverride)
        assertEquals(EditorId.ANDROID_STUDIO, viewModel.save().getOrThrow().config.editorOverride)

        viewModel.editorOverride = EditorId.VS_CODE
        assertNull(viewModel.missingEditorOverride)
    }
}
