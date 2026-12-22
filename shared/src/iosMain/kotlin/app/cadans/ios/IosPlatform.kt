package app.cadans.ios

import app.cadans.app.AppCore
import app.cadans.app.Platform
import app.cadans.catalog.Catalog
import app.cadans.store.RecordStore
import app.cadans.sync.CloudConfig
import app.cadans.sync.SecretStore
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin

/**
 * Files live in [folder], which is the shared App Group container so that widgets can read them.
 * [catalogFolder] holds the two read-only databases from the app bundle.
 */
class IosPlatform(
    folder: String,
    catalogFolder: String,
    cloudUrl: String?,
    cloudKey: String?,
    override val secrets: SecretStore,
    override val deviceName: String,
    private val currentLanguage: () -> String,
) : Platform {
    override val userDatabase: SqlDriver = NativeSqliteDriver(
        schema = RecordStore.schema,
        name = "user.db",
        onConfiguration = { it.copy(extendedConfig = DatabaseConfiguration.Extended(basePath = folder)) },
    )
    override val genericCatalog: SqlDriver = catalog("generic.db", catalogFolder)
    override val openFoodFactsCatalog: SqlDriver = catalog("off.db", catalogFolder)
    override val httpEngine: HttpClientEngine by lazy { Darwin.create() }
    override val cloud: CloudConfig? = CloudConfig.orNull(cloudUrl, cloudKey)
    override val platformName: String = "ios"

    override fun language(): String = currentLanguage()

    /** The file already contains its tables, so nothing is created and the version check is skipped. */
    private fun catalog(name: String, folder: String): SqlDriver {
        val ready = object : SqlSchema<QueryResult.Value<Unit>> {
            override val version = Catalog.schema.version
            override fun create(driver: SqlDriver) = QueryResult.Unit
            override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: app.cash.sqldelight.db.AfterVersion) = QueryResult.Unit
        }
        return NativeSqliteDriver(
            schema = ready,
            name = name,
            onConfiguration = { it.copy(extendedConfig = DatabaseConfiguration.Extended(basePath = folder)) },
        )
    }

    fun core(): AppCore = AppCore(this)
}
