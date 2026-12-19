import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.Component
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

@Suppress("Unused")
class AndroidCommonPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            applyCommonPlugins()
            configureSdkCompatibility()
            configureKotlin()
            configureCompose()
            configureCoreLibraryDesugaring()
            configureLibraryBuildTypes()
        }
    }

    private fun Project.applyCommonPlugins() {
        apply(plugin = versionCatalog.findPluginIdByAlias("cache-fix"))
        apply(plugin = versionCatalog.findPluginIdByAlias("fibelatti-spotless"))
    }

    private fun Project.configureSdkCompatibility() {
        val compileSdkVersion: Int = findExtraInHierarchy("compileSdkVersion")
        val compileSdkMinorVersion: Int = findExtraInHierarchy("compileSdkMinorVersion")
        val minSdkVersion: Int = findExtraInHierarchy("minSdkVersion")

        extensions.getByType<CommonExtension>().apply {
            compileSdk = compileSdkVersion
            compileSdkMinor = compileSdkMinorVersion

            defaultConfig.apply {
                minSdk = minSdkVersion
            }

            compileOptions.apply {
                sourceCompatibility(javaVersion)
                targetCompatibility(javaVersion)
            }
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    private fun Project.configureKotlin() {
        val extension = extensions.getByType<KotlinProjectExtension>()

        extension.returnValueCheckerMode.set(ReturnValueCheckerMode.Full)
        extension.returnValueCheckerModeForTests.set(ReturnValueCheckerMode.Disabled)

        configureAndroidReturnValueCheckerMode(extension)

        tasks.withType<KotlinCompile>().configureEach {
            compilerOptions {
                allWarningsAsErrors.set(true)
                jvmTarget.set(JvmTarget.fromTarget(javaVersion.toString()))
                freeCompilerArgs.set(
                    buildList {
                        addAll(freeCompilerArgs.get())
                        add("-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi")
                        add("-opt-in=kotlin.ExperimentalStdlibApi")
                    },
                )
            }
        }

        dependencies {
            implementation("coroutines-core")
        }
    }

    /**
     * Applies the Kotlin extension's return value checker modes to the compile tasks of Android components.
     *
     * The Kotlin Gradle Plugin only applies these modes to the compilations it creates, which excludes the ones
     * registered by AGP's built-in Kotlin support. Every component nested in a variant (unit tests, instrumented
     * tests and test fixtures) is considered test code.
     */
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    @Suppress("UnstableApiUsage")
    private fun Project.configureAndroidReturnValueCheckerMode(extension: KotlinProjectExtension) {
        val mainMode = extension.returnValueCheckerMode
        val testMode = extension.returnValueCheckerModeForTests.orElse(mainMode)

        extensions.getByType(AndroidComponentsExtension::class.java).onVariants { variant ->
            val componentModes = listOf(variant to mainMode) + variant.nestedComponents.map { it to testMode }

            for ((component: Component, mode: Provider<ReturnValueCheckerMode>) in componentModes) {
                val taskName: String = component.computeTaskName("compile", "Kotlin")

                tasks.withType<KotlinCompile>()
                    .named { it == taskName }
                    .configureEach { returnValueCheckerMode.set(mode) }
            }
        }
    }

    private fun Project.configureCompose() {
        apply(plugin = versionCatalog.findPluginIdByAlias("compose-compiler"))

        extensions.getByType<CommonExtension>().apply {
            buildFeatures.apply {
                compose = true
            }
        }

        extensions.findByType(ComposeCompilerGradlePluginExtension::class.java)?.apply {
            stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_compiler_config.conf"))

            if (project.findProperty("composeCompilerReports") == "true") {
                val destinationDir = project.layout.buildDirectory.dir("compose_compiler")
                reportsDestination.set(destinationDir)
                metricsDestination.set(destinationDir)
            }
        }

        dependencies {
            implementation("compose-runtime")
            implementation("compose-material3")
            implementation("compose-ui")
            implementation("compose-ui-tooling-preview")
            debugImplementation("compose-ui-tooling")
        }
    }

    private fun Project.configureCoreLibraryDesugaring() {
        extensions.getByType<CommonExtension>().apply {
            compileOptions.apply {
                isCoreLibraryDesugaringEnabled = true
            }
        }

        dependencies {
            "coreLibraryDesugaring"(versionCatalog.findLibrary("core-library-desugaring").get())
        }
    }

    /**
     * Disables the debug build type in library modules, building only their release variant.
     *
     * The app's debug variant falls back to the release variant of its library dependencies.
     */
    private fun Project.configureLibraryBuildTypes() {
        pluginManager.withPlugin("com.android.library") {
            extensions.getByType<LibraryExtension>().apply {
                testBuildType = "release"
            }
            extensions.getByType<LibraryAndroidComponentsExtension>().apply {
                beforeVariants(selector().withBuildType("debug")) { builder ->
                    builder.enable = false
                }
            }
        }

        pluginManager.withPlugin("com.android.application") {
            extensions.getByType<ApplicationExtension>().apply {
                buildTypes {
                    debug {
                        matchingFallbacks += "release"
                    }
                }
            }
        }
    }
}
