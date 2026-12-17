import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
    alias(libs.plugins.aboutLibraries) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.koin.compiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.ktlint) apply false
}

allprojects {
    apply(plugin = rootProject.libs.plugins.ktlint.get().pluginId)

    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set(rootProject.libs.versions.ktlintCli.get())
        android.set(true)
        outputColorName.set("RED")
        ignoreFailures.set(false)
    }

    dependencies.add(
        "ktlintRuleset",
        project(":ktlint-rules"),
    )
}

subprojects {
    apply(plugin = rootProject.libs.plugins.aboutLibraries.get().pluginId)

    configure<com.mikepenz.aboutlibraries.plugin.AboutLibrariesExtension> {
        offlineMode.set(true)
        export {
            excludeFields.addAll("generated")
        }
    }
}

allprojects {
    tasks.withType<Test>().configureEach {
        testLogging {
            events = setOf(
                TestLogEvent.PASSED,
                TestLogEvent.FAILED,
                TestLogEvent.SKIPPED,
                TestLogEvent.STANDARD_OUT,
                TestLogEvent.STANDARD_ERROR,
            )

            exceptionFormat = TestExceptionFormat.FULL
            showExceptions = true
            showCauses = true
            showStackTraces = true
        }
    }
}

// Start Mockito's inline mock maker without attaching to a running test JVM.
configure(
    listOf(
        project(":core:media"),
        project(":feature:player"),
    ),
) {
    val mockitoAgent = configurations.create("mockitoAgent") {
        isCanBeConsumed = false
        isTransitive = false
    }
    dependencies.add(
        mockitoAgent.name,
        rootProject.libs.mockito.core,
    )

    tasks.withType<Test>().configureEach {
        jvmArgumentProviders.add(
            objects.newInstance<MockitoAgentArguments>().apply {
                classpath.from(mockitoAgent)
            },
        )
    }
}

abstract class MockitoAgentArguments : CommandLineArgumentProvider {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    override fun asArguments(): Iterable<String> =
        listOf("-javaagent:${classpath.singleFile.absolutePath}")
}
