package app.luxion.shogunai.domain.usecase

import app.luxion.shogunai.domain.FakeFileManager
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidSkillFoldersTest {

    private val home = "/home/dev"

    @Test
    fun `no folder has the skill`() {
        assertEquals(emptyList(), AndroidSkillFolders(FakeFileManager(), home, null).installed())
    }

    @Test
    fun `every folder with the skill is listed, Claude Code's first`() {
        val files = FakeFileManager(
            existing = listOf(
                "/home/dev/.agents/skills/android-cli/SKILL.md",
                "/home/dev/.claude/skills/android-cli/SKILL.md",
                "/home/dev/.cursor/skills/other-skill/SKILL.md",
            ),
        )

        assertEquals(
            listOf("/home/dev/.claude/skills", "/home/dev/.agents/skills"),
            AndroidSkillFolders(files, home, null).installed(),
        )
    }

    @Test
    fun `a folder of the skill without its SKILL file doesn't count`() {
        val files = FakeFileManager(existing = listOf("/home/dev/.agents/skills/android-cli"))

        assertEquals(emptyList(), AndroidSkillFolders(files, home, null).installed())
    }

    @Test
    fun `claude config dir replaces the default claude folder`() {
        val files = FakeFileManager(
            existing = listOf(
                "/home/dev/.claude/skills/android-cli/SKILL.md",
                "/home/dev/claude-config/skills/android-cli/SKILL.md",
            ),
        )

        assertEquals(listOf("/home/dev/claude-config/skills"), AndroidSkillFolders(files, home, "/home/dev/claude-config").installed())
    }
}
