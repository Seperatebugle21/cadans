import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
}

/** Turns i18n/strings.psv into the enum `T`, so a missing or misspelled text cannot compile, and i18n/news.psv into `NEWS`. */
@CacheableTask
abstract class GenerateTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val table: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val news: RegularFileProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun generate() {
        val placeholders = Regex("""\{\d}""")
        val seen = mutableSetOf<String>()
        val inSwift = mutableSetOf<String>()
        val entries = table.get().asFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val cells = line.split(" | ").map { it.trim() }
            require(cells.size == 5 && cells.all { it.isNotEmpty() }) { "Expected a key and four texts: $line" }
            require(seen.add(cells[0])) { "Double key ${cells[0]}" }
            require(cells.drop(1).map { placeholders.findAll(it).map { m -> m.value }.sorted().toList() }.distinct().size == 1) { "Different values in ${cells[0]}" }
            // Without a name of its own an entry reaches Swift in lower case only: customizehomebody.
            val swift = cells[0].split("_").joinToString("") { it.replaceFirstChar(Char::uppercase) }.replaceFirstChar(Char::lowercase)
            // Swift would show one text in the place of the other.
            require(inSwift.add(swift)) { "Another key is also called $swift in Swift: ${cells[0]}" }
            "    @ObjCName(\"$swift\") ${cells[0]}(" + cells.drop(1).joinToString(", ", transform = ::quoted) + "),"
        }
        output.get().file("app/cadans/text/T.kt").asFile.apply { parentFile.mkdirs() }.writeText(
            "@file:OptIn(ExperimentalObjCName::class)\n\npackage app.cadans.text\n\nimport kotlin.experimental.ExperimentalObjCName\nimport kotlin.native.ObjCName\n\n/** Generated from i18n/strings.psv. */\nenum class T(internal val en: String, internal val nl: String, internal val fr: String, internal val de: String) {\n" +
                entries.joinToString("\n") + "\n}\n",
        )
        val versions = news.get().asFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            line.split(" | ").map { it.trim() }.also { cells -> require(cells.size == 5 && cells.all { it.isNotEmpty() }) { "Expected a version and four texts: $line" } }
        }
        output.get().file("app/cadans/text/News.kt").asFile.writeText(
            "package app.cadans.text\n\n/** Generated from i18n/news.psv: a version, and what is new in it in each language. */\ninternal val NEWS: List<List<String>> = listOf(\n" +
                versions.joinToString("\n") { cells -> "    listOf(" + cells.joinToString(", ", transform = ::quoted) + ")," } + "\n)\n",
        )
    }

    private fun quoted(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\""
}

val generateTexts = tasks.register<GenerateTexts>("generateTexts") {
    table.set(rootProject.layout.projectDirectory.file("i18n/strings.psv"))
    news.set(rootProject.layout.projectDirectory.file("i18n/news.psv"))
    output.set(layout.buildDirectory.dir("generated/texts"))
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
        commonMain { kotlin.srcDir(generateTexts) }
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
