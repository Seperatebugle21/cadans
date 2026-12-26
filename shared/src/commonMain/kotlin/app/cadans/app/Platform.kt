package app.cadans.app

import app.cadans.sync.CloudConfig
import app.cadans.sync.SecretStore
import app.cash.sqldelight.db.SqlDriver
import io.ktor.client.engine.HttpClientEngine

/** What each operating system has to provide. */
interface Platform {
    val userDatabase: SqlDriver
    val genericCatalog: SqlDriver
    val openFoodFactsCatalog: SqlDriver
    val httpEngine: HttpClientEngine
    val secrets: SecretStore
    val cloud: CloudConfig?
    val deviceName: String
    val platformName: String

    /** The version that runs, and on what. */
    val app: ThisApp get() = ThisApp()

    /** Two-letter code of the language the app is shown in. */
    fun language(): String
}
