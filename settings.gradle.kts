pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "cadans"

include(":shared")

// The shared module and its tests build without an Android SDK, for example on a Mac that only builds iOS.
if (providers.environmentVariable("ANDROID_HOME").isPresent || file("local.properties").exists()) include(":androidApp")
