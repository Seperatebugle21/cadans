plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.roborazzi) apply false
}

val ktlint = configurations.create("ktlint")

dependencies {
    ktlint.name(libs.ktlint.cli) {
        attributes { attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL)) }
    }
}

// `./gradlew ktlint` checks the style set in .editorconfig, `./gradlew ktlintFormat` applies it.
listOf("ktlint" to emptyList(), "ktlintFormat" to listOf("--format")).forEach { (name, flags) ->
    tasks.register<JavaExec>(name) {
        group = "verification"
        description = "Kotlin code style"
        classpath = ktlint
        mainClass.set("com.pinterest.ktlint.Main")
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
        args(flags + listOf("**/*.kt", "**/*.kts", "!**/build/**"))
    }
}
