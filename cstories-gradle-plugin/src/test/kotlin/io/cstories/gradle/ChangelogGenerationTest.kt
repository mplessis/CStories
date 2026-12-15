package io.cstories.gradle

import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertTrue

class ChangelogGenerationTest {
    @Test
    fun `registry exposes a null changelog when CHANGELOG md is missing`() {
        val registry = generateRegistry(changelog = null)

        assertTrue("val changelogMarkdown: String? = null" in registry, registry)
    }

    @Test
    fun `registry embeds CHANGELOG md as an escaped Kotlin string`() {
        val registry = generateRegistry(changelog = "# 1.0.0\n- Costs \$10")

        assertTrue(
            "val changelogMarkdown: String? = listOf(\"# 1.0.0\\n- Costs \\\$10\").joinToString(\"\")" in registry,
            registry,
        )
    }

    @Test
    fun `desktop entry point passes the changelog to the app`() {
        val project = ProjectBuilder.builder().build()
        val task = registerTask(project, changelog = null)

        task.actions.forEach { it.execute(task) }

        val entryPoint = project.layout.buildDirectory
            .file("desktop/io/cstories/generated/CStoriesDesktopEntryPoint.kt").get().asFile.readText()
        assertTrue("changelogMarkdown = AllStoriesRegistry.changelogMarkdown" in entryPoint, entryPoint)
    }

    private fun generateRegistry(changelog: String?): String {
        val project = ProjectBuilder.builder().build()
        val task = registerTask(project, changelog)

        task.actions.forEach { it.execute(task) }

        return project.layout.buildDirectory
            .file("desktop/io/cstories/generated/AllStoriesRegistry.kt").get().asFile.readText()
    }

    private fun registerTask(project: org.gradle.api.Project, changelog: String?): CStoriesAggregateTask {
        val file = project.layout.projectDirectory.file("CHANGELOG.md").asFile
        if (changelog != null) file.writeText(changelog)
        return project.tasks.register("aggregate", CStoriesAggregateTask::class.java) {
            packageName.set("io.cstories.generated")
            applicationName.set("Test")
            generateWasmJsEntryPoint.set(false)
            generateDesktopEntryPoint.set(true)
            desktopOutputDirectory.set(project.layout.buildDirectory.dir("desktop"))
            changelogFile.from(file)
        }.get()
    }
}
