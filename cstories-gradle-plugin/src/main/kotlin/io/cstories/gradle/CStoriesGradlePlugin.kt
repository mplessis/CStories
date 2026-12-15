package io.cstories.gradle

import com.google.devtools.ksp.gradle.KspExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.desktop.DesktopExtension
import org.jetbrains.compose.reload.gradle.ComposeHotRun
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class CStoriesGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        project.pluginManager.apply("org.jetbrains.compose")
        project.pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        project.pluginManager.apply("com.google.devtools.ksp")

        val kotlin = requireNotNull(project.extensions.findByType<KotlinMultiplatformExtension>()) {
            "CStories requires the Kotlin Multiplatform plugin"
        }

        configureCommonDependencies(project)
        configureKsp(project)

        // KSP snapshots each target's own `ksp<Target>ProcessorClasspath`
        // configuration *eagerly*, as soon as that target's compile task is
        // registered (which happens synchronously when the consumer calls
        // e.g. `jvm()`/`wasmJs()` in their own `kotlin { }` block — itself
        // evaluated right after this plugin is applied). Adding our
        // processor dependency inside a `project.afterEvaluate` would run
        // too late for KSP to notice it, silently turning every `ksp<Target>`
        // task into a no-op. `kotlin.targets.configureEach` instead fires
        // immediately for every target as soon as it's declared (whether
        // that happens before or after this line), which is early enough.
        kotlin.targets.configureEach {
            if (name == "jvm" || name == "wasmJs") {
                val kspConfigurationName = "ksp" + name.replaceFirstChar(Char::uppercaseChar)
                project.dependencies.add(
                    kspConfigurationName,
                    localProjectOrCoordinates(project, "cstories-processor"),
                )

                // KSP's per-target task (kspKotlinJvm/kspKotlinWasmJs) reads
                // kspCommonMainKotlinMetadata's output directory but, with
                // multiple non-JVM-metadata targets declared, Gradle can't
                // always infer that dependency automatically — surfacing as
                // an "implicit dependency" validation failure. Order the
                // tasks explicitly; `matching` keeps this lazy so it's a
                // no-op if either task never gets registered.
                val kspTaskName = "kspKotlin" + name.replaceFirstChar(Char::uppercaseChar)
                project.tasks.matching { it.name == kspTaskName }.configureEach {
                    dependsOn(project.tasks.matching { it.name == "kspCommonMainKotlinMetadata" })
                }
            }
        }

        project.wireComponentRefsGeneration(kotlin, readDependencyMetadata = true)

        // The consumer declares its jvm()/wasmJs() targets in the `kotlin { }`
        // block of its own build script, which runs *after* this plugin is
        // applied (plugins {} blocks are evaluated first). Detecting which
        // targets actually got declared therefore has to be deferred until
        // the project is fully configured.
        project.afterEvaluate {
            val hasWasmJs = kotlin.targets.findByName("wasmJs") != null
            val hasJvm = kotlin.targets.findByName("jvm") != null
            if (!hasWasmJs && !hasJvm) {
                throw GradleException(
                    "CStories requires the consumer project to declare at least a jvm() or " +
                        "wasmJs { browser(); binaries.executable() } Kotlin Multiplatform target " +
                        "before applying the io.cstories.gradle plugin",
                )
            }

            val aggregateTask = registerAggregateTask(project, kotlin, hasWasmJs, hasJvm)
            if (hasWasmJs) {
                configureWasm(project, kotlin, aggregateTask)
            }
            if (hasJvm) {
                configureDesktop(project, kotlin, aggregateTask)
            }
        }
    }

    /**
     * Prefers a sibling subproject (`:cstories-annotations`, ...) when this
     * build actually has one — which is the case for `sample`, dogfooding
     * against the current sources within this monorepo. Any external
     * consumer's build has no such subproject, so it transparently falls
     * back to the published Maven coordinates instead.
     */
    private fun configureCommonDependencies(project: Project) {
        project.dependencies {
            add("commonMainImplementation", localProjectOrCoordinates(project, "cstories-annotations"))
            add("commonMainImplementation", localProjectOrCoordinates(project, "cstories-runtime"))
        }
    }

    private fun configureKsp(project: Project) {
        project.extensions.findByType(KspExtension::class.java)?.apply {
            arg(MODULE_NAME_OPTION, project.name)
        }
    }

    private fun registerAggregateTask(
        project: Project,
        kotlin: KotlinMultiplatformExtension,
        hasWasmJs: Boolean,
        hasJvm: Boolean,
    ): TaskProvider<CStoriesAggregateTask> {
        return project.tasks.register<CStoriesAggregateTask>("cstoriesAggregateRegistries") {
            packageName.set("io.cstories.generated")
            applicationName.set("CStories - ${project.rootProject.name}")
            jsBundleBaseName.set(project.name)
            homeMarkdownFile.from(project.layout.projectDirectory.file(HOME_MARKDOWN_FILE_NAME))
            changelogFile.from(project.layout.projectDirectory.file(CHANGELOG_FILE_NAME))
            libraryName.set(project.rootProject.name)
            versionPropertiesFiles.from(
                project.layout.projectDirectory.file(GRADLE_PROPERTIES_FILE_NAME),
                project.rootProject.layout.projectDirectory.file(GRADLE_PROPERTIES_FILE_NAME),
            )
            generateWasmJsEntryPoint.set(hasWasmJs)
            generateDesktopEntryPoint.set(hasJvm)
            showWatchModePromo.set(!isWebExportRequested(project))
            wasmJsOutputDirectory.set(project.layout.buildDirectory.dir(WASM_JS_OUTPUT_PATH))
            desktopOutputDirectory.set(project.layout.buildDirectory.dir(DESKTOP_OUTPUT_PATH))
            webResourcesDirectory.set(project.layout.buildDirectory.dir(WEB_RESOURCES_PATH))
            // KSP writes the manifest for this module's own stories into its
            // own target-specific generated resources output, which is not
            // part of any platform runtime classpath. Scan it explicitly so
            // local stories are always picked up, in addition to any
            // transitive dependency jars already published with the
            // manifest bundled in.
            if (hasJvm) {
                runtimeClasspath.from(project.layout.buildDirectory.dir("generated/ksp/jvm/jvmMain/resources"))
                runtimeClasspath.from(project.configurations.getByName("jvmRuntimeClasspath"))
                dependsOn("kspKotlinJvm")
            }
            if (hasWasmJs) {
                runtimeClasspath.from(project.layout.buildDirectory.dir("generated/ksp/wasmJs/wasmJsMain/resources"))
                runtimeClasspath.from(project.configurations.getByName("wasmJsRuntimeClasspath"))
                dependsOn("kspKotlinWasmJs")
            }
        }
    }

    /**
     * Wires the generated wasmJs entry point (`CStoriesWasmJsEntryPoint.kt`),
     * the `runCStoriesWasm` alias task, and the `cstoriesExportWeb`
     * packaging task — the wasmJs/browser counterpart of [configureDesktop].
     *
     * Generated sources are wired using plain (non task-derived) directory
     * paths rather than `aggregateTask.map { ... }`. Gradle would otherwise
     * infer an automatic task dependency from *every* consumer of the
     * `wasmJsMain` source set — including that target's own KSP task — onto
     * [aggregateTask]. Since [aggregateTask] itself explicitly depends on
     * that same KSP task (to read its generated manifest), that automatic
     * inference would create a circular dependency. Ordering is instead
     * guaranteed explicitly, only on the actual Kotlin compile task.
     */
    private fun configureWasm(
        project: Project,
        kotlin: KotlinMultiplatformExtension,
        aggregateTask: TaskProvider<CStoriesAggregateTask>,
    ) {
        val wasmJsMain = kotlin.sourceSets.getByName("wasmJsMain")
        wasmJsMain.kotlin.srcDir(project.layout.buildDirectory.dir(WASM_JS_OUTPUT_PATH))
        wasmJsMain.resources.srcDir(project.layout.buildDirectory.dir(WEB_RESOURCES_PATH))
        project.tasks.matching { it.name == "compileKotlinWasmJs" }.configureEach {
            dependsOn(aggregateTask)
        }
        project.tasks.matching { it.name == "wasmJsProcessResources" }.configureEach {
            dependsOn(aggregateTask)
        }

        project.tasks.register("runCStoriesWasm") {
            group = "cstories"
            description = "Runs the generated CStories catalog in a browser"
            dependsOn("wasmJsBrowserDevelopmentRun")
        }

        registerExportWebTask(project)
    }

    /**
     * Wires the generated JVM entry point (`CStoriesDesktopEntryPoint.kt`)
     * and points the standard `jvmRun` task (and a `runCStoriesDesktop`
     * alias) at it, so the catalog can be run as a plain desktop window
     * without requiring the consumer to target `wasmJs`/a browser at all.
     */
    private fun configureDesktop(
        project: Project,
        kotlin: KotlinMultiplatformExtension,
        aggregateTask: TaskProvider<CStoriesAggregateTask>,
    ) {
        val jvmMain = kotlin.sourceSets.getByName("jvmMain")
        jvmMain.kotlin.srcDir(project.layout.buildDirectory.dir(DESKTOP_OUTPUT_PATH))
        project.tasks.matching { it.name == "compileKotlinJvm" }.configureEach {
            dependsOn(aggregateTask)
        }

        project.dependencies {
            add("jvmMainImplementation", desktopCurrentOs(project))
        }

        val desktopExtension = project.extensions.findByType(ComposeExtension::class.java)
            ?.extensions?.findByType(DesktopExtension::class.java)
        desktopExtension?.application?.mainClass = "io.cstories.generated.CStoriesDesktopEntryPointKt"

        // Compose Hot Reload needs its own Gradle plugin applied on top of
        // the standard Compose Multiplatform one: it wires the `hotRunJvm`
        // task (and the JBR-based agent behind it) that `runCStoriesDesktopHotReload`
        // below delegates to.
        project.pluginManager.apply("org.jetbrains.compose.hot-reload")

        // Compose Hot Reload's `mainClass` convention falls back to
        // `compose.desktop.application.mainClass` (set just above), but only
        // when that property is actually readable at task-configuration
        // time — set it explicitly too so `hotRunJvm` always finds the
        // generated entry point regardless of ordering.
        project.tasks.withType<ComposeHotRun>().configureEach {
            mainClass.set("io.cstories.generated.CStoriesDesktopEntryPointKt")
        }

        // Compose Desktop's own packaging tasks are geared towards producing
        // an installable/distributable app. For a quick "preview the catalog"
        // loop, the plain `jvmRun` task Kotlin already registers for the jvm
        // target is simpler to run — just point its main class at the
        // generated entry point.
        project.tasks.matching { it.name == "jvmRun" }.configureEach {
            doFirst {
                (this as org.gradle.api.tasks.JavaExec).mainClass.set("io.cstories.generated.CStoriesDesktopEntryPointKt")
            }
        }

        project.tasks.register("runCStoriesDesktop") {
            group = "cstories"
            description = "Runs the generated CStories catalog as a desktop application"
            dependsOn("jvmRun")
        }

        // Compose Hot Reload's own `hotRunJvm` task (registered by the
        // hot-reload plugin itself) is a plain `ComposeHotRun` task, which
        // is what actually exposes the `--auto`/`--autoReload` CLI options
        // (declared via `@Option` directly on that task class). A simple
        // `dependsOn`-based lifecycle alias — like `runCStoriesDesktop`
        // above — can't forward those: Gradle resolves CLI options against
        // the concrete task type being invoked, and a lifecycle task has
        // none. Registering our own `ComposeHotRun` task instead (wired to
        // the same jvm compilation) makes `runCStoriesDesktopHotReload`
        // support `--auto` directly, while `runCStoriesDesktop` keeps
        // working unchanged.
        val jvmMainCompilation = kotlin.targets.getByName("jvm").compilations.getByName("main")
        project.tasks.register("runCStoriesDesktopHotReload", ComposeHotRun::class.java) {
            group = "cstories"
            description = "Runs the generated CStories catalog as a desktop application with Compose Hot Reload"
            compilation.set(jvmMainCompilation)
            mainClass.set("io.cstories.generated.CStoriesDesktopEntryPointKt")
            // Auto reload mode by default, so consumers don't need to
            // remember passing `--auto` every time. Still overridable with
            // `--no-auto` if explicit reload is ever preferred.
            isAutoReloadEnabled.set(true)
        }
    }

    private fun desktopCurrentOs(project: Project): Any {
        val composeExtension = project.extensions.findByType(ComposeExtension::class.java)
        return composeExtension?.dependencies?.desktop?.currentOs
            ?: "org.jetbrains.compose.desktop:desktop-jvm:$COMPOSE_MULTIPLATFORM_VERSION"
    }

    /**
     * Packages the wasmJs production distribution (`wasmJsBrowserDistribution`
     * output, `build/dist/wasmJs/productionExecutable`) as a single zip
     * archive, ready to be uploaded and hosted anywhere as a static site
     * (S3, GitHub Pages, Netlify, an internal file server, ...).
     */
    private fun registerExportWebTask(project: Project) {
        val productionDistDir = project.layout.buildDirectory.dir("dist/wasmJs/productionExecutable")
        project.tasks.register(EXPORT_WEB_TASK_NAME, org.gradle.api.tasks.bundling.Zip::class.java) {
            group = "cstories"
            description = "Packages the wasmJs production distribution as a zip ready to host anywhere"
            dependsOn(WASM_JS_DISTRIBUTION_TASK_NAME)
            from(productionDistDir)
            archiveFileName.set("${project.name}-web.zip")
            destinationDirectory.set(project.layout.buildDirectory.dir("cstories"))
        }
    }

    /**
     * Whether a web export was requested on the command line. The dev run
     * and the production distribution share the same wasmJs compilation, so
     * this can only be decided from the requested task names. Gradle task
     * name abbreviations (e.g. `cEW`) are not recognized.
     */
    private fun isWebExportRequested(project: Project): Boolean =
        project.gradle.startParameter.taskNames
            .map { it.substringAfterLast(':') }
            .any { it == EXPORT_WEB_TASK_NAME || it == WASM_JS_DISTRIBUTION_TASK_NAME }
}

private const val EXPORT_WEB_TASK_NAME = "cstoriesExportWeb"
private const val WASM_JS_DISTRIBUTION_TASK_NAME = "wasmJsBrowserDistribution"

private const val WASM_JS_OUTPUT_PATH = "generated/cstories/wasmJsMain/kotlin"
private const val DESKTOP_OUTPUT_PATH = "generated/cstories/jvmMain/kotlin"
private const val WEB_RESOURCES_PATH = "generated/cstories/wasmJsMain/resources"

/** Optional home page introduction, read from the root of the stories module. */
private const val HOME_MARKDOWN_FILE_NAME = "CSTORIES.md"
private const val CHANGELOG_FILE_NAME = "CHANGELOG.md"
private const val GRADLE_PROPERTIES_FILE_NAME = "gradle.properties"
