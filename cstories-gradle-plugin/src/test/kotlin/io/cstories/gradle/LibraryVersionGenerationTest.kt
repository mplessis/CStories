package io.cstories.gradle

import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertTrue

class LibraryVersionGenerationTest {
    @Test
    fun `version is read from the root gradle properties when the module has none`() {
        val registry = generateRegistry(moduleProperties = null, rootProperties = "version=1.2.3")

        assertTrue("val libraryVersion: String? = \"1.2.3\"" in registry, registry)
    }

    @Test
    fun `version is read from the module gradle properties`() {
        val registry = generateRegistry(moduleProperties = "version=2.0.0", rootProperties = null)

        assertTrue("val libraryVersion: String? = \"2.0.0\"" in registry, registry)
    }

    @Test
    fun `module version wins over the root version`() {
        val registry = generateRegistry(moduleProperties = "version=2.0.0", rootProperties = "version=1.2.3")

        assertTrue("val libraryVersion: String? = \"2.0.0\"" in registry, registry)
    }

    @Test
    fun `blank or unspecified module version falls back to the root version`() {
        val blank = generateRegistry(moduleProperties = "version=  ", rootProperties = "version=1.2.3")
        val unspecified = generateRegistry(moduleProperties = "version=unspecified", rootProperties = "version=1.2.3")

        assertTrue("val libraryVersion: String? = \"1.2.3\"" in blank, blank)
        assertTrue("val libraryVersion: String? = \"1.2.3\"" in unspecified, unspecified)
    }

    @Test
    fun `version is null when no gradle properties declares it`() {
        val registry = generateRegistry(moduleProperties = "other=1", rootProperties = null)

        assertTrue("val libraryVersion: String? = null" in registry, registry)
    }

    @Test
    fun `registry and entry point expose the library name`() {
        val rootProject = ProjectBuilder.builder().withName("my-lib").build()
        val module = ProjectBuilder.builder().withName("stories").withParent(rootProject).build()
        val task = registerTask(module)

        task.actions.forEach { it.execute(task) }

        val outputDir = module.layout.buildDirectory.dir("desktop/io/cstories/generated").get().asFile
        val registry = outputDir.resolve("AllStoriesRegistry.kt").readText()
        val entryPoint = outputDir.resolve("CStoriesDesktopEntryPoint.kt").readText()
        assertTrue("val libraryName: String? = \"my-lib\"" in registry, registry)
        assertTrue("libraryName = AllStoriesRegistry.libraryName" in entryPoint, entryPoint)
        assertTrue("libraryVersion = AllStoriesRegistry.libraryVersion" in entryPoint, entryPoint)
    }

    private fun generateRegistry(moduleProperties: String?, rootProperties: String?): String {
        val rootProject = ProjectBuilder.builder().withName("my-lib").build()
        val module = ProjectBuilder.builder().withName("stories").withParent(rootProject).build()
        rootProperties?.let { rootProject.file("gradle.properties").writeText(it) }
        moduleProperties?.let { module.file("gradle.properties").apply { parentFile.mkdirs() }.writeText(it) }
        val task = registerTask(module)

        task.actions.forEach { it.execute(task) }

        return module.layout.buildDirectory
            .file("desktop/io/cstories/generated/AllStoriesRegistry.kt").get().asFile.readText()
    }

    private fun registerTask(project: Project): CStoriesAggregateTask =
        project.tasks.register("aggregate", CStoriesAggregateTask::class.java) {
            packageName.set("io.cstories.generated")
            applicationName.set("Test")
            generateWasmJsEntryPoint.set(false)
            generateDesktopEntryPoint.set(true)
            desktopOutputDirectory.set(project.layout.buildDirectory.dir("desktop"))
            libraryName.set(project.rootProject.name)
            versionPropertiesFiles.from(
                project.layout.projectDirectory.file("gradle.properties"),
                project.rootProject.layout.projectDirectory.file("gradle.properties"),
            )
        }.get()
}
