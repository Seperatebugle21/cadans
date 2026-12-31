package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.health.RecoveryBand
import app.cadans.home.Home
import app.cadans.home.HomeCard
import app.cadans.home.HomeLayout
import app.cadans.home.HomeSituation
import app.cadans.model.Meal
import app.cadans.nutrition.MealIdea
import app.cadans.onboarding.Onboarding
import app.cadans.social.Challenge
import app.cadans.social.Post
import app.cadans.social.SocialState
import app.cadans.store.Now
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.store.SystemNow
import app.cadans.sync.AutoBackup
import app.cadans.sync.Backup
import app.cadans.sync.Cloud
import app.cadans.sync.SyncEngine
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.PlanMaker
import app.cadans.training.TrainingPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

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
    val training = TrainingBook(store, shelves, catalog, profiles) { texts() }
    private val sharedFoods = SharedFoods(store, catalog::shared)
    val nutrition = NutritionBook(store, shelves, catalog, sharedFoods)
    val health = HealthBook(store, shelves, profiles)
    val patterns = PatternBook(store, shelves, training, nutrition, health, profiles)
    val coach = CoachBook(store, shelves, profiles, training, nutrition, health, patterns)
    val backup = Backup(store)
    val autoBackup = AutoBackup(store, backup, platform.secrets)
    val milestones = MilestoneBook(store, shelves, profiles, training, health)

    /** Null when this build has no cloud project configured. The app then works fully offline. */
    val cloud: Cloud? = platform.cloud?.let { Cloud(it, platform.httpEngine, platform.secrets, now::ms) }
    val sync: SyncEngine? = cloud?.let { SyncEngine(store, it, platform.secrets) }

    /** Null together with [cloud]. */
    val social: SocialBook? = cloud?.let { SocialBook(store, it, profiles, training, health) { texts() } }

    val reminders = ReminderBook(store, training, nutrition, health, profiles) { day -> social?.on(day).orEmpty() }

    /** Null together with [cloud]. The server decides who may use it. */
    val admin: AdminBook? = if (cloud != null && social != null) AdminBook(store, cloud, social) else null

    /** Null together with [cloud]. */
    val account: AccountBook? = if (cloud != null && sync != null && social != null) AccountBook(store, cloud, sync, social, profiles, platform) else null

    private var texts = Texts(platform.language(), now)
    private val language = platform::language

    /** The version that runs, and on what. */
    val app = platform.app
    val updates = UpdateBook(store, platform.httpEngine, app, platform.platformName) { texts() }
    val troubles = TroubleBook(store, app, social)

    init {
        // For who opens the app for the first time everything is new.
        if (profiles.profile() == null) updates.seen()
    }

    val trash = TrashBook(store, shelves) { texts() }
    val products = ProductBook(store, shelves, nutrition, catalog, sharedFoods, cloud, platform.httpEngine, platform::language)
    val sessions = SessionBook(store, profiles, training, health) { texts() }
    val recipeLinks = RecipeLinks(catalog, platform.httpEngine, platform::language)
    val menus = MenuBook(store, profiles, nutrition, products)
    val talk = CoachTalk(store, profiles, training, nutrition, health, products, patterns, menus, ::dayPlan) { texts() }
    val reports = ReportBook(store, training, nutrition, health, profiles, milestones, { day -> social?.on(day).orEmpty() }) { texts() }

    /** Trainings that somebody fills in afterwards. */
    val logs = LogBook(store, shelves, profiles, training) { texts() }
    val muscles = MuscleBook(store, training, health, profiles, talk::call) { texts() }
    val progress = ProgressBook(store, shelves, profiles, training, milestones) { texts() }

    /** The texts for the current language. */
    fun texts(): Texts = language().let { if (Texts(it, store.now).language != texts.language) texts = Texts(it, store.now); texts }

    fun onboarding(): Onboarding = Onboarding(store.now.today())

    /** The plan offered after the introduction, only to people who want to do strength training. */
    fun starterPlan(): TrainingPlan? {
        val profile = profiles.profile() ?: return null
        if (!Onboarding.lifts(profile.goals.map { it.type }, profile.activities)) return null
        return texts().let { t -> training.proposePlan(t[T.PlanTitle], t::planDay) }
    }

    /** Minutes of training and other movement for each day of the current week, Monday first. What a watch recorded as well counts once. */
    @Throws(Exception::class)
    fun weekRhythm(): List<DayValue> {
        val today = store.now.today()
        val monday = today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)
        val days = (0..6).map { monday.plus(it, DateTimeUnit.DAY) }
        val moved = reports.movedMinutes(days.first(), days.last())
        return days.map { day -> DayValue(day, moved[day] ?: 0.0) }
    }

    /** Everything of [day]: the training, the challenges and the goals. */
    @Throws(Exception::class)
    fun dayPlan(day: LocalDate): DayPlan {
        val done = training.history().filter { store.now.dayOf(it.startedAtMs) == day }
        val trainings = training.planned(day, day).map { planned -> DayTraining(planned, PlanMaker.minutes(planned.routine.exercises), done.firstOrNull { it.routineId == planned.routine.id }) }
        return DayPlan(
            day, trainings, social?.on(day).orEmpty(), done.filter { workout -> trainings.none { it.workout?.id == workout.id } }.sortedBy { it.startedAtMs },
            health.activities(day, day).let { all -> copies(store.now, done, all).let { known -> all.filter { it !in known } } },
            training.extras.between(day, day), profiles.target(), health.sleepGoalMinutes(),
        )
    }

    /** A challenge that runs today and asks for this exercise. What is filled in there stands in the training of that day too, so nobody has to do it twice. */
    @Throws(Exception::class)
    fun challengeWith(exerciseId: String): Challenge? =
        social?.on(store.now.today()).orEmpty().map { it.challenge }.firstOrNull { it.measure.counted && it.what?.let(training::meant)?.id == exerciseId }

    /** Meals that fit what is left of [day]. */
    @Throws(Exception::class)
    fun mealIdeas(day: LocalDate, meal: Meal): List<MealIdea> = nutrition.ideas(day, meal, profiles.target())

    @Throws(Exception::class)
    fun homeCards(workoutActive: Boolean, coachHasNews: Boolean): List<HomeCard> {
        val profile = profiles.profile() ?: return emptyList()
        return Home.cards(profile, profiles.homeLayout(), situation(workoutActive, coachHasNews))
    }

    private fun situation(workoutActive: Boolean, coachHasNews: Boolean): HomeSituation {
        val today = store.now.today()
        return HomeSituation(
            workoutActive = workoutActive,
            checkedIn = health.checkIn(today) != null,
            recoveryLow = health.recovery(today)?.band == RecoveryBand.Low,
            hasSleepData = health.sleepSummary() != null,
            coachHasNews = coachHasNews,
            hasFriends = social != null,
            friendsAsk = social?.asks(),
            hasMilestones = milestones.any(),
        )
    }

    /** Every card in the order of the arrange screen, also the hidden ones. */
    @Throws(Exception::class)
    fun homeArrangement(): HomeLayout {
        val layout = profiles.homeLayout()
        val order = if (layout.order.isEmpty()) homeCards(workoutActive = false, coachHasNews = false) + layout.hidden else layout.order + HomeCard.entries.filter { it !in layout.order && situation(workoutActive = false, coachHasNews = false).offers(it) }
        return HomeLayout(order, layout.hidden)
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

    fun observeSocial(onChange: (SocialState?) -> Unit): Subscription {
        val book = social ?: return Subscription {}
        val job = scope.launch { book.state.collect { onChange(it) } }
        return Subscription { job.cancel() }
    }

    fun observeFeed(feed: Feed, onChange: (List<Post>) -> Unit): Subscription {
        val job = scope.launch { feed.posts.collect { onChange(it) } }
        return Subscription { job.cancel() }
    }

    fun eraseThisDevice() {
        autoBackup.turnOff()
        sync?.forget()
        social?.forget()
        secrets.write("session", null)
        store.eraseEverything()
    }
}
