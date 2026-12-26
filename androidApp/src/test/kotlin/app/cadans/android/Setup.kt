package app.cadans.android

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.cadans.android.platform.AndroidPlatform
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.DeviceState
import app.cadans.app.AdminBook
import app.cadans.app.AppCore
import app.cadans.app.HealthImport
import app.cadans.app.Platform
import app.cadans.app.ThisApp
import app.cadans.health.Signal
import app.cadans.health.SignalReading
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.DataSource
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.GoalType
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.SetEntry
import app.cadans.model.SleepNight
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.store.Now
import app.cadans.store.RecordStore
import app.cadans.sync.CloudConfig
import app.cadans.sync.SecretStore
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import io.ktor.client.engine.HttpClientEngine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Replaces the real application, so that tests decide when the databases open. */
class TestApp : Application()

/** Wednesday 9 December 2026, 18:20 in Brussels. */
class TestNow(var time: Long = 1_796_836_800_000) : Now {
    override fun ms(): Long = time
    override fun zone(): TimeZone = TimeZone.of("Europe/Brussels")
}

/** What the server sends to somebody who runs the app. */
fun String.asAdmin(level: Int = AdminBook.NEWEST) = replace(Regex("\"level\": \\d+"), "\"level\": $level")
    .replace("\"moderator\": false", """"moderator": true, "desk": {"reports":2,"appeals":1,"feedback":2,"products":2,"mark":"9.3.21.6","data_bytes":38500000,"file_bytes":214000000}""")

/**
 * The key store of Android only exists on a phone, so secrets stay in memory here.
 * With [admin] this person runs the app. With [social] somebody is signed in with friends and a challenge, as the app last saw them. The address leads nowhere, so every request fails.
 */
private class TestPlatform(platform: AndroidPlatform, social: Boolean, server: String?, admin: Boolean, engine: HttpClientEngine?, build: Int) : Platform by platform {
    override val app = ThisApp(BuildConfig.VERSION_NAME, build, "Test phone")
    override val userDatabase = Damaged(platform.userDatabase)
    override val httpEngine = engine ?: platform.httpEngine
    override val cloud = CloudConfig.orNull(server ?: "http://127.0.0.1:9".takeIf { social }, "test") ?: platform.cloud
    override val secrets = object : SecretStore {
        private val values = mutableMapOf<String, String?>()
        override fun read(name: String): String? = values[name]
        override fun write(name: String, value: String?) = values.set(name, value)
    }

    init {
        if (social) {
            secrets.write("session", """{"access_token":"x","refresh_token":"x","user":{"id":"me","email":"anna@example.com"},"expiresAtMs":9999999999999}""")
            val store = RecordStore(userDatabase, TestNow())
            for (name in listOf("social", "social_posts")) store.putSetting(name, checkNotNull(TestApp::class.java.getResource("/$name.json")).readText().let { if (admin) it.asAdmin() else it })
        }
    }
}

/** The database of a phone on which one [shelf] cannot be read any more. */
class Damaged(private val driver: SqlDriver) : SqlDriver by driver {
    @Volatile var shelf: String? = null

