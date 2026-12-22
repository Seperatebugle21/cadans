import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
}

kotlin {
    // Android consumes the JVM variant; Android-only pieces (SQLite driver, keystore, Health
    // Connect) live in :androidApp and are injected. That keeps this module free of the SDK.
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "CadansCore"
            isStatic = true
        }
    }

    compilerOptions {
        allWarningsAsErrors.set(true)
        freeCompilerArgs.add("-Xexpect-actual-classes")
        optIn.add("kotlin.time.ExperimentalTime")
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines.core)
            api(libs.datetime)
            api(libs.serialization.json)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.negotiation)
            implementation(libs.ktor.client.json)
            implementation(libs.cryptography.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        jvmMain.dependencies {
            implementation(libs.cryptography.optimal)
        }
        jvmTest.dependencies {
            implementation(libs.sqldelight.jvm)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.native)
            implementation(libs.ktor.client.darwin)
            implementation(libs.cryptography.optimal)
        }
    }
}

sqldelight {
    databases {
        create("UserDatabase") {
            packageName.set("app.cadans.db")
            srcDirs.setFrom("src/commonMain/sqldelight/user")
            verifyMigrations.set(true)
        }
        create("CatalogDatabase") {
            packageName.set("app.cadans.catalog.db")
            srcDirs.setFrom("src/commonMain/sqldelight/catalog")
        }
    }
}

// The live tests in CloudLiveTest talk to backend/compose.yml. They are skipped without an address.
tasks.withType<Test>().configureEach {
    maxParallelForks = 4
    val server = providers.environmentVariable("CADANS_TEST_SERVER").orNull
    if (server != null) environment("CADANS_TEST_SERVER", server)
    inputs.property("testServer", server ?: "")
    inputs.dir(rootProject.layout.buildDirectory.dir("catalog")).withPathSensitivity(PathSensitivity.RELATIVE)
}
