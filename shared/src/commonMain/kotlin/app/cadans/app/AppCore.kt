package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.health.RecoveryBand
import app.cadans.home.Home
import app.cadans.home.HomeCard
import app.cadans.home.HomeSituation
import app.cadans.onboarding.Onboarding
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.text.Texts
import app.cadans.sync.Backup
import app.cadans.sync.Cloud
import app.cadans.sync.SyncEngine
import app.cadans.store.Now
import app.cadans.store.SystemNow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

fun interface Subscription {
    fun cancel()
}

/** The one object both apps talk to. */
class AppCore(platform: Platform, now: Now = SystemNow) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val shelves = Shelves(now)
    private val secrets = platform.secrets

    val store = RecordStore(platform.userDatabase, now)
    val catalog = Catalog(platform.genericCatalog, platform.openFoodFactsCatalog, platform::language)
    val profiles = ProfileBook(store, shelves)
    val training = TrainingBook(store, shelves, catalog, profiles)
    val nutrition = NutritionBook(store, shelves, catalog)
    val health = HealthBook(store, shelves, profiles)
    val coach = CoachBook(store, shelves, profiles, training, nutrition, health)
    val backup = Backup(store)
    val reminders = ReminderBook(store, training, nutrition, health)

    /** Null when this build has no cloud project configured. The app then works fully offline. */
    val cloud: Cloud? = platform.cloud?.let { Cloud(it, platform.httpEngine, platform.secrets, now::ms) }
    val sync: SyncEngine? = cloud?.let { SyncEngine(store, it, platform.secrets) }

    /** Null together with [cloud]. */
    val account: AccountBook? = if (cloud != null && sync != null) AccountBook(store, cloud, sync, profiles, platform) else null

    private var texts = Texts(platform.language(), now)
    private val language = platform::language

    val trash = TrashBook(store, shelves, ::texts)

    /** The texts for the current language. */
    fun texts(): Texts = language().let { if (Texts(it, store.now).language != texts.language) texts = Texts(it, store.now); texts }

    fun onboarding(): Onboarding = Onboarding(store.now.today())

    fun homeCards(workoutActive: Boolean, coachHasNews: Boolean): List<HomeCard> {
        val profile = profiles.profile() ?: return emptyList()
        val today = store.now.today()
        val situation = HomeSituation(
            workoutActive = workoutActive,
            checkedIn = health.checkIn(today) != null,
            recoveryLow = health.recovery(today)?.band == RecoveryBand.Low,
            hasSleepData = health.sleepSummary() != null,
            coachHasNews = coachHasNews,
        )
        return Home.cards(profile, profiles.homeLayout(), situation)
    }

    /** Calls [onChange] on the main thread after every change in the data. For Swift; Kotlin can collect the flow. */
    fun observe(onChange: () -> Unit): Subscription {
        val job = scope.launch { store.revision.drop(1).collect { onChange() } }
        return Subscription { job.cancel() }
    }

    fun observeSync(onChange: (app.cadans.sync.SyncState) -> Unit): Subscription {
        val engine = sync ?: return Subscription {}
        val job = scope.launch { engine.state.collect { onChange(it) } }
        return Subscription { job.cancel() }
    }

    fun eraseThisDevice() {
        sync?.forget()
        secrets.write("session", null)
        store.eraseEverything()
    }

}
