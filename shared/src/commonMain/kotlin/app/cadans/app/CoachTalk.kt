package app.cadans.app

import app.cadans.coach.Coach
import app.cadans.coach.Diet
import app.cadans.coach.Plates
import app.cadans.coach.Questions
import app.cadans.coach.Topic
import app.cadans.coach.Understood
import app.cadans.coach.WeekMenu
import app.cadans.health.ActivityReport
import app.cadans.health.Confidence
import app.cadans.health.NightReport
import app.cadans.health.Rating
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryEstimate
import app.cadans.home.HomeCard
import app.cadans.model.CoachPermission
import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.model.Routine
import app.cadans.nutrition.MealIdea
import app.cadans.product.Product
import app.cadans.product.ProductAsk
import app.cadans.product.ProductQuestions
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.PlannedState
import app.cadans.training.PlannedTraining
import app.cadans.training.ProgressStep
import app.cadans.training.VolumeGuide
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.abs
import kotlin.math.roundToInt

/** What today asks for. */
enum class DayCall { Busy, Done, Go, Lighter, Free, Easy, Rest, Skipped, Setup }

/** The call for today with why. [routine] is what can be started or skipped now, or was skipped. */
data class DayAdvice(val call: DayCall, val title: String, val body: String, val reasons: List<String>, val routine: Routine?)

/** One part of the full analysis. The card tells which colour it has and what it opens. */
data class CoachPart(val card: HomeCard, val title: String, val value: String, val lines: List<String>)

/** What the coach thinks of one night or one activity: a verdict to see at a glance, and a few lines about why. */
data class CoachNote(val rating: Rating, val title: String, val lines: List<String>)

/** Where an answer can lead. */
enum class CoachStep { Start, Continue, Food, Targets, Recovery, Sleep, CheckIn, Training, Weight, Links, Permissions }

/**
 * [topic] is null when the coach did not understand the question or knows nothing about it. [modelled] is true for a
 * text that a language model on the phone wrote.
 */
data class CoachAnswer(
    val question: String,
    val topic: Topic?,
    val lines: List<String>,
    val ideas: List<MealIdea> = emptyList(),
    val meal: Meal = Meal.Snack,
    val exercises: List<Exercise> = emptyList(),
    val step: CoachStep? = null,
    val next: List<Topic> = emptyList(),
    val modelled: Boolean = false,
    /** The scanned product that this is about, with what else can be asked about it. */
    val product: Product? = null,
    val asks: List<ProductAsk> = emptyList(),
    /** The day that [ideas] are for, or null for today. */
    val day: LocalDate? = null,
    val menu: WeekMenu? = null,
)

/**
 * Puts the numbers of today into sentences and answers questions. All of it comes from fixed rules and fixed texts.
 * Nothing that somebody asks is stored, and an area without permission is not read.
 */
