import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.fibelatti.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
        freeCompilerArgs.set(listOf("-Xcontext-parameters"))
    }
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.serialization.gradle.plugin)
    implementation(libs.compose.gradle.plugin)
    implementation(libs.ksp.gradle.plugin)
    implementation(libs.hilt.gradle.plugin)
    implementation(libs.room.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.cache.fix.gradle.plugin)
    implementation(libs.about.libraries.gradle.plugin)
    implementation(libs.licensee.gradle.plugin)
}

tasks {
    validatePlugins {
        enableStricterValidation = true
        failOnWarning = true
    }
}

gradlePlugin {
    plugins {
        register("settings") {
            id = libs.plugins.fibelatti.settings.get().pluginId
            implementationClass = "SettingsPlugin"
        }

        register("androidCommon") {
            id = libs.plugins.fibelatti.android.common.get().pluginId
            implementationClass = "AndroidCommonPlugin"
        }

        register("manifestPermissionValidation") {
            id = libs.plugins.fibelatti.manifest.permission.validation.get().pluginId
            implementationClass = "ManifestPermissionValidationPlugin"
        }

        register("spotless") {
            id = libs.plugins.fibelatti.spotless.get().pluginId
            implementationClass = "SpotlessPlugin"
        }
    }
}
