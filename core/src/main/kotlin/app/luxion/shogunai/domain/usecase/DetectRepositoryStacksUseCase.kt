package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.io.GRADLE_ROOT_FILES
import app.luxion.shogunai.domain.io.GRADLE_SETTINGS_FILES
import app.luxion.shogunai.domain.io.repositorySubfolders
import app.luxion.shogunai.domain.model.DetectedStack
import app.luxion.shogunai.domain.model.NODE_LOCKFILES
import app.luxion.shogunai.domain.model.PACKAGE_JSON
import app.luxion.shogunai.domain.model.PYTHON_DECLARING_FILES
import app.luxion.shogunai.domain.model.PYTHON_LOCKFILES
import app.luxion.shogunai.domain.model.Stack

class DetectRepositoryStacksUseCase(private val fileManager: FileManager) {

    operator fun invoke(repositoryPath: String): List<DetectedStack> {
        val root = repositoryPath.trimEnd('/', '\\')
        val folders = listOf("") + repositorySubfolders(fileManager, root)
        val evidence = folders.flatMap { folder -> entriesOf(root, folder) }
        return listOfNotNull(
            stack(Stack.FLUTTER, evidence.filter { it.isInRoot && it.name == PUBSPEC && declaresFlutter(root, it.relativePath) }),
            stack(Stack.GRADLE, gradleEvidence(evidence)),
            stack(Stack.ANDROID, evidence.filter { it.name in ANDROID_DECLARING_FILES && declaresAndroid(root, it.relativePath) } + androidCatalog(root)),
            stack(Stack.XCODE, evidence.filter { it.name.endsWith(XCODE_PROJECT_SUFFIX) || (it.isInRoot && it.name == PACKAGE_SWIFT) }),
            stack(Stack.MAVEN, evidence.filter { it.isInRoot && it.name in MAVEN_FILES }),
            stack(Stack.DOCKER_COMPOSE, evidence.filter { it.isInRoot && it.name in COMPOSE_FILES }),
            stack(Stack.NODE, nodeEvidence(evidence)),
            stack(Stack.PYTHON, pythonEvidence(evidence)),
        )
    }

    private fun stack(stack: Stack, found: List<Entry>): DetectedStack? =
        found.map { it.relativePath }.distinct().takeIf { it.isNotEmpty() }?.let { DetectedStack(stack, it) }

    private fun gradleEvidence(evidence: List<Entry>): List<Entry> =
        evidence.filter { it.isInRoot && it.name in GRADLE_ROOT_FILES }
            .ifEmpty { evidence.filter { !it.isInRoot && it.name in GRADLE_SETTINGS_FILES } }

    private fun nodeEvidence(evidence: List<Entry>): List<Entry> {
        val root = evidence.filter { it.isInRoot }
        if (root.none { it.name == PACKAGE_JSON }) return emptyList()
        return root.filter { it.name == PACKAGE_JSON } + root.filter { it.name in NODE_LOCKFILES }
    }

    private fun pythonEvidence(evidence: List<Entry>): List<Entry> {
        val declaring = evidence.filter { it.isInRoot && it.name in PYTHON_DECLARING_FILES }
        if (declaring.isEmpty()) return emptyList()
        return declaring + evidence.filter { it.isInRoot && it.name in PYTHON_LOCKFILES }
    }

    private fun entriesOf(root: String, folder: String): List<Entry> {
        val directory = if (folder.isEmpty()) root else "$root/$folder"
        return fileManager.listNames(directory).orEmpty().map { Entry(folder, it) }
    }

    private fun declaresAndroid(root: String, relativePath: String): Boolean =
        fileManager.readText("$root/$relativePath")?.contains(ANDROID_PLUGIN_MARKER) == true

    private fun declaresFlutter(root: String, relativePath: String): Boolean =
        fileManager.readText("$root/$relativePath")?.contains(FLUTTER_SDK_MARKER) == true

    private fun androidCatalog(root: String): List<Entry> =
        listOf(Entry("gradle", VERSION_CATALOG)).filter { declaresAndroid(root, it.relativePath) }

    private data class Entry(val folder: String, val name: String) {
        val isInRoot: Boolean get() = folder.isEmpty()
        val relativePath: String get() = if (folder.isEmpty()) name else "$folder/$name"
    }

    private companion object {
        private val ANDROID_DECLARING_FILES = setOf("build.gradle", "build.gradle.kts") + GRADLE_SETTINGS_FILES
        private val MAVEN_FILES = setOf("pom.xml", "mvnw")
        private val COMPOSE_FILES = setOf("compose.yaml", "compose.yml", "docker-compose.yaml", "docker-compose.yml")
        const val XCODE_PROJECT_SUFFIX = ".xcodeproj"
        const val PACKAGE_SWIFT = "Package.swift"
        const val ANDROID_PLUGIN_MARKER = "com.android."
        const val VERSION_CATALOG = "libs.versions.toml"
        const val PUBSPEC = "pubspec.yaml"
        const val FLUTTER_SDK_MARKER = "sdk: flutter"
    }
}
