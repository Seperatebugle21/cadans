package app.cadans.ios

import app.cadans.app.AppCore
import app.cadans.app.Platform
import app.cadans.app.ThisApp
import app.cadans.catalog.Catalog
import app.cadans.store.Now
import app.cadans.store.RecordStore
import app.cadans.sync.CloudConfig
import app.cadans.sync.SecretStore
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.BetaInteropApi
import kotlinx.datetime.TimeZone
import platform.Foundation.NSClassFromString
import kotlin.time.Clock

/** The user's data lives in [folder]. [catalogFolder] holds the two read-only databases from the app bundle. */
class IosPlatform(
    folder: String,
    catalogFolder: String,
    cloudUrl: String?,
    cloudKey: String?,
    override val secrets: SecretStore,
    override val deviceName: String,
    override val app: ThisApp,
    /** In tests the name of a class of NSURLProtocol that answers in place of the network. */
    private val answers: String?,
    private val currentLanguage: () -> String,
) : Platform {
    override val userDatabase: SqlDriver = NativeSqliteDriver(
        schema = RecordStore.schema,
        name = "user.db",
        onConfiguration = { it.copy(extendedConfig = DatabaseConfiguration.Extended(basePath = folder)) },
    )
    override val genericCatalog: SqlDriver = catalog("generic.db", catalogFolder)
    override val openFoodFactsCatalog: SqlDriver = catalog("off.db", catalogFolder)
    @OptIn(BetaInteropApi::class)
    override val httpEngine: HttpClientEngine by lazy {
        val stand = answers?.let(::NSClassFromString)
        if (stand == null) Darwin.create() else Darwin.create { configureSession { protocolClasses = listOf(stand) } }
    }
    override val cloud: CloudConfig? = CloudConfig.orNull(cloudUrl, cloudKey)
    override val platformName: String = "ios"

    override fun language(): String = currentLanguage()

    /**
     * An installed app cannot write in its bundle, and the library refuses files that it cannot write to.
     * So every connection is an empty database in memory with the real file attached, promised never to change.
     */
    private fun catalog(name: String, folder: String): SqlDriver {
        val ready = object : SqlSchema<QueryResult.Value<Unit>> {
            override val version = Catalog.schema.version
            override fun create(driver: SqlDriver) = QueryResult.Unit
            override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: app.cash.sqldelight.db.AfterVersion) = QueryResult.Unit
        }
        val path = "$folder/$name".replace("%", "%25").replace("?", "%3f").replace("#", "%23").replace("'", "''")
        val attach = DatabaseConfiguration.Lifecycle(onCreateConnection = { it.rawExecSql("ATTACH 'file:$path?immutable=1' AS catalog") })
        return NativeSqliteDriver(schema = ready, name = name, onConfiguration = { it.copy(name = null, inMemory = true, journalMode = JournalMode.DELETE, lifecycleConfig = attach) })
    }

    fun core(): AppCore = AppCore(this)

    fun core(clock: Now): AppCore = AppCore(this, clock)
}

/** The clock of tests and sample data. It stands still while a moment is set and runs normally otherwise. */
class SetClock(private val zoneId: String) : Now {
    private var moment: Long? = null

    fun stopAt(ms: Long) {
        moment = ms
    }

    fun run() {
        moment = null
    }

    override fun ms(): Long = moment ?: Clock.System.now().toEpochMilliseconds()
    override fun zone(): TimeZone = TimeZone.of(zoneId)
}
