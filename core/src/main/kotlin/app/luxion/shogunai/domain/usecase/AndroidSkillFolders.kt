package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.io.FileManager
import app.luxion.shogunai.domain.model.claudeConfigDirectory

class AndroidSkillFolders(
    private val fileManager: FileManager,
    private val home: String,
    private val claudeConfigDir: String?,
) {

    fun installed(): List<String> =
        candidates().filter { fileManager.exists("$it/$ANDROID_CLI_SKILL/$SKILL_FILE") }

    private fun candidates(): List<String> {
        val root = home.trimEnd('/', '\\')
        return listOf("${claudeConfigDirectory(claudeConfigDir, root)}/skills") + USER_SKILL_FOLDERS.map { "$root/$it" }
    }

    companion object {
        const val ANDROID_CLI_SKILL = "android-cli"
        private const val SKILL_FILE = "SKILL.md"
        private val USER_SKILL_FOLDERS = listOf(
            ".agents/skills",
            ".config/agents/skills",
            ".codex/skills",
            ".gemini/skills",
            ".gemini/config/skills",
            ".gemini/antigravity/skills",
            ".gemini/antigravity-cli/skills",
            ".copilot/skills",
            ".cursor/skills",
            ".factory/skills",
            ".windsurf/skills",
            ".junie/skills",
            ".kiro/skills",
            ".config/opencode/skills",
            ".android-studio/skills",
        )
    }
}