    override fun <R> executeQuery(identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>, parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<R> {
        shelf?.let { bad ->
            var asked = false
            binders?.invoke(object : SqlPreparedStatement {
                override fun bindString(index: Int, string: String?) = if (string == bad) asked = true else Unit
                override fun bindBytes(index: Int, bytes: ByteArray?) = Unit
                override fun bindLong(index: Int, long: Long?) = Unit
                override fun bindDouble(index: Int, double: Double?) = Unit
                override fun bindBoolean(index: Int, boolean: Boolean?) = Unit
            })
            check(!asked) { "Anna slept badly" }
        }
        return driver.executeQuery(identifier, sql, mapper, parameters, binders)
    }
}

/** The real Android platform with the food and exercise data that ships in the app. A [build] of 1 never asks for a newer version. */
class Harness(language: String = "en", theme: String = "light", val now: TestNow = TestNow(), social: Boolean = false, server: String? = null, admin: Boolean = false, engine: HttpClientEngine? = null, build: Int = 1) {
    val context: Application = ApplicationProvider.getApplicationContext()
    val device = DeviceState(DevicePreferences(context)).also { it.language = language; it.theme = theme }
    private val platform = TestPlatform(AndroidPlatform(context), social, server, admin, engine, build)
    val secrets: SecretStore get() = platform.secrets
    val database: Damaged get() = platform.userDatabase
    val core = AppCore(platform, now)
}

/** Two products that were looked up before, the same as in the iPhone tests. The first one is Nutella. */
fun Harness.scanned() {
    core.products.online = true
    core.store.putSetting("products_recent", checkNotNull(TestApp::class.java.getResource("/products.json")).readText())
}

fun adult(goals: List<GoalType> = listOf(GoalType.BuildMuscle, GoalType.SleepBetter)) = OnboardingAnswers(
    birthDate = LocalDate(1994, 5, 17), goals = goals, activities = setOf(ActivityType.Gym, ActivityType.Running, ActivityType.Cycling),
    experience = Experience.Intermediate, trainingDays = 4, sessionMinutes = 60, equipment = Equipment.entries.toSet(),
    heightCm = 178.0, weightKg = 76.4, permissions = CoachPermission.entries.toSet(),
)

/** Ten weeks of believable use, entered through the same functions the screens call. */
fun Harness.fill() {
    val t = core.texts()
    val end = now.time
    val today = now.today()
    core.profiles.finishOnboarding(adult())
    core.training.acceptPlan(core.starterPlan()!!, false)
    for (back in 70 downTo 1) {
        val day = today.minus(back, DateTimeUnit.DAY)
        if (day.dayOfWeek.ordinal !in listOf(0, 1, 3, 5) || back % 23 == 0) continue
        now.time = now.at(day, 18 * 60)
        val routine = core.training.nextRoutine()!!
        val workout = core.training.start(routine, routine.name)
        now.time += (52 + back % 14) * 60_000L
        val week = (70 - back) / 7
        core.training.finish(
            workout.copy(
                exercises = workout.exercises.mapIndexed { i, e ->
                    val base = listOf(60.0, 72.5, 40.0, 25.0, 17.5, 12.5, 30.0, 20.0)[i % 8]
                    e.copy(sets = e.sets.mapIndexed { n, s -> if (s.seconds != null) s.copy(seconds = 30 + week * 3 - n * 5, done = true) else SetEntry(s.id, s.kind, weightKg = base + (week + 1) / 2 * 2.5, reps = 10 - n + week % 2, rir = 2, done = true) })
                },
            ),
            7,
        )
    }
    now.time = end
    val measurements = mutableListOf<Measurement>()
    val nights = mutableListOf<SleepNight>()
    val signals = mutableListOf<SignalReading>()
    for (back in 90 downTo 0) {
        val day = today.minus(back, DateTimeUnit.DAY)
        val wave = sin(back * 0.9)
        fun add(metric: Metric, value: Double) = measurements.add(Measurement("", metric, value, day, now.at(day, 7 * 60), DataSource.HealthConnect, "$metric$back"))
        if (back % 3 == 0) add(Metric.Weight, 76.4 + (90 - back) * 0.012 + wave * 0.3)
        add(Metric.Steps, 7600 + wave * 2600)
        add(Metric.RestingHeartRate, 56 - wave * 2)
        add(Metric.HeartRateVariability, 58 + wave * 7)
        val asleep = (438 + wave * 34).toInt()
        val wake = now.at(day, 7 * 60 + (wave * 12).toInt())
        val start = wake - (asleep + 22) * 60_000L
        val deep = 85 + (wave * 9).toInt()
        val light = asleep - deep - 101
        nights += SleepNight(
            "", day, start, wake, asleep, deep, 101, light, 22, DataSource.HealthConnect, "n$back",
            phases = "L14D${deep - 47}L22A2R12L30D31L18R22A6L${light - 172}D16L26R31A3L38R36L24A11",
        )
        fun signal(signal: Signal, minute: Int, value: Double) = signals.add(SignalReading(signal, start + minute * 60_000L, value))
        for (minute in 0..asleep + 22 step 10) signal(Signal.Heart, minute, 49 - wave * 2 + 11 * exp(-minute / 80.0) + 2.5 * sin(minute / 33.0) + 6 * (minute / 460.0).pow(4))
        for (hour in 1..6) {
            signal(Signal.Breathing, hour * 60, 14.4 + wave * 0.3 + hour % 3 * 0.2)
            signal(Signal.Oxygen, hour * 60, 96.0 + hour % 3 - if (hour == 4) 3 else 0)
            signal(Signal.Variability, hour * 60, 60 + wave * 7 + hour)
        }
        signal(Signal.Temperature, 200, 34.6 + wave * 0.15 + if (back == 0) 0.5 else 0.0)
        if (back in 1..30) core.health.saveCheckIn(day, 3 + (wave > 0.2).compareTo(false), 4, 3 + (back % 2), 4, "")
    }
    core.health.import(HealthImport(measurements, nights, emptyList(), signals))
    core.health.addActivity(ActivityType.Running, today.minus(3, DateTimeUnit.DAY), now.at(today.minus(3, DateTimeUnit.DAY), 9 * 60), 42, 7400.0, 6, "")
    core.health.addActivity(ActivityType.Cycling, today.minus(6, DateTimeUnit.DAY), now.at(today.minus(6, DateTimeUnit.DAY), 14 * 60), 95, 38_200.0, 5, "")
    val foods = listOf("havermout" to 60.0, "melk halfvol" to 200.0, "banaan" to 120.0, "volkoren brood" to 105.0, "kipfilet" to 150.0, "rijst" to 180.0)
        .mapNotNull { (name, grams) -> core.nutrition.search(name).firstOrNull { it.per100g.amounts.size > 6 }?.let { it to grams } }
    for (back in 21 downTo 0) {
        val day = today.minus(back, DateTimeUnit.DAY)
        foods.forEachIndexed { i, (food, grams) -> if (back > 0 || i < 5) core.nutrition.log(food, grams * (1 + (back % 4) * 0.1), if (i < 3) Meal.Breakfast else if (i < 5) Meal.Lunch else Meal.Dinner, day) }
    }
    core.nutrition.saveRecipe(null, "Chicken with rice", foods.takeLast(2).map { (food, _) -> Ingredient(food, 700.0) }, 2.0, null)
    core.milestones.addDistance(ActivityType.Running, 10_000.0, today.plus(60, DateTimeUnit.DAY))
    core.milestones.addWeight(79.0, today.plus(90, DateTimeUnit.DAY))
    core.nutrition.addWater(500, today)
    core.nutrition.addWater(250, today)
    check(t.language == device.language)
}
