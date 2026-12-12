plugins {
    alias(libs.plugins.fibelatti.spotless)
}

buildscript {
    extra["compileSdkVersion"] = 37
    extra["compileSdkMinorVersion"] = 2
    extra["targetSdkVersion"] = 37
    extra["minSdkVersion"] = 26
}
