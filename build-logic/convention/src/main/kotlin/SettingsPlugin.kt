import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode
import org.gradle.kotlin.dsl.maven

/**
 * Configures the settings of the main build.
 *
 * Applying it to the settings script also loads every plugin this module depends on in the settings classloader,
 * making them available to all projects from a single classloader.
 */
@Suppress("Unused")
class SettingsPlugin : Plugin<Settings> {

    override fun apply(target: Settings) {
        with(target) {
            configureDependencyResolution()
            enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
        }
    }

    @Suppress("UnstableApiUsage")
    private fun Settings.configureDependencyResolution() {
        dependencyResolutionManagement.apply {
            repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
            repositories.apply {
                maven(url = "https://maven.google.com/") {
                    mavenContent {
                        includeGroupAndSubgroups("androidx")
                        includeGroupAndSubgroups("com.android")
                        includeGroupAndSubgroups("com.google")
                    }
                }

                mavenCentral()
            }
        }
    }
}
