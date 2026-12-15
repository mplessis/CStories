package io.cstories.runtime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChangelogTest {
    @Test
    fun `level 1 headings split the releases in file order`() {
        val document = parseChangelog(
            """
            |# 1.1.0
            |### Added
            |- Second
            |
            |# 1.0.0
            |## Fixed
            |- First
            """.trimMargin(),
        )

        assertNull(document.introduction)
        assertEquals(
            listOf(
                ChangelogRelease("1.1.0", "### Added\n- Second"),
                ChangelogRelease("1.0.0", "## Fixed\n- First"),
            ),
            document.releases,
        )
    }

    @Test
    fun `text before the first release is the introduction`() {
        val document = parseChangelog("All notable changes.\n\n# 1.0.0\n- First")

        assertEquals("All notable changes.", document.introduction)
        assertEquals(listOf(ChangelogRelease("1.0.0", "- First")), document.releases)
    }

    @Test
    fun `headings inside code blocks do not start a release`() {
        val document = parseChangelog("# 1.0.0\n```bash\n# a shell comment\n```")

        assertEquals(listOf(ChangelogRelease("1.0.0", "```bash\n# a shell comment\n```")), document.releases)
    }

    @Test
    fun `a changelog without level 1 heading is a single introduction`() {
        val document = parseChangelog("## 1.0.0\n- First")

        assertEquals("## 1.0.0\n- First", document.introduction)
        assertTrue(document.releases.isEmpty())
    }

    @Test
    fun `current release matches the library version`() {
        assertTrue(isCurrentRelease("1.2.0", "1.2.0"))
        assertTrue(isCurrentRelease("v1.2.0", "1.2.0"))
        assertTrue(isCurrentRelease("[1.2.0] - 2026-01-01", "v1.2.0"))
        assertFalse(isCurrentRelease("1.2.0", "1.2.1"))
        assertFalse(isCurrentRelease("1.2.0", null))
    }
}