class CoachTalk internal constructor(
    private val store: RecordStore,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val products: ProductBook,
    private val patterns: PatternBook,
    private val menus: MenuBook,
    private val plan: (LocalDate) -> DayPlan,
    private val texts: () -> Texts,
) {
    val product = ProductTalk(store, profiles, nutrition, products, texts)

    private val now get() = store.now
    private val t get() = texts()

    private fun may(permission: CoachPermission) = profiles.allows(permission)

    val isMinor: Boolean get() = profiles.profile()?.ageBandOn(now.today())?.isMinor ?: true

    // Today

    private fun recovery(): RecoveryEstimate? = if (may(CoachPermission.Recovery)) health.recovery(now.today()) else null

    private fun loadRatio(): Double? = if (may(CoachPermission.Training)) health.load(now.today(), 1).lastOrNull()?.ratio else null

    private fun lastNight(): Int? = if (may(CoachPermission.Sleep)) health.night(now.today())?.asleepMinutes else null

    /** Null without permission to look at training. */
    @Throws(Exception::class)
    fun day(): DayAdvice? = if (may(CoachPermission.Training)) call() else null

    /** The same for the page about the muscles, which is about training alone. The rest only counts with permission. */
    internal fun call(): DayAdvice {
        val today = now.today()
        training.activeWorkout()?.let { return DayAdvice(DayCall.Busy, t[T.Day_Busy], t.with(T.Day_Busy_Body, it.name), emptyList(), null) }
        val planned = training.plannedToday()
        val open = planned.firstOrNull { it.state == PlannedState.Open }
        if (open != null) {
            return if (tired()) {
                DayAdvice(DayCall.Lighter, t.with(T.Day_Lighter, open.routine.name), t[T.Day_Lighter_Body], reasons(), open.routine)
            } else {
                DayAdvice(DayCall.Go, t.with(T.Day_Go, open.routine.name), t[T.Day_Go_Body], reasons(), open.routine)
            }
        }
        if (today in training.trainedDays(today, today)) return DayAdvice(DayCall.Done, t[T.Day_Done], t[T.Day_Done_Body], listOfNotNull(nextLine()), null)
        planned.firstOrNull { it.state == PlannedState.Skipped }?.let {
            return DayAdvice(DayCall.Skipped, t[T.Day_Skipped], t[T.Day_Skipped_Body], listOfNotNull(nextLine()), it.routine)
        }
        if (training.hasSchedule()) {
            val missed = training.catchUp()?.takeIf { it.day != null }?.let { "${t.missed(it)}. ${t.fits(it)}" }
            return DayAdvice(DayCall.Rest, t[T.Day_Rest], nextLine() ?: "", listOfNotNull(missed) + reasons(), null)
        }
        val next = training.nextRoutine() ?: return DayAdvice(DayCall.Setup, t[T.Day_Setup], t[T.Day_Setup_Body], reasons(), null)
        val often = trainedOften()
        if (tired() || often != null) return DayAdvice(DayCall.Easy, t[T.Day_Easy], t[T.Day_Easy_Body], listOfNotNull(often?.let { t.with(T.Why_Often, it) }) + reasons(), null)
        return DayAdvice(DayCall.Free, t[T.Day_GoodOne], t.with(T.Day_Free_Body, next.name), reasons(), next)
    }

    private fun nextLine(): String? = training.nextPlanned()?.let(t::next)

    private fun tired(): Boolean =
        recovery()?.let { it.band == RecoveryBand.Low && it.confidence != Confidence.Low } == true ||
            (loadRatio() ?: 0.0) > Coach.SPIKE_RATIO || (lastNight() ?: Int.MAX_VALUE) < SHORT_NIGHT

    /** On how many of the last seven days somebody trained, if yesterday was one of them and it is as often as they plan for a week. */
    private fun trainedOften(): Int? {
        val today = now.today()
        val days = training.trainedDays(Days.shift(today, -6), today)
        return days.size.takeIf { Days.shift(today, -1) in days && it >= (profiles.profile()?.trainingDaysPerWeek ?: 3) }
    }

    private fun reasons(): List<String> {
        val estimate = recovery()
        val night = lastNight()
        return listOfNotNull(
            estimate?.let {
                t.with(when (it.band) { RecoveryBand.Low -> T.Why_RecoveryLow; RecoveryBand.Moderate -> T.Why_RecoveryNormal; RecoveryBand.High -> T.Why_RecoveryGood }, it.score)
            } ?: t[T.Why_NoRecovery].takeIf { may(CoachPermission.Recovery) },
            night?.takeIf { it < health.sleepGoalMinutes() - 90 }?.let { t.with(T.Why_SleepShort, t.duration(it)) },
            loadRatio()?.takeIf { it > Coach.SPIKE_RATIO }?.let { t.with(T.Why_LoadHigh, t.percent(it * 100)) },
            training.history().firstOrNull()?.let { t.with(T.Why_LastWorkout, "${it.name}, ${t.inLine(now.dayOf(it.startedAtMs))}") },
        )
    }

    // The full analysis

    @Throws(Exception::class)
    fun analysis(): List<CoachPart> = listOfNotNull(
        if (may(CoachPermission.Training)) trainingPart() else null,
        if (may(CoachPermission.Nutrition)) foodPart() else null,
        if (may(CoachPermission.Recovery)) recoveryPart() else null,
        if (may(CoachPermission.Sleep)) sleepPart() else null,
        if (may(CoachPermission.Training)) stepsPart() else null,
        if (may(CoachPermission.Health)) weightPart() else null,
    )

    private fun part(card: HomeCard, value: String, lines: List<String>) = CoachPart(card, if (card == HomeCard.Training) t[T.TabTraining] else t.of(card), value, lines)

    private fun trainingPart(): CoachPart {
        val goal = profiles.profile()?.trainingDaysPerWeek ?: 3
        val ratio = loadRatio()
        val load = when {
            ratio == null -> t[T.Part_LoadNew]
            ratio < 0.8 -> t.with(T.Part_LoadLow, t.percent(ratio * 100))
            ratio > Coach.SPIKE_RATIO -> t.with(T.Part_LoadHigh, t.percent(ratio * 100))
            else -> t.with(T.Part_LoadNormal, t.percent(ratio * 100))
        }
        return part(HomeCard.Training, t.with(T.Part_Workouts, training.weeks(1).single().workouts, goal), listOfNotNull(load, behind()?.let { (muscle, sets) -> t.with(T.Part_Behind, t.within(t.of(muscle)), t.number(sets, 1), range().first) }))
    }

    private fun behind(): Pair<Muscle, Double>? = training.musclesBehind().minByOrNull { it.second }

    private fun range(): IntRange = VolumeGuide.range(profiles.profile()?.experience ?: Experience.Beginner)

    private fun grams(value: Double) = "${t.number(value)} g"

    private fun foodPart(): CoachPart {
        val today = now.today()
        val target = profiles.target()
        val left = nutrition.left(today, target)
        val week = nutrition.lastWeek()
        val value = when {
            left == null -> grams(nutrition.summary(today)[Nutrient.Protein]) + " " + t.within(t.of(Nutrient.Protein))
            left >= 0 -> t.with(T.Part_FoodLeft, t.kcal(left))
            else -> t.with(T.Part_FoodOver, t.kcal(-left))
        }
        return part(
            HomeCard.Nutrition, value,
            listOfNotNull(
                if (week == null) t[T.Part_NoFood] else if (target.energyKcal == null) null else t.with(T.Part_FoodWeek, week.loggedDays, t.kcal(week.energy)),
                week?.let { w -> target.proteinG?.let { t.with(T.Part_ProteinWeek, grams(w.protein), grams(it.toDouble())) } },
                t.with(T.Part_WaterToday, nutrition.water(today), target.waterMl),
            ),
        )
    }

    private fun recoveryPart(): CoachPart {
        val estimate = recovery() ?: return part(HomeCard.Recovery, "–", listOf(t[T.Part_NoRecovery]))
        return part(HomeCard.Recovery, "${estimate.score} / 100", listOf(t.of(estimate.band)) + pulls(estimate))
    }

    /** The two things that count most, one down and one up. A part around normal says nothing. */
    private fun pulls(estimate: RecoveryEstimate): List<String> {
        val low = estimate.parts.filter { it.score < 45 }.minByOrNull { (it.score - 50) * it.share }
        val high = estimate.parts.filter { it.score > 55 }.maxByOrNull { (it.score - 50) * it.share }
        return listOfNotNull(
            low?.let { t.with(T.Part_PullsDown, t.of(it.factor), t.value(it)) },
            high?.let { t.with(T.Part_LiftsUp, t.of(it.factor), t.value(it)) },
        )
    }

    private fun sleepPart(): CoachPart {
        val week = health.sleepSummary() ?: return part(HomeCard.Sleep, "–", listOf(t[T.Part_NoSleep]))
        val goal = health.sleepGoalMinutes()
        // Seven hours is enough for an adult, so an hour under the goal is not short yet.
        val enough = week.averageMinutes >= goal - 60
        return part(
            HomeCard.Sleep, t.duration(lastNight() ?: week.averageMinutes),
            listOfNotNull(
                if (enough) t.with(T.Part_SleepGood, t.duration(week.averageMinutes), week.nights) else t.with(T.Part_SleepShort, t.duration(week.averageMinutes), t.duration(goal)),
                week.bedtimeSpreadMinutes?.takeIf { it > 60 }?.let { t.with(T.Part_SleepVaries, t.duration(it)) },
            ),
        )
    }

    private fun stepsPart(): CoachPart {
        val today = now.today()
        // Today is still going on.
        val week = health.daily(Metric.Steps, Days.shift(today, -7), Days.shift(today, -1)).map { it.value }
        val before = health.daily(Metric.Steps, Days.shift(today, -35), Days.shift(today, -8)).map { it.value }
        val current = health.daily(Metric.Steps, today, today).singleOrNull()?.value
        fun steps(value: Double) = "${t.metric(Metric.Steps, value)} ${t.within(t.of(Metric.Steps))}"
        if (week.isEmpty()) return part(HomeCard.Activity, current?.let(::steps) ?: "–", listOf(t[T.Part_NoSteps]).filter { current == null })
        val average = week.average()
        val line = when {
            before.size < 7 -> null
            average > before.average() * 1.1 -> t.with(T.Part_StepsMore, average.roundToInt(), before.average().roundToInt())
            average < before.average() * 0.9 -> t.with(T.Part_StepsLess, average.roundToInt(), before.average().roundToInt())
            else -> t.with(T.Part_StepsSame, average.roundToInt())
        }
        return part(HomeCard.Activity, steps(current ?: average), listOf(line ?: t.with(T.Part_StepsSame, average.roundToInt())))
    }

    private fun weightPart(): CoachPart {
        val latest = health.latest(Metric.Weight) ?: return part(HomeCard.Weight, "–", listOf(t[T.Part_NoWeight]))
        return part(HomeCard.Weight, t.metric(Metric.Weight, latest.value), listOf(weightTrend()))
    }

    private fun weightTrend(): String {
        val change = health.weightChangePerWeek() ?: return t[T.Part_WeightFew]
        return if (abs(change) < 0.1) t[T.Part_WeightFlat] else t.with(T.Part_WeightTrend, (if (change > 0) "+" else "") + t.kg(change))
    }

    /** Everything above as plain lines, for a language model that runs on the phone itself. */
    fun facts(): String = buildString {
        day()?.let { append("- ${it.title}. ${it.body} ${it.reasons.joinToString(" ")}\n") }
        for (part in analysis()) append("- ${part.title}: ${part.value}. ${part.lines.joinToString(" ")}\n")
    }

    // One night and one activity

    /** Null without permission to look at sleep. */
    @Throws(Exception::class)
    fun night(report: NightReport): CoachNote? {
        if (!may(CoachPermission.Sleep)) return null
        val note = health.nightNote(report)
        return CoachNote(note.rating, t.title(note), note.lines.map(t::about))
    }

    /** Null without permission to look at training. */
    @Throws(Exception::class)
    fun activity(report: ActivityReport): CoachNote? {
        if (!may(CoachPermission.Training)) return null
        val note = health.activityNote(report)
        return CoachNote(note.rating, t.title(note), (note.good + note.better).map { t.about(it, report) })
    }

    /** The last night in one line, for whoever asks how it was. */
    private fun ownNight(): String? = health.nightReport(now.today())?.let(::night)?.let { "${it.title}. ${it.lines.joinToString(" ")}" }

    // Aloud

    /** The answer on [topic] for somebody who listens, such as through Siri. */
    fun say(topic: Topic): String = spoken(ask(topic))

    fun say(typed: String): String = spoken(ask(typed))

    /** What of [answer] can be listened to: the part about this person without the explanation, and not too long. */
    fun spoken(answer: CoachAnswer): String {
        val topic = answer.topic ?: return t[T.Aloud_Unknown]
        val general = setOfNotNull(T.entries.firstOrNull { it.name == "Say_${topic.name}" }?.let { t[it] }, t[T.Say_Goals_Tip])
        val names = answer.ideas.map { it.name } + answer.exercises.take(5).map { it.name }
        val lines = answer.lines.filterNot { it in general }.ifEmpty { answer.lines } + names.joinToString()
        val text = lines.filter { it.isNotBlank() }.joinToString(" ") { line ->
            val whole = line.split('\n').map { it.removePrefix("• ").trim() }.reduce { a, b -> if (a.last() in ENDS) "$a $b" else "$a, $b" }
            if (whole.last() in ENDS) whole else "$whole."
        }
        // What is about safety is always said to the end.
        if (topic.fixed || (text.length <= ALOUD && answer.menu == null)) return text
        var said = ""
        for (sentence in text.split(SENTENCES)) if (said.length + sentence.length < ALOUD) said += "$sentence " else break
        return said + t[T.Aloud_More]
    }

    // Questions

    /** The conversation since the app started, the newest first. It is gone when the app stops. */
    var answers: List<CoachAnswer> = emptyList()
        private set

    fun keep(answer: CoachAnswer) {
        answers = (listOf(answer) + answers).take(20)
    }

    /** Remembers what somebody changed in the menu of an answer, for when they come back to it. */
    fun keep(answer: CoachAnswer, menu: WeekMenu) {
        answers = answers.map { if (it === answer || (it.menu != null && it.question == answer.question && it.lines == answer.lines)) it.copy(menu = menu) else it }
    }

    fun clear() {
        answers = emptyList()
    }

    /** What makes sense to ask now, the most useful first. */
    @Throws(Exception::class)
    fun suggestions(): List<Topic> {
        val food = may(CoachPermission.Nutrition)
        val target = profiles.target()
        val sum = if (food) nutrition.summary(now.today()) else null
        val call = day()?.call
        val news = listOfNotNull(
            Topic.Today,
            Topic.TrainNow.takeIf { call == DayCall.Lighter || call == DayCall.Go || call == DayCall.Free },
            Topic.Eat,
            Topic.Menu,
            Topic.Protein.takeIf { sum != null && (target.proteinG ?: 0) - sum[Nutrient.Protein] > 15 },
            Topic.Goals.takeIf { food },
            Topic.Recovery.takeIf { recovery() != null },
            Topic.Stalled.takeIf { may(CoachPermission.Training) && training.progressForCoach().any { it.weeksFlat >= Coach.STALL_WEEKS } },
            Topic.Sleep.takeIf { may(CoachPermission.Sleep) && (health.sleepSummary()?.averageMinutes ?: Int.MAX_VALUE) < health.sleepGoalMinutes() - 60 },
            Topic.Reps.takeIf { training.history().size < 5 },
        )
        val always = listOf(Topic.WhatTrain, Topic.Week, Topic.RestBetween, Topic.BuildMuscle, Topic.Soreness, Topic.Motivation)
        return (news + always).distinct().take(SUGGESTIONS)
    }

    fun ask(topic: Topic): CoachAnswer = answer(topic, Understood(listOf(topic), "", null, Diet.Everything, null), t.of(topic)) ?: unknown(t.of(topic))

    fun ask(typed: String): CoachAnswer {
        val question = typed.trim().take(300)
        val meant = Questions.understand(question)
        aboutLast(question, meant)?.let { return it }
        // Something that needs a name, such as a food, passes the question on when that name is missing.
        // "A breakfast with a lot of protein" asks for a meal, not for an explanation about protein.
        // And so does "what can I eat for dinner with chicken", which is not about chicken by itself.
        val open = Questions.plain(question).substringBefore(' ') in WHAT
        val asksMeal = meant.topics.firstOrNull().let { it == Topic.Protein || it == Topic.Fiber || (it == Topic.Food && open) }
        val topics = if (meant.meal != null && Topic.Eat in meant.topics && asksMeal) listOf(Topic.Eat) + meant.topics else meant.topics
        return topics.firstNotNullOfOrNull { answer(it, meant, question, strict = it != topics.last()) }
            ?: meant.muscle?.let { exercises(meant, question) } ?: nameOnly(meant, question) ?: unknown(question)
    }

    /** "Can I eat this" is about the product that was scanned last. Anything about health and safety still comes first. */
    private fun aboutLast(question: String, meant: Understood): CoachAnswer? {
        val last = products.last() ?: return null
        val named = Questions.plain(last.food.name).split(' ').first().let { it.length > 3 && " $it " in " ${Questions.plain(question)} " }
        if (!named && !ProductQuestions.points(question)) return null
        if (meant.topics.any { it.fixed || it !in OF_PRODUCTS }) return null
        return product.ask(question, last).takeIf { it.topic != null }
    }

    /** Somebody who types only "banana" or "deadlift" wants to know about that. */
    private fun nameOnly(meant: Understood, question: String): CoachAnswer? {
        if (meant.rest.isEmpty() || meant.rest.count { it == ' ' } > 2) return null
        return exercise(meant.rest)?.takeIf { Questions.plain(it.name).split(' ').containsAll(meant.rest.split(' ')) }?.let { technique(it, question) }
            ?: if (may(CoachPermission.Nutrition)) food(meant.rest)?.let { aboutFood(it, question) } else null
    }

    private fun unknown(question: String) = CoachAnswer(question, null, listOf(t[T.Say_Unknown]), next = suggestions().take(3))

    private fun answer(topic: Topic, meant: Understood, question: String, strict: Boolean = false): CoachAnswer? {
        fun say(vararg lines: String?, step: CoachStep? = null, next: List<Topic> = emptyList()) = CoachAnswer(question, topic, lines.filterNotNull(), step = step, next = next)
        // The general part of an answer is always there. The part with somebody's own numbers needs permission.
        val closed = topic.needs?.takeIf { !may(it) }
        val no = closed?.let { t.with(T.Say_NoAccess, t.of(it)) }
        val grow = t[T.Say_Growing].takeIf { isMinor }
        return when (topic) {
            Topic.Emergency -> say(t[T.Say_Emergency])
            Topic.Distress -> say(t[T.Say_Distress])
            Topic.Pregnancy -> say(t[T.Say_Pregnancy])
            Topic.Medical -> say(t[T.Say_Medical])
            Topic.Sick -> say(t[T.Say_Sick], next = listOf(Topic.Recovery, Topic.RestDays))
            Topic.Soreness -> say(t[T.Say_Soreness], next = listOf(Topic.RestDays, Topic.WarmUp))
            Topic.Injury -> say(t[T.Say_Injury], next = listOf(Topic.Soreness, Topic.WarmUp))
            Topic.Dizzy -> say(t[T.Say_Dizzy], next = listOf(Topic.Water, Topic.EatAround))
            Topic.LowGoal -> if (grow != null) say(grow) else say(t[T.Say_LowGoal], no ?: ownLow(), step = if (no == null) CoachStep.Targets else CoachStep.Permissions, next = listOf(Topic.LoseFat, Topic.CalorieGoal))
            Topic.Overeaten -> say(t[T.Say_Overeaten], next = listOf(Topic.Week, Topic.Eat))
            Topic.Supplements -> say(t[T.Say_Supplements], next = listOf(Topic.Protein, Topic.Caffeine))
            Topic.Caffeine -> say(t[T.Say_Caffeine], next = listOf(Topic.Sleep, Topic.Supplements))
            Topic.Alcohol -> say(t[T.Say_Alcohol], next = listOf(Topic.Sleep, Topic.Recovery))
            Topic.EatAround -> say(t[T.Say_EatAround], next = listOf(Topic.Eat, Topic.Protein))
            Topic.LateEating -> say(t[T.Say_LateEating], next = listOf(Topic.Eat, Topic.Sleep))
            Topic.LateTraining -> say(t[T.Say_LateTraining], next = listOf(Topic.TrainNow, Topic.Sleep))
            Topic.Heat -> say(t[T.Say_Heat], next = listOf(Topic.Water, Topic.TrainNow))
            Topic.Period -> say(t[T.Say_Period], next = listOf(Topic.TrainNow, Topic.Recovery))
            Topic.Food -> when {
                no != null -> say(no, step = CoachStep.Permissions)
                Questions.isKind(meant.rest) -> say(t[T.Say_Food_Kinds], t[T.Say_Food_Healthy], next = listOf(Topic.Eat, Topic.Macros))
                else -> food(meant.rest)?.let { aboutFood(it, question) } ?: if (strict) null else say(t[T.Say_Food_Ask], next = listOf(Topic.Eat))
            }
            Topic.Protein -> if (no != null) say(t[T.Say_Protein], no, step = CoachStep.Permissions) else protein(meant, question)
            Topic.Fiber -> say(no ?: ownFiber(), t[T.Say_Fiber], step = CoachStep.Permissions.takeIf { no != null }, next = listOf(Topic.Eat, Topic.Water))
            Topic.Water -> say(no ?: ownWater(), t[T.Say_Water], step = if (no == null) CoachStep.Food else CoachStep.Permissions, next = listOf(Topic.Goals))
            Topic.Macros -> say(t[T.Say_Macros], next = listOf(Topic.Eat, Topic.CalorieGoal))
            Topic.CalorieGoal -> if (grow != null) say(grow) else say(no ?: ownGoal(), t[T.Say_CalorieGoal], step = if (no == null) CoachStep.Targets else CoachStep.Permissions, next = listOf(Topic.LowGoal, Topic.LoseFat))
            Topic.Eat -> if (no != null) say(no, step = CoachStep.Permissions) else eat(meant, question)
            Topic.Menu -> if (no != null) say(no, step = CoachStep.Permissions) else menu(meant, question)
            Topic.Goals -> goals(question)
            Topic.Technique -> exercise(meant.rest)?.let { technique(it, question) } ?: if (strict) null else say(t[T.Say_Technique_Ask])
            Topic.Exercises -> exercises(meant, question) ?: if (strict) null else say(t[T.Say_Exercises_Ask], next = listOf(Topic.WhatTrain))
            Topic.RestDays -> say(no ?: ownRest(), t[T.Say_RestDays], step = CoachStep.Permissions.takeIf { no != null }, next = listOf(Topic.TrainNow, Topic.Soreness))
            Topic.RestBetween -> say(t[T.Say_RestBetween], next = listOf(Topic.Reps, Topic.WarmUp))
            Topic.Reps -> say(t[T.Say_Reps], t.with(T.Say_Reps_Week, range().first, range().last), next = listOf(Topic.RestBetween, Topic.BuildMuscle))
            Topic.HowHeavy -> say(t[T.Say_HowHeavy], next = listOf(Topic.Reps, Topic.RestBetween))
            Topic.WarmUp -> say(t[T.Say_WarmUp], next = listOf(Topic.RestBetween, Topic.Soreness))
            Topic.Cardio -> say(t[T.Say_Cardio], next = listOf(Topic.RestDays, Topic.Steps))
            Topic.Stalled -> say(no ?: ownStalled(), t[T.Say_Stalled], step = if (no == null) CoachStep.Training else CoachStep.Permissions, next = listOf(Topic.Sleep, Topic.Protein))
            Topic.LoseFat -> if (grow != null) say(grow) else say(t[T.Say_LoseFat], next = listOf(Topic.LowGoal, Topic.CalorieGoal, Topic.Eat))
            Topic.BuildMuscle -> say(t[T.Say_BuildMuscle], next = listOf(Topic.Protein, Topic.RestDays, Topic.Reps))
            Topic.ShortTime -> say(t[T.Say_ShortTime], step = start(), next = listOf(Topic.WhatTrain))
            Topic.Motivation -> say(t[T.Say_Motivation], step = start(), next = listOf(Topic.ShortTime, Topic.TrainNow))
            Topic.Today -> today(question)
            Topic.WhatTrain -> if (no != null) say(no, step = CoachStep.Permissions) else say(*whatTrain().toTypedArray(), step = start() ?: CoachStep.Training, next = listOf(Topic.TrainNow, Topic.RestDays))
            Topic.TrainNow -> if (no != null) say(t[T.Say_TrainNow], no, step = CoachStep.Permissions) else trainNow(question)
            Topic.Recovery -> say(*(no?.let(::listOf) ?: ownRecovery()).toTypedArray(), t[T.Say_Recovery], step = if (no != null) CoachStep.Permissions else if (recovery() == null) CoachStep.CheckIn else CoachStep.Recovery, next = listOf(Topic.TrainNow, Topic.Sleep))
            Topic.Sleep -> say(*(no?.let(::listOf) ?: (listOfNotNull(ownNight()) + sleepPart().lines)).toTypedArray(), t[T.Say_Sleep], step = if (no != null) CoachStep.Permissions else CoachStep.Sleep, next = listOf(Topic.LateTraining, Topic.Caffeine))
            Topic.Weight -> say(no ?: weightPart().let { if (it.value == "–") it.lines.first() else "${it.value}. ${it.lines.first()}" }, t[T.Say_Weight], step = if (no != null) CoachStep.Permissions else CoachStep.Weight, next = if (isMinor) emptyList() else listOf(Topic.LoseFat, Topic.BuildMuscle))
            Topic.Steps -> say(no ?: stepsPart().lines.firstOrNull(), t[T.Say_Steps], step = CoachStep.Permissions.takeIf { no != null }, next = listOf(Topic.Cardio))
            Topic.Together -> together(question)
            Topic.Week -> week(question)
            Topic.Challenges -> challenges(question)
            Topic.About -> say(t[T.Say_About], next = suggestions().take(4))
        }
    }

    // Food

    private fun ownLow(): String? = t.whyNotLower(profiles.suggestedTarget(), profiles.lowestAdvised()).getOrNull(1)

    private fun ownGoal(): String? {
        val proposal = profiles.suggestedTarget() ?: return null
        return t.with(T.Say_CalorieGoal_Own, t.kcal((proposal.restingKcal ?: return null).toDouble()), t.kcal((proposal.maintenanceKcal ?: return null).toDouble()), t.kcal((profiles.target().energyKcal ?: return null).toDouble()))
    }

    private fun ownFiber(): String? = nutrition.lastWeek()?.fiber?.let { average -> profiles.target().fiberG?.let { t.with(T.Say_Fiber_Own, average.roundToInt(), it) } }

    private fun ownWater(): String = t.with(T.Part_WaterToday, nutrition.water(now.today()), profiles.target().waterMl)

    private fun eat(meant: Understood, question: String): CoachAnswer {
        val today = now.today()
        val target = profiles.target()
        val logged = nutrition.logs(today).map { it.meal }.toSet()
        val meal = meant.meal ?: nutrition.mealNow().let { if (it in logged) Meal.Snack else it }
        val left = nutrition.left(today, target)
        val room = nutrition.room(today, meal, target)
        val wishes = products.wishes()
        val diet = maxOf(meant.diet, wishes.diet)
        val wished = Plates.all.filter { meal in it.meals && Plates.suits(it, diet, wishes.avoids) }
        // Whoever names a food gets the meals with that food, if there are any.
        val words = meant.rest.split(' ').filter { it.length > 2 }
        val named = wished.filter { plate -> plate.parts.any { (code, _) -> nutrition.common(code)?.let { food -> words.any { it in Questions.plain(food.name) } } == true } }
        val simple = Plates.pick(named.ifEmpty { wished }, room, today.toEpochDays().toInt(), nutrition::common)
        // Own meals come first, but a wish such as "without meat" or "with chicken" can only be checked on the simple ones.
        val own = if (diet == Diet.Everything && wishes.avoids.isEmpty() && named.isEmpty()) nutrition.ideas(today, meal, target).filter { meal == Meal.Snack || it.items.size > 1 || it.items.any { item -> item.food.source == FoodSource.Recipe } }.take(2) else emptyList()
        val care = if (wishes.avoids.isEmpty()) t[T.Say_Eat_Allergy] else t.with(T.Say_Eat_Avoid, t.allergens(wishes.avoids))
        val lines = when {
            left != null && room == null -> listOf(t[T.Say_Eat_Used])
            room == null -> listOf(t[T.Say_Eat_Normal], care)
            else -> listOf(leftToEat(left ?: 0.0, target), care, t[T.Say_Eat_Fits])
        }
        val ideas = if (left != null && room == null) emptyList() else (own + simple).take(IDEAS)
        return CoachAnswer(question, Topic.Eat, lines, ideas, meal, step = CoachStep.Food, next = listOf(Topic.Protein, Topic.Goals, Topic.EatAround))
    }

    private fun menu(meant: Understood, question: String): CoachAnswer {
        val menu = menus.make(meant.diet)
        val avoids = products.wishes().avoids
        val energy = profiles.target().energyKcal
        val lines = if (menu.full) listOf(t[T.Say_Menu_Full]) else listOf(
            if (energy == null) t[T.Say_Menu_Normal] else t.with(T.Say_Menu, t.kcal(menu.days.map { it.energyKcal }.average()), menu.days.map { it.proteinG }.average().roundToInt()),
            if (avoids.isEmpty()) t[T.Say_Eat_Allergy] else t.with(T.Say_Eat_Avoid, t.allergens(avoids)),
        )
        return CoachAnswer(question, Topic.Menu, lines, menu = menu, next = listOf(Topic.Eat, Topic.Protein))
    }

    private fun protein(meant: Understood, question: String): CoachAnswer {
        val today = now.today()
        val goal = profiles.target().proteinG
        val had = nutrition.summary(today)[Nutrient.Protein]
        val next = listOf(Topic.Eat, Topic.EatAround, Topic.Supplements)
        if (goal == null) return CoachAnswer(question, Topic.Protein, listOf(t[T.Say_Protein]), next = next)
        val toGo = goal - had
        if (toGo < 1) return CoachAnswer(question, Topic.Protein, listOf(t.with(T.Say_Protein_Done, had.roundToInt(), goal), t[T.Say_Protein]), next = next)
        val wishes = products.wishes()
        val foods = Plates.protein.filter { Plates.suits(it, maxOf(meant.diet, wishes.diet), wishes.avoids) }
        val turn = today.toEpochDays().toInt()
        val ideas = List(minOf(IDEAS, foods.size)) { foods[(turn + it).mod(foods.size)] }.mapNotNull { Plates.idea(it, null, nutrition::common) }
        val meal = nutrition.mealNow()
        return CoachAnswer(question, Topic.Protein, listOf(t[T.Say_Protein], t.with(T.Say_Protein_Left, had.roundToInt(), goal, toGo.roundToInt())), ideas, meal, next = next)
    }

    private fun food(words: String): Food? {
        if (words.isEmpty() || words.count { it == ' ' } > 2) return null
        return nutrition.named(words, headFirst = t.language == "fr")
    }

    private fun aboutFood(food: Food, question: String): CoachAnswer {
        val grams = food.servingGrams ?: 100.0
        val energy = (food.per100g[Nutrient.Energy] ?: 0.0) * grams / 100
        val left = nutrition.left(now.today(), profiles.target())
        val fits = left?.let { if (energy <= it) t.with(T.Say_Food_Fits, t.kcal(it)) else if (it > 0) t.with(T.Say_Food_Over, t.kcal(it)) else t[T.Say_Eat_Used] }
        val line = t.with(T.Say_Food, listOfNotNull(food.name, food.brand).joinToString(", "), t.number(grams), t.kcal(energy), t.number((food.per100g[Nutrient.Protein] ?: 0.0) * grams / 100, 1))
        val idea = MealIdea("${food.name} ${t.number(grams)} g", listOf(app.cadans.model.Ingredient(food, grams)), energy, food.per100g[Nutrient.Protein]?.let { it * grams / 100 })
        return CoachAnswer(question, Topic.Food, listOfNotNull(line, fits, t[T.Say_Food_Healthy]), listOf(idea), nutrition.mealNow(), next = listOf(Topic.Eat, Topic.Macros))
    }

    private fun goals(question: String): CoachAnswer {
        val today = now.today()
        val target = profiles.target()
        val open = mutableListOf<String>()
        if (may(CoachPermission.Training)) training.plannedToday().filter { it.state == PlannedState.Open }.forEach { open += t.with(T.Say_Goals_Training, it.routine.name) }
        open += openChallenges()
        if (may(CoachPermission.Nutrition)) {
            nutrition.left(today, target)?.takeIf { it >= 80 }?.let { open += t.with(T.Say_Goals_Item, t.of(Nutrient.Energy), t.kcal(it)) }
            target.proteinG?.let { it - nutrition.summary(today)[Nutrient.Protein] }?.takeIf { it >= 1 }?.let { open += t.with(T.Say_Goals_Item, t.of(Nutrient.Protein), grams(it)) }
            (target.waterMl - nutrition.water(today)).takeIf { it > 0 }?.let { open += t.with(T.Say_Goals_Item, t[T.Card_Water], "${t.number(it.toDouble())} ml") }
        }
        val closed = open.isEmpty() && !may(CoachPermission.Training) && !may(CoachPermission.Nutrition)
        val lines = when {
            closed -> listOf(t.with(T.Say_NoAccess, t.of(CoachPermission.Nutrition)))
            open.isEmpty() -> listOfNotNull(soFar(), t[T.Say_Goals_Done])
            else -> listOfNotNull(soFar()) + listOf(t[T.Say_Goals_Open] + open.joinToString("") { "\n• $it" }) + if (may(CoachPermission.Nutrition)) listOf(t[T.Say_Goals_Tip]) else emptyList()
        }
        return CoachAnswer(question, Topic.Goals, lines, step = if (closed) CoachStep.Permissions else CoachStep.Food.takeIf { open.isNotEmpty() }, next = listOf(Topic.Eat, Topic.Protein, Topic.TrainNow))
    }

    /** The challenges that still ask something today, with how much. */
    private fun openChallenges(): List<String> = plan(now.today()).challenges.filter { it.state == PlannedState.Open }.map { day ->
        val left = day.goal?.minus(day.total)?.takeIf { it > 0 && !day.challenge.isHabit }
        if (left == null) t.title(day.challenge) else t.with(T.Say_Goals_Item, t.title(day.challenge), t.amount(day.challenge.measure, left))
    }

    private fun challenges(question: String): CoachAnswer {
        val open = openChallenges()
        val line = when {
            open.isNotEmpty() -> t.with(T.Say_Today_Challenges, open.joinToString(", "))
            plan(now.today()).challenges.isEmpty() -> t[T.Say_Challenges_None]
            else -> t[T.Say_Challenges_Done]
        }
        return CoachAnswer(question, Topic.Challenges, listOf(line), next = listOf(Topic.Today, Topic.Goals))
    }

    private fun soFar(): String? {
        if (!may(CoachPermission.Nutrition)) return null
        val sum = nutrition.summary(now.today())
        return if (sum.items == 0) null else t.with(T.Say_Goals_Had, t.kcal(sum[Nutrient.Energy]), sum[Nutrient.Protein].roundToInt())
    }

    // Training

    private fun start(): CoachStep? = when {
        !may(CoachPermission.Training) -> null
        training.activeWorkout() != null -> CoachStep.Continue
        training.nextRoutine() != null -> CoachStep.Start
        else -> null
    }

    private fun trainNow(question: String): CoachAnswer {
        val day = day() ?: return unknown(question)
        val step = when (day.call) {
            DayCall.Busy -> CoachStep.Continue
            DayCall.Go, DayCall.Lighter, DayCall.Free -> CoachStep.Start
            DayCall.Setup -> CoachStep.Training
            else -> if (may(CoachPermission.Recovery) && recovery() == null) CoachStep.CheckIn else null
        }
        return CoachAnswer(question, Topic.TrainNow, listOf("${day.title}. ${day.body}".trim(), day.reasons.joinToString("\n") { "• $it" }, t[T.Say_TrainNow]).filter { it.isNotEmpty() }, step = step, next = listOf(Topic.Recovery, Topic.WhatTrain, Topic.Motivation))
    }

    /** The whole day in a few lines: the training, the challenges, the food and how rested somebody is. */
    private fun today(question: String): CoachAnswer {
        val plan = plan(now.today())
        val day = day()
        val open = plan.trainings.filter { it.planned.state == PlannedState.Open }
        val train = day?.let {
            if (it.call == DayCall.Go || it.call == DayCall.Lighter) t.with(T.Say_Today_Training, open.joinToString(" + ") { one -> one.planned.routine.name }, t.duration(plan.minutesLeft)) + if (it.call == DayCall.Lighter) " " + it.body else ""
            else "${it.title}. ${it.body}".trim()
        }
        val lines = listOfNotNull(
            train,
            plan.challenges.filter { it.state == PlannedState.Open }.takeIf { it.isNotEmpty() }?.let { all -> t.with(T.Say_Today_Challenges, all.joinToString { t.title(it.challenge) }) },
            if (may(CoachPermission.Nutrition)) nutrition.left(now.today(), plan.target)?.takeIf { it >= 80 }?.let { leftToEat(it, plan.target) } else null,
            lastNight()?.let { t.with(T.Say_Today_Slept, t.duration(it)) },
            if (recovery() != null) reasons().first() else null,
        )
        if (lines.isEmpty()) return CoachAnswer(question, Topic.Today, listOf(t.with(T.Say_NoAccess, t.of(CoachPermission.Training))), step = CoachStep.Permissions)
        val step = when (day?.call) {
            DayCall.Busy -> CoachStep.Continue
            DayCall.Go, DayCall.Lighter, DayCall.Free -> CoachStep.Start
            DayCall.Setup -> CoachStep.Training
            else -> CoachStep.Food.takeIf { may(CoachPermission.Nutrition) }
        }
        return CoachAnswer(question, Topic.Today, lines, step = step, next = listOf(Topic.WhatTrain, Topic.Eat, Topic.Goals))
    }

    private fun leftToEat(left: Double, target: NutritionTarget): String {
        val protein = target.proteinG?.let { it - nutrition.summary(now.today())[Nutrient.Protein] } ?: 0.0
        return if (protein >= 1) t.with(T.Say_Eat_Left, t.kcal(left), protein.roundToInt()) else t.with(T.Say_Eat_LeftOnly, t.kcal(left))
    }

    private fun whatTrain(): List<String> {
        val next = training.nextRoutine()
        return listOfNotNull(
            // Otherwise it sounds as if the next training is for today.
            day()?.takeIf { (it.call == DayCall.Rest || it.call == DayCall.Done) && next != null }?.let { "${it.title}. ${nextLine() ?: ""}".trim() },
            next?.let { r -> t.with(T.Say_WhatTrain_Next, r.name, r.exercises.joinToString { it.name }) } ?: t[T.Say_WhatTrain_None],
            behind()?.let { t.with(T.Say_WhatTrain_Behind, t.of(it.first)) },
        )
    }

    private fun ownRest(): String {
        val today = now.today()
        return t.with(T.Say_RestDays_Own, training.trainedDays(Days.shift(today, -6), today).size, profiles.profile()?.trainingDaysPerWeek ?: 3)
    }

    private fun ownStalled(): String? {
        val all = training.progressForCoach()
        all.filter { it.weeksFlat >= Coach.STALL_WEEKS }.maxByOrNull { it.weeksFlat }?.let { return t.with(T.Say_Stalled_Own, it.name, it.weeksFlat) }
        return all.firstOrNull { it.next?.step == ProgressStep.AddWeight }?.let { t.with(T.Say_Stalled_Ready, it.name) }
    }

    private fun ownRecovery(): List<String> {
        val estimate = recovery() ?: return listOf(t[T.Part_NoRecovery])
        return listOf(reasons().first()) + pulls(estimate)
    }

    private fun exercise(words: String): Exercise? = if (words.isEmpty()) null else
        generateSequence(words) { it.substringBeforeLast(' ', "").ifEmpty { null } }.firstNotNullOfOrNull { part ->
            listOf(part, part.removeSuffix("s")).firstNotNullOfOrNull(training::named)
        }

    private fun technique(exercise: Exercise, question: String) = CoachAnswer(
        question, Topic.Technique,
        training.guide(exercise)?.let { listOf("${t.with(T.Say_Technique, exercise.name)} ${it.how}", "${t[T.WatchOut]}: ${it.watch}") }
            ?: listOf(t.with(T.Say_Technique, exercise.name) + t.cues(exercise.movement).joinToString("") { "\n• $it" }),
        exercises = listOf(exercise), next = listOf(Topic.WarmUp, Topic.Reps, Topic.Injury),
    )

    private fun exercises(meant: Understood, question: String): CoachAnswer? {
        val muscle = meant.muscle ?: return null
        val owned = profiles.profile()?.equipment ?: Equipment.entries.toSet()
        val fits = training.findExercises("", muscle, null).filter { it.equipment == null || it.equipment == Equipment.Bodyweight || it.equipment in owned }
        if (fits.isEmpty()) return null
        // One of each kind of movement says more than four versions of the same.
        val varied = fits.distinctBy { it.movement to it.equipment }
        return CoachAnswer(question, Topic.Exercises, listOf(t.with(T.Say_Exercises, t.within(t.of(muscle)))), exercises = varied.take(4), next = listOf(Topic.Reps, Topic.Technique))
    }

    // All of it

    /** What goes together for this person, or how many days that still takes. */
    private fun together(question: String): CoachAnswer {
        val all = patterns.comparisons(::may)
        if (all.isEmpty()) return CoachAnswer(question, Topic.Together, listOf(t.with(T.Say_NoAccess, t.of(CoachPermission.Sleep))), step = CoachStep.Permissions)
        val found = all.mapNotNull { it.pattern }
        val lines = if (found.isEmpty()) listOf(t[T.LinksEmpty]) + all.take(IDEAS).map { "${t.of(it.kind)}: ${t.state(it)}" } else found.take(IDEAS).map(t::title) + t[T.LinksNote]
        return CoachAnswer(question, Topic.Together, lines, step = CoachStep.Links, next = listOf(Topic.Sleep, Topic.Recovery, Topic.Week))
    }

    private fun week(question: String): CoachAnswer {
        val parts = analysis()
        if (parts.isEmpty()) return CoachAnswer(question, Topic.Week, listOf(t.with(T.Say_NoAccess, t.of(CoachPermission.Training))), step = CoachStep.Permissions)
        return CoachAnswer(question, Topic.Week, parts.map { "${it.title}: ${it.value}. ${it.lines.firstOrNull() ?: ""}".trim() }, next = listOf(Topic.TrainNow, Topic.Goals))
    }

    private companion object {
        const val ENDS = ".!?:"
        val SENTENCES = Regex("(?<=[.!?]) +")

        /** Under five hours nobody trains hard with pleasure. */
        const val SHORT_NIGHT = 300
        const val SUGGESTIONS = 8

        /** About half a minute of talking. */
        const val ALOUD = 420
        const val IDEAS = 3

        private val WHAT = setOf("what", "wat", "que", "quoi", "qu", "was")

        /** What a question about a product can look like to the general rules. */
        val OF_PRODUCTS = setOf(
            Topic.Food, Topic.Eat, Topic.Protein, Topic.Fiber, Topic.Macros, Topic.CalorieGoal, Topic.EatAround, Topic.LateEating, Topic.Alcohol, Topic.Caffeine,
            Topic.LoseFat, Topic.BuildMuscle, Topic.Supplements, Topic.Overeaten, Topic.LowGoal, Topic.Goals, Topic.Water, Topic.TrainNow,
        )
    }
}
