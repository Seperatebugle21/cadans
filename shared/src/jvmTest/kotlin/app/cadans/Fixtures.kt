package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.Platform
import app.cadans.model.Equipment
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Profile
import app.cadans.store.Days
import app.cadans.store.Now
import app.cadans.store.RecordStore
import app.cadans.sync.CloudConfig
import app.cadans.sync.SecretStore
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.datetime.TimeZone
import java.io.File
import java.util.Properties

class TestNow(var time: Long = 1_798_000_000_000, private val zone: TimeZone = TimeZone.of("Europe/Brussels")) : Now {
    override fun ms(): Long = time
    override fun zone(): TimeZone = zone
    fun advanceDays(days: Int) {
        time += days * 86_400_000L
    }
}

class MemorySecrets : SecretStore {
    val values = mutableMapOf<String, String>()
    override fun read(name: String): String? = values[name]
    override fun write(name: String, value: String?) {
        if (value == null) values.remove(name) else values[name] = value
    }
}

fun userDriver(): SqlDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { RecordStore.schema.create(it) }

/** The same files that ship in the apps, built by tools/build_catalog.py. */
fun catalogDriver(name: String): SqlDriver {
    val file = File("../build/catalog/$name")
    check(file.exists()) { "Run tools/build_catalog.py first: ${file.absolutePath} is missing" }
    return JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", Properties().apply { put("open_mode", "1") })
}

class TestPlatform(
    private val engine: HttpClientEngine = MockEngine { respondError(HttpStatusCode.ServiceUnavailable) },
    override val cloud: CloudConfig? = null,
    var lang: String = "en",
    override val platformName: String = "test",
) : Platform {
    override val userDatabase = userDriver()
    override val genericCatalog = catalogDriver("generic.db")
    override val openFoodFactsCatalog = catalogDriver("off.db")
    override val httpEngine get() = engine
    override val secrets = MemorySecrets()
    override val deviceName = "Test"
    override fun language() = lang
}

fun lifter() = Profile(
    birthDate = Days.of(1992, 3, 4), heightCm = 180.0, goals = listOf(Goal(GoalType.BuildMuscle)),
    equipment = setOf(Equipment.Barbell, Equipment.Dumbbell, Equipment.Cable, Equipment.Machine),
)

fun core(now: TestNow = TestNow(), platform: TestPlatform = TestPlatform()) = AppCore(platform, now)
