import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

fun setting(name: String): String = providers.environmentVariable(name).orElse(providers.gradleProperty(name)).getOrElse("")

android {
    namespace = "app.cadans.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.cadans"
        minSdk = 26
        targetSdk = 37
        versionCode = setting("CADANS_BUILD").toIntOrNull() ?: 1
        versionName = setting("CADANS_VERSION")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Every phone from the last ten years, and emulators.
        ndk.abiFilters += setOf("arm64-v8a", "armeabi-v7a", "x86_64")
        // The project address and the public key of Supabase. Both are meant to be public. Empty means no sync.
        buildConfigField("String", "CLOUD_URL", "\"${setting("CADANS_CLOUD_URL")}\"")
        buildConfigField("String", "CLOUD_KEY", "\"${setting("CADANS_CLOUD_KEY")}\"")
    }

    signingConfigs {
        create("release") {
            val file = setting("CADANS_KEYSTORE")
            if (file.isNotEmpty()) {
                storeFile = file(file)
                storePassword = setting("CADANS_KEYSTORE_PASSWORD")
                keyAlias = "cadans"
                keyPassword = setting("CADANS_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without a private key the build is signed with this machine's debug key. It installs, but not over a build of another
            // machine. See tools/android_key.sh.
            signingConfig = signingConfigs.getByName(if (setting("CADANS_KEYSTORE").isNotEmpty()) "release" else "debug")
        }
    }

    // The small sounds, which the iPhone uses too. tools/make_sounds.py makes them.
    sourceSets.getByName("main").res.directories.add("../sounds")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        // Texts live in i18n/strings.psv, which the build checks itself.
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
        // The icon is only found in a folder with the version in its name.
        disable += "ObsoleteSdkInt"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "2g"
            it.maxParallelForks = 3
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
        }
    }

    packaging.resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/**")
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
        optIn.addAll("androidx.compose.material3.ExperimentalMaterial3Api", "kotlin.time.ExperimentalTime", "androidx.compose.foundation.layout.ExperimentalLayoutApi")
    }
}

/** Copies the reference databases, made by tools/build_catalog.py, into the assets. */
abstract class CopyCatalog : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val databases: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val files = databases.files.filter { it.exists() }
        require(files.size == 2) { "Run tools/build_catalog.py first" }
        files.forEach { it.copyTo(output.get().file("catalog/${it.name}").asFile, overwrite = true) }
        val stamp = files.joinToString("-") { file ->
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).take(6).joinToString("") { "%02x".format(it) }
        }
        output.get().file("catalog/version").asFile.writeText(stamp)
    }
}

val copyCatalog = tasks.register<CopyCatalog>("copyCatalog") {
    databases.from(rootProject.layout.buildDirectory.files("catalog/generic.db", "catalog/off.db"))
}

androidComponents.onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(copyCatalog, CopyCatalog::output) }

dependencies {
    implementation(project(":shared"))
    implementation(libs.sqldelight.android)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.navigation.suite)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle)
    implementation(libs.androidx.navigation)
    implementation(libs.androidx.core)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.health)
    implementation(libs.androidx.glance)
    implementation(libs.androidx.glance.material)
    implementation(libs.androidx.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.media.transformer)
    implementation(libs.androidx.media.effect)
    // At least 2.12: Glance brings 2.7.1, whose shrinking rules lose a constructor, and then the released app crashes at once.
    implementation(libs.androidx.work)
    // Reads codes with the camera. The other one draws them, and also does that in the tests, where there is no phone.
    implementation(libs.zxing.cpp)
    implementation(libs.zxing.core)
    implementation(libs.litert)
    // Reads the text on a label, on the phone. The manifest takes out what it would tell Google.
    implementation(libs.mlkit.text)
    constraints {
        implementation(libs.guava) { because("Health Connect brings 33.2.1, which has a known vulnerability (GHSA-xxph-c9ww-hj94)") }
    }

    testImplementation(platform(libs.compose.bom))
    testImplementation(kotlin("test"))
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.sqldelight.jvm)
    testImplementation(libs.ktor.client.mock)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
