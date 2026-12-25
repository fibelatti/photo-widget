@file:Suppress("UnstableApiUsage")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.about.libraries)
    alias(libs.plugins.licensee)

    alias(libs.plugins.fibelatti.android.common)
    alias(libs.plugins.fibelatti.manifest.permission.validation)
}

object AppInfo {

    const val APP_NAME = "Material Photo Widget"
    const val APPLICATION_ID = "com.fibelatti.photowidget"

    private const val VERSION_MAJOR = 1
    private const val VERSION_MINOR = 51
    private const val VERSION_PATCH = 1
    private const val VERSION_BUILD = 0

    const val VERSION_CODE: Int = VERSION_MAJOR * 1_000_000 +
        VERSION_MINOR * 10_000 +
        VERSION_PATCH * 100 +
        VERSION_BUILD

    @Suppress("KotlinConstantConditions", "SimplifyBooleanWithConstants")
    val versionName: String = buildString {
        append("$VERSION_MAJOR.$VERSION_MINOR")
        if (VERSION_PATCH != 0) append(".$VERSION_PATCH")
    }
}

android {
    val targetSdkVersion: Int = findExtraInHierarchy("targetSdkVersion")

    namespace = "com.fibelatti.photowidget"

    buildFeatures {
        buildConfig = true
        resValues = true
        viewBinding = true
    }

    androidResources {
        generateLocaleConfig = false
    }

    defaultConfig {
        applicationId = AppInfo.APPLICATION_ID
        versionCode = AppInfo.VERSION_CODE
        versionName = AppInfo.versionName
        targetSdk = targetSdkVersion

        base.archivesName = "$applicationId-v$versionName-$versionCode"

        vectorDrawables.useSupportLibrary = true

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = File("$rootDir/keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }

        create("release") {
            storeFile = File("$rootDir/keystore/release.jks")
            storePassword = System.getenv("SIGNING_STORE_PASSWORD")
            keyAlias = System.getenv("SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }

        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            isCrunchPngs = false

            if (System.getenv("SIGN_BUILD").toBoolean()) {
                signingConfig = signingConfigs.getByName("release")
            }

            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    File("proguard-rules.pro"),
                ),
            )
        }
    }

    sourceSets {
        forEach { sourceSet -> sourceSet.java.directories += "src/${sourceSet.name}/kotlin" }
    }

    packaging {
        resources.excludes.add("META-INF/LICENSE.md")
        resources.excludes.add("META-INF/LICENSE-notice.md")
    }

    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }

    testOptions {
        animationsDisabled = true
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    lint {
        warningsAsErrors = true
    }
}

androidComponents {
    onVariants { variant ->
        val appName = StringBuilder().apply {
            append(AppInfo.APP_NAME)
            if (variant.name.contains("debug", ignoreCase = true)) append(" Dev")
        }.toString()

        variant.resValues.put(
            variant.makeResValueKey("string", "app_name"),
            com.android.build.api.variant.ResValue(appName, null),
        )

        variant.androidResources.localeFilters
            .addAll("en", "de", "es", "fil", "fr", "it", "iw", "ja", "pt", "ro", "ru", "sr", "tr", "zh")
    }
}

ksp {
    arg("room.incremental", "true")
    arg("room.generateKotlin", "true")
}

room {
    schemaDirectory("$projectDir/schemas")
}

aboutLibraries {
    collect {
        filterVariants.add("release")
    }

    export {
        variant = "release"
        excludeFields = setOf("generated")
    }

    library {
        duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
        duplicationRule = com.mikepenz.aboutlibraries.plugin.DuplicateRule.EXACT
    }
}

licensee {
    allow("Apache-2.0")
    allow("MIT")
}

dependencies {
    implementation(projects.ui)

    // Kotlin
    implementation(libs.kotlin.serialization)
    implementation(libs.kotlin.datetime)
    implementation(libs.coroutines.android)

    // Android Platform
    implementation(libs.appcompat)
    implementation(libs.activity.compose)
    implementation(libs.material)
    implementation(libs.graphics.shapes)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.palette)
    implementation(libs.work.runtime)

    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)

    // Compose
//    implementation(libs.compose.material)
    implementation(libs.adaptive.android)

    // Misc
    ksp(libs.kotlin.metadata.jvm)
    ksp(libs.dagger.hilt.compiler)
    ksp(libs.hilt.compiler)
    implementation(libs.dagger.hilt.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.hilt.work)

    implementation(libs.room.runtime)
    ksp(libs.room.compiler)

    implementation(libs.image.cropper)
    implementation(libs.coil)
    implementation(libs.gif.drawable)
    implementation(libs.reorderable)
    implementation(libs.colorpicker.compose)
    implementation(libs.zoomable)

    implementation(libs.about.libraries)

    implementation(libs.timber)
    debugImplementation(libs.leakcanary)

    // Instrumented tests
    androidTestImplementation(libs.test.runner)
    androidTestUtil(libs.test.orchestrator)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.espresso.intents)
    androidTestImplementation(libs.uiautomator)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.truth)
}

// Logs the version being built. Every variant build depends on `preBuild`.
tasks.named("preBuild") {
    val versionCode = AppInfo.VERSION_CODE
    val versionName = AppInfo.versionName
    doLast {
        logger.lifecycle("App version: $versionName ($versionCode)")
    }
}

// Prints the current version code. Used for GitHub releases.
tasks.register("printReleaseVersionCode") {
    description = "Prints the current version code to the console."
    val versionCode = AppInfo.VERSION_CODE
    doLast {
        println(versionCode)
    }
}
