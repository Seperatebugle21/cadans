package app.cadans.android.platform

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cadans.android.BuildConfig
import app.cadans.app.Platform
import app.cadans.catalog.Catalog
import app.cadans.store.RecordStore
import app.cadans.sync.CloudConfig
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import java.util.Locale

/** Choices that belong to this device and are not synced. */
class DevicePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("device", Context.MODE_PRIVATE)

    /** Empty means: follow the device. */
    var language: String
        get() = prefs.getString("language", "") ?: ""
        set(value) = prefs.edit { putString("language", value) }

    var theme: String
        get() = prefs.getString("theme", "") ?: ""
        set(value) = prefs.edit { putString("theme", value) }

    var healthConnected: Boolean
        get() = prefs.getBoolean("health", false)
        set(value) = prefs.edit { putBoolean("health", value) }

    /** When Health Connect was read, or 0. */
    var healthReadAt: Long
        get() = prefs.getLong("health_read", 0)
        set(value) = prefs.edit { putLong("health_read", value) }

    /** Whether an activity may show its way on a map. Somebody else gives that map, so a person chooses it first. */
    var showsMaps: Boolean
        get() = prefs.getBoolean("maps", false)
        set(value) = prefs.edit { putBoolean("maps", value) }

    /** Until when it is known how the app ended before. */
    var exitSeen: Long
        get() = prefs.getLong("exits", 0)
        set(value) = prefs.edit { putLong("exits", value) }

    var locks: Boolean
        get() = prefs.getBoolean("locks", false)
        set(value) = prefs.edit { putBoolean("locks", value) }
}

class AndroidPlatform(private val context: Context) : Platform {
    private val preferences = DevicePreferences(context)

    override val userDatabase: SqlDriver = AndroidSqliteDriver(
        schema = RecordStore.schema,
        context = context,
        name = "user.db",
        callback = object : AndroidSqliteDriver.Callback(RecordStore.schema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                db.enableWriteAheadLogging()
            }
        },
    )
    private val catalogs = CatalogFiles(context).also { it.prepare() }
    override val genericCatalog: SqlDriver = catalogs.open("generic.db")
    override val openFoodFactsCatalog: SqlDriver = catalogs.open("off.db")
    override val httpEngine: HttpClientEngine by lazy { OkHttp.create() }
    override val secrets = KeystoreSecrets(context)
    override val cloud: CloudConfig? = CloudConfig.orNull(BuildConfig.CLOUD_URL, BuildConfig.CLOUD_KEY)
    override val deviceName: String =
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: "${Build.MANUFACTURER} ${Build.MODEL}"
    override val platformName: String = "android"
    override val app = thisApp

    override fun language(): String = preferences.language.ifEmpty { Locale.getDefault().language }
}

/** Unpacks the reference databases once for each version of the data. */
private class CatalogFiles(private val context: Context) {
    private val version = context.assets.open("catalog/version").use { it.readBytes().decodeToString().trim() }

    private fun file(name: String): File = context.getDatabasePath("catalog-$version-$name")

    fun prepare() {
        val folder = file("off.db").parentFile ?: return
        folder.mkdirs()
        for (name in listOf("generic.db", "off.db")) {
            val target = file(name)
            if (target.exists()) continue
            // Written under another name first, so an interruption never leaves half a database.
            val part = File(folder, "${target.name}.part")
            context.assets.open("catalog/$name").use { source -> part.outputStream().use { source.copyTo(it) } }
            check(part.renameTo(target)) { "Could not store $name" }
        }
        folder.listFiles()?.filter { it.name.startsWith("catalog-") && !it.name.startsWith("catalog-$version-") }?.forEach { it.delete() }
    }

    fun open(name: String): SqlDriver = AndroidSqliteDriver(
        schema = Catalog.schema,
        context = context,
        name = file(name).name,
        // The file already has its tables.
        callback = object : AndroidSqliteDriver.Callback(Catalog.schema) {
            override fun onCreate(db: SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        },
    )
}
