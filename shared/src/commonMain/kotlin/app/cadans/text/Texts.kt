package app.cadans.text

import app.cadans.app.AdminBook
import app.cadans.app.CoachStep
import app.cadans.app.DayChallenge
import app.cadans.app.DayPlan
import app.cadans.app.DayTraining
import app.cadans.app.GoalProblem
import app.cadans.app.GoalProgress
import app.cadans.app.GoalProposal
import app.cadans.app.GoalWeek
import app.cadans.app.Logged
import app.cadans.app.Measured
import app.cadans.app.MilestoneBook
import app.cadans.app.MilestonePace
import app.cadans.app.MilestoneProgress
import app.cadans.app.PlannedDay
import app.cadans.app.RecipeTrouble
import app.cadans.app.Reminder
import app.cadans.app.Report
import app.cadans.app.ReportBook
import app.cadans.app.ReportDay
import app.cadans.app.ReportGroup
import app.cadans.app.ReportKind
import app.cadans.app.ReportPeriod
import app.cadans.app.ShoppingItem
import app.cadans.app.SocialBook
import app.cadans.app.Span
import app.cadans.app.StrengthChange
import app.cadans.app.Trouble
import app.cadans.app.Week
import app.cadans.app.WeekDay
import app.cadans.app.WeekPart
import app.cadans.coach.Amount
import app.cadans.coach.Diet
import app.cadans.coach.Fact
import app.cadans.coach.Insight
import app.cadans.coach.InsightKind
import app.cadans.coach.ProposedChange
import app.cadans.coach.Topic
import app.cadans.health.ActivityLine
import app.cadans.health.ActivityNote
import app.cadans.health.ActivityRemark
import app.cadans.health.ActivityReport
import app.cadans.health.Comparison
import app.cadans.health.Confidence
import app.cadans.health.Lap
import app.cadans.health.LinkStrength
import app.cadans.health.Links
import app.cadans.health.NightLine
import app.cadans.health.NightNote
import app.cadans.health.NightRemark
import app.cadans.health.NightReport
import app.cadans.health.Pattern
import app.cadans.health.PatternKind
import app.cadans.health.Phase
import app.cadans.health.PhasePart
import app.cadans.health.PhaseSpan
import app.cadans.health.Rating
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryFactor
import app.cadans.health.RecoveryPart
import app.cadans.health.Vital
import app.cadans.health.VitalSign
import app.cadans.health.VitalState
import app.cadans.health.ZoneName
import app.cadans.health.ZoneTime
import app.cadans.home.HomeCard
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.ChallengeWork
import app.cadans.model.CoachPermission
import app.cadans.model.DataSource
import app.cadans.model.EnergyAim
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.ExtraWork
import app.cadans.model.FoodSource
import app.cadans.model.GoalType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Milestone
import app.cadans.model.MilestoneKind
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Repeat
import app.cadans.model.RoutineExercise
import app.cadans.model.Schedule
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Spot
import app.cadans.model.Workout
import app.cadans.nutrition.MealIdea
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateSize
import app.cadans.nutrition.TargetNote
import app.cadans.nutrition.TargetProposal
import app.cadans.nutrition.Targets
import app.cadans.product.Allergen
import app.cadans.product.Extra
import app.cadans.product.Judged
import app.cadans.product.Level
import app.cadans.product.Product
import app.cadans.product.ProductAsk
import app.cadans.product.Suits
import app.cadans.product.Watched
import app.cadans.session.SessionKind
import app.cadans.session.SessionStep
import app.cadans.session.Side
import app.cadans.social.BreakReason
import app.cadans.social.BreakRule
import app.cadans.social.BreakState
import app.cadans.social.CallKind
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeCall
import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePhase
import app.cadans.social.ChallengePreset
import app.cadans.social.DecisionKind
import app.cadans.social.FeedbackKind
import app.cadans.social.Growth
import app.cadans.social.Measure
import app.cadans.social.Member
import app.cadans.social.Moment
import app.cadans.social.Move
import app.cadans.social.Notice
import app.cadans.social.Nudge
import app.cadans.social.Period
import app.cadans.social.PeriodState
import app.cadans.social.PostCard
import app.cadans.social.ProofRule
import app.cadans.social.ReactionKind
import app.cadans.social.ReportReason
import app.cadans.social.RoutineOffer
import app.cadans.social.ScoreState
import app.cadans.social.ServerNumbers
import app.cadans.social.ServerProblem
import app.cadans.social.Waiting
import app.cadans.store.Now
import app.cadans.sync.CloudProblem
import app.cadans.training.Aim
import app.cadans.training.Attempt
import app.cadans.training.CatchUp
import app.cadans.training.ClockMoment
import app.cadans.training.LiftMark
import app.cadans.training.MuscleState
import app.cadans.training.PersonalRecord
import app.cadans.training.PlannedState
import app.cadans.training.PlannedTraining
import app.cadans.training.Programme
import app.cadans.training.ProgrammeStep
import app.cadans.training.ProgrammeTurn
import app.cadans.training.ProgressStep
import app.cadans.training.Readiness
import app.cadans.training.RecordKind
import app.cadans.training.Running
import app.cadans.training.Split
import app.cadans.training.VolumeVerdict
import app.cadans.training.WorkLevel
import app.cadans.training.WorkoutClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Instant

/** Every visible word and number in one language. Both apps use this, so they always say the same. */
class Texts(language: String, private val now: Now) {
    val language: String = if (language in SUPPORTED) language else SUPPORTED.first()

    operator fun get(key: T): String = when (language) {
        "nl" -> key.nl
        "fr" -> key.fr
        "de" -> key.de
        else -> key.en
    }

    fun with(key: T, first: Any): String = fill(key, listOf(first))
    fun with(key: T, first: Any, second: Any): String = fill(key, listOf(first, second))
    fun with(key: T, first: Any, second: Any, third: Any): String = fill(key, listOf(first, second, third))
    internal fun with(key: T, first: Any, second: Any, third: Any, fourth: Any): String = fill(key, listOf(first, second, third, fourth))

    private fun fill(key: T, values: List<Any>): String = values.foldIndexed(this[key]) { i, text, value ->
        val word = if (value is Int) number(value.toDouble()) else value.toString()
        // A German sentence that ends with "8 Std." has one full stop, not two.
        (if (word.endsWith('.')) text.replace("{$i}.", word) else text).replace("{$i}", word)
    }

    private fun named(prefix: String, value: Enum<*>, suffix: String = ""): String = this[T.valueOf("${prefix}_${value.name}$suffix")]

    /** What is new in [version] on this [platform], one sentence each. Empty for a version that nobody wrote about. */
    fun news(version: String, platform: String): List<String> = NEWS.filter { it.first() == version || it.first() == "$version $platform" }.map { it[1 + SUPPORTED.indexOf(language)] }

    /** What an admin sees above a fault that somebody sent. */
    fun title(trouble: Trouble): String = this[if (trouble.stopped) T.AdminStopped else T.AdminBroke]

    // Numbers

    fun number(value: Double, decimals: Int = 0): String {
        val factor = 10.0.pow(decimals)
        val scaled = (abs(value) * factor).roundToLong()
        val whole = (scaled / factor.toLong()).toString().reversed().chunked(3).joinToString(GROUPS.getValue(language).reversed()).reversed()
        val rest = (scaled % factor.toLong()).toString().padStart(decimals, '0').trimEnd('0')
        val sign = if (value < 0 && scaled != 0L) "−" else ""
        return sign + whole + if (rest.isEmpty()) "" else (if (language == "en") "." else ",") + rest
    }

    /** Reads what someone typed, with a comma or a point. Null when it is not a number. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

    fun kg(value: Double): String = "${number(value, 2)} kg"
    fun kcal(value: Double): String = "${number(value)} kcal"

    /** What a suggestion holds, and when it was eaten before. */
    fun about(idea: MealIdea): String = listOfNotNull(
        kcal(idea.energyKcal), idea.proteinG?.let { "${of(Nutrient.Protein)}: ${number(it)} g" }, idea.eatenOn?.let { with(T.MealIdeaEaten, relative(it)) },
    ).joinToString(" · ")

    /** The shopping list as plain text, to send to someone. */
    fun shoppingText(items: List<ShoppingItem>): String =
        items.filter { !it.bought }.joinToString("\n") { "- ${listOfNotNull(it.food.name, it.food.brand).joinToString(", ")}: ${number(it.grams)} g" }

    // Reports

    fun of(value: ReportGroup) = named("ReportGroup", value)
    fun of(value: ReportKind) = named("Report", value)

    fun reportTitle(period: ReportPeriod, from: LocalDate): String = when (period) {
        ReportPeriod.Month -> "${list(T.MonthsLong)[from.month.number - 1]} ${from.year}"
        ReportPeriod.Quarter -> with(T.QuarterTitle, ((from.month.number + 2) / 3).toString(), from.year.toString())
        ReportPeriod.Year -> from.year.toString()
        ReportPeriod.Everything -> this[T.AllTime]
    }

    fun figure(kind: ReportKind, value: Double): String = when (kind) {
        ReportKind.Workouts, ReportKind.WorkingSets, ReportKind.LoggedDays, ReportKind.Steps -> number(value)
        ReportKind.TrainingTime, ReportKind.ActivityTime, ReportKind.Sleep -> duration(value.roundToInt())
        ReportKind.LiftedWeight -> "${number(value)} kg"
        ReportKind.Distance -> distance(value)
        ReportKind.Energy -> kcal(value)
        ReportKind.Protein -> "${number(value)} g"
        ReportKind.RestingHeartRate -> metric(Metric.RestingHeartRate, value)
        ReportKind.HeartRateVariability -> metric(Metric.HeartRateVariability, value)
        ReportKind.Weight -> metric(Metric.Weight, value)
    }

    fun strengthChange(change: StrengthChange): String = "${number(change.first, 1)} → ${number(change.last, 1)} kg"

    /** The whole report as plain text, to send to a trainer for instance. */
    fun reportText(report: Report): String = buildString {
        append(reportTitle(report.period, report.from)).append("\n${dateLong(report.from)} – ${dateLong(report.to)}\n")
        for (group in ReportGroup.entries) {
            val figures = report.figures(group)
            if (figures.isEmpty()) continue
            append("\n${of(group)}\n")
            for (f in figures) append("- ${of(f.kind)}: ${figure(f.kind, f.value)}${f.before?.let { " (${with(T.ReportBefore, figure(f.kind, it))})" } ?: ""}\n")
        }
        if (report.strength.isNotEmpty()) append("\n${this@Texts[T.ReportStrength]}\n")
        for (change in report.strength) append("- ${change.name}: ${strengthChange(change)}\n")
    }

    internal fun spreadsheet(days: List<ReportDay>): String {
        // Spreadsheets split on a semicolon where the comma is the decimal sign.
        val english = language == "en"
        val split = if (english) "," else ";"
        val units = ReportBook.SPREADSHEET_NUTRIENTS.map { "${of(it)} (${it.unit})" } + "${of(ReportKind.Sleep)} (min)" +
            ReportBook.SPREADSHEET_METRICS.map { if (it.unit.isEmpty()) of(it) else "${of(it)} (${it.unit})" }
        val head = listOf(this[T.DateLabel], "${this[T.ReportMoved]} (min)") + units
        val rows = days.map { (day, values) ->
            listOf(day.toString()) + values.map { v -> v?.let { ((it * 10).roundToLong() / 10.0).toString().removeSuffix(".0").replace('.', if (english) '.' else ',') } ?: "" }
        }
        // The mark at the start tells Excel that the file is UTF-8.
        return "\uFEFF" + (listOf(head) + rows).joinToString("\r\n") { it.joinToString(split) }
    }

    fun percent(value: Double): String = number(value) + if (language == "en" || language == "nl") "%" else " %"

    fun amount(nutrient: Nutrient, value: Double): String =
        "${number(value, if (nutrient == Nutrient.Energy || value >= 100) 0 else if (value < 1) 2 else 1)} ${nutrient.unit}"

    fun metric(metric: Metric, value: Double): String = when (metric) {
        Metric.Steps -> number(value)
        Metric.BodyFat -> number(value, 1) + if (language == "en" || language == "nl") "%" else " %"
        Metric.ActiveMinutes -> duration(value.roundToInt())
        Metric.RestingHeartRate, Metric.HeartRateVariability, Metric.ActiveEnergy -> "${number(value)} ${metric.unit}"
        else -> "${number(value, 1)} ${metric.unit}"
    }

    /** How much room something takes. */
    fun size(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> "${number(bytes / 1e9, 1)} GB"
        bytes >= 1_000_000 -> "${number(bytes / 1e6, 1)} MB"
        else -> "${number(bytes / 1e3)} kB"
    }

    fun distance(metres: Double): String = if (metres < 1000) "${number(metres)} m" else "${number(metres / 1000, 2)} km"

    fun duration(minutes: Int): String = when {
        minutes < 60 -> with(T.MinutesOnly, minutes)
        minutes % 60 == 0 -> with(T.HoursOnly, minutes / 60)
        else -> with(T.HoursMinutes, minutes / 60, minutes % 60)
    }

    /** 1:05, or 1:02:09 above an hour. */
    fun clock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val tail = "${(s % 60).toString().padStart(2, '0')}"
        return if (s < 3600) "${s / 60}:$tail" else "${s / 3600}:${(s / 60 % 60).toString().padStart(2, '0')}:$tail"
    }

    /** The night that ended on [day]. */
    fun nightOf(day: LocalDate): String = if (day == now.today()) this[T.LastNight] else relative(day)

    fun vital(vital: Vital, value: Double): String = when (vital) {
        Vital.HeartAverage, Vital.HeartLow -> "${number(value)} bpm"
        Vital.Variability -> "${number(value)} ms"
        Vital.Breathing -> with(T.BreathingValue, number(value, 1))
        Vital.Oxygen -> percent(value)
        Vital.Temperature -> "${number(value, 1)} °C"
    }

    /** Whether it is as usual, what is usual, and for oxygen the lowest value. */
    fun about(sign: VitalSign, report: NightReport): String? {
        val low = sign.low
        val high = sign.high
        val decimals = if (sign.vital == Vital.Breathing || sign.vital == Vital.Temperature) 1 else 0
        // Nobody has more than all of the oxygen.
        val usual = if (low != null && high != null) with(T.UsualRange, number(low, decimals), number(if (sign.vital == Vital.Oxygen) minOf(high, 100.0) else high, decimals)) else null
        return listOfNotNull(
            sign.state?.let { "${of(it)} ($usual)" },
            report.night.vitals?.oxygenLow?.takeIf { sign.vital == Vital.Oxygen }?.let { with(T.VitalLowest, percent(it)) },
        ).joinToString(" · ").ifEmpty { null }
    }

    /** "1 h 12 min · 17%", and what is usual. */
    fun about(part: PhasePart): String = listOfNotNull(percent(part.share * 100), part.usualMinutes?.let { with(T.UsualValue, duration(it)) }).joinToString(" · ")

    /** The figures of a night that need no drawing. */
    fun figures(report: NightReport): List<Pair<String, String>> = listOfNotNull(
        this[T.NightLength] to duration(report.minutes),
        this[T.NightAsleepShare] to percent(report.asleepShare * 100),
        report.timesAwake?.let { this[T.NightTimesAwake] to number(it.toDouble()) },
        report.usualMinutes?.let { this[T.NightUsual] to duration(it) },
    )

    /** "Deep, 2:10 – 2:45, 48 bpm" for the place in a night that somebody touches. */
    fun at(span: PhaseSpan, report: NightReport): String =
        listOfNotNull("${time(span.startMs)} – ${time(span.endMs)}", duration(span.minutes), report.heartAt((span.startMs + span.endMs) / 2)?.let { vital(Vital.HeartAverage, it.toDouble()) }).joinToString(" · ")

    fun title(note: NightNote): String = this[
        when {
            note.rating == Rating.Good -> T.NightNote_Good
            note.rating == Rating.Poor -> T.NightNote_Poor
            note.restless -> T.NightNote_Restless
            else -> T.NightNote_Fair
        },
    ]

    fun about(line: NightLine): String {
        fun minutes(value: Double) = duration(value.roundToInt())
        val key = T.valueOf("NightSay_${line.kind.name}")
        return when (line.kind) {
            NightRemark.Enough, NightRemark.Restless, NightRemark.LateToBed -> with(key, minutes(line.a))
            NightRemark.HeartHigh, NightRemark.HeartCalm -> with(key, vital(Vital.HeartLow, line.a))
            NightRemark.VariabilityLow -> with(key, vital(Vital.Variability, line.a))
            NightRemark.BedAt -> with(key, "${line.a.toInt() / 60}:${(line.a.toInt() % 60).toString().padStart(2, '0')}")
            NightRemark.OneGo, NightRemark.Calm, NightRemark.EasyDay -> this[key]
            else -> with(key, minutes(line.a), minutes(line.b))
        }
    }

    fun title(note: ActivityNote): String = this[if (note.strong) T.ActivityNote_Strong else if (note.rating == Rating.Good) T.ActivityNote_Good else T.ActivityNote_Fair]

    fun about(line: ActivityLine, report: ActivityReport): String {
        val key = T.valueOf("Did_${line.kind.name}")
        fun pace(value: Double) = pace(report.activity.type, value)
        return when (line.kind) {
            ActivityRemark.Longest, ActivityRemark.Farther -> with(key, distance(line.a), distance(line.b))
            ActivityRemark.LongestTime, ActivityRemark.WeekDone, ActivityRemark.GoodTime, ActivityRemark.Moved, ActivityRemark.LittleLonger -> with(key, duration(line.a.roundToInt()))
            ActivityRemark.Fastest -> with(key, pace(line.a))
            ActivityRemark.Quicker, ActivityRemark.FastStart -> with(key, pace(line.a), pace(line.b))
            ActivityRemark.StrongFinish, ActivityRemark.EasyBase, ActivityRemark.Faded, ActivityRemark.TooHard, ActivityRemark.BigStep -> with(key, percent(line.a))
            ActivityRemark.Climbed -> with(key, "${number(line.a)} m")
            ActivityRemark.Back -> with(key, line.a.roundToInt())
            ActivityRemark.Tired -> with(key, "${number(line.a)} bpm", "${number(line.b)} bpm")
            ActivityRemark.First, ActivityRemark.EvenPace -> this[key]
        }
    }

    /** What an activity is told by in one figure. */
    fun headline(report: ActivityReport): String = report.metres?.let(::distance) ?: duration(report.activity.minutes)

    /** The other figures of an activity, the most telling first. */
    fun measures(report: ActivityReport): List<Pair<String, String>> {
        val a = report.activity
        val energy = a.energyKcal?.let { if (a.energyEstimated) with(T.EnergyEstimated, number(it)) else kcal(it) }
        return listOfNotNull(
            (this[T.Duration] to duration(a.minutes)).takeIf { report.metres != null },
            report.metresPerSecond?.let { this[if (onFoot(a.type)) T.AveragePace else T.AverageSpeed] to pace(a.type, it) },
            energy?.let { of(Metric.ActiveEnergy) to it },
            report.averageBeats?.let { this[T.AverageHeart] to vital(Vital.HeartAverage, it.toDouble()) },
            report.highestBeats?.let { this[T.HighestHeart] to vital(Vital.HeartAverage, it.toDouble()) },
            report.ascentM?.let { this[T.Climbed] to "${number(it.toDouble())} m" },
            report.movingSeconds?.takeIf { a.minutes * 60 - it > 90 }?.let { this[T.MovingTime] to duration((it / 60.0).roundToInt()) },
            report.steps?.let { of(Metric.Steps) to number(it.toDouble()) },
            a.effort?.let { this[T.HowHard] to "$it / 10" },
        )
    }

    /** "5:12 /km", and the heart and the climb when they are known. */
    fun about(lap: Lap): String = listOfNotNull(
        lap.beats?.let { vital(Vital.HeartAverage, it.toDouble()) }, lap.climbM?.takeIf { it > 0 }?.let { "↑ $it m" },
    ).joinToString(" · ")

    /** "2 km", or how far the last piece was. */
    fun name(lap: Lap, report: ActivityReport): String =
        if (lap.whole) "${number(lap.number * lap.metres / 1000)} km" else distance(report.laps.sumOf { it.metres })

    fun name(zone: ZoneTime): String = named("Zone", ZoneName.entries[zone.number - 1])

    /** "120 – 139 bpm · 12 min" */
    fun about(zone: ZoneTime): String =
        "${if (zone.to == null) "> ${zone.from}" else if (zone.number == 1) "< ${zone.to}" else "${zone.from} – ${zone.to - 1}"} bpm · ${if (zone.seconds < 60) held(zone.seconds) else duration((zone.seconds / 60.0).roundToInt())}"

    private fun onFoot(type: ActivityType) = type in setOf(ActivityType.Running, ActivityType.Walking, ActivityType.Hiking)

    /** Pace for runners, walkers and hikers; speed for everyone else. */
    fun pace(type: ActivityType, metres: Double, minutes: Int): String? = if (metres < 100 || minutes < 1) null else pace(type, metres / (minutes * 60.0))

    fun pace(type: ActivityType, metresPerSecond: Double): String =
        if (onFoot(type)) "${clock((1000 / metresPerSecond.coerceAtLeast(0.1)).roundToInt())} /km" else "${number(metresPerSecond * 3.6, 1)} km/${if (language == "nl") "u" else "h"}"

    // Dates

    fun date(day: LocalDate): String = with(T.DateShort, day.day.toString(), list(T.MonthsShort)[day.month.number - 1])
    fun dateLong(day: LocalDate): String = "${with(T.DateShort, day.day.toString(), list(T.MonthsLong)[day.month.number - 1])} ${day.year}"
    fun weekday(day: LocalDate): String = list(T.WeekdaysLong)[day.dayOfWeek.ordinal]
    fun weekdayShort(day: LocalDate): String = list(T.WeekdaysShort)[day.dayOfWeek.ordinal]
    fun weekdayLetters(): List<String> = list(T.WeekdaysLetter)
    fun month(day: LocalDate): String = list(T.MonthsShort)[day.month.number - 1]

    /** From one day to another, or just the day when they are the same. */
    fun span(from: LocalDate, to: LocalDate): String = if (from == to) date(from) else "${date(from)} – ${date(to)}"

    /** Today, yesterday, a weekday within the last week, or a date. */
    fun relative(day: LocalDate): String = when (val ago = day.daysUntil(now.today())) {
        0 -> this[T.Today]
        1 -> this[T.Yesterday]
        -1 -> this[T.Tomorrow]
        in 2..6 -> weekday(day)
        else -> with(T.DateWithWeekday, weekdayShort(day), date(day)) + if (ago > 300 || (ago < -14 && day.year != now.today().year)) " ${day.year}" else ""
    }

    /** The same in the middle of a line. "Yesterday" loses its capital there in every language, "Sunday" does not. */
    fun inLine(day: LocalDate): String = relative(day).let { if (day.daysUntil(now.today()) in -1..1) it.replaceFirstChar(Char::lowercase) else it }

    /** A day that is still to come, in the middle of a sentence. */
    fun soon(day: LocalDate): String = when (now.today().daysUntil(day)) {
        0, 1 -> inLine(day)
        in 2..6 -> weekday(day)
        else -> "${weekday(day)} ${date(day)}"
    }

    fun time(epochMs: Long): String = now.minuteOfDay(epochMs).let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }

    /** When the health data of the phone was read. */
    fun lastRead(epochMs: Long): String = with(T.HealthLastRead, inLine(now.dayOf(epochMs)), time(epochMs))

    private fun list(key: T): List<String> = this[key].split(',')

    // Friends and challenges

    fun amount(measure: Measure, value: Int): String = when {
        measure == Measure.Seconds -> held(value)
        value != 1 -> with(T.valueOf("MeasureValue_${measure.name}"), value)
        measure == Measure.Workouts -> this[T.OneWorkout]
        measure == Measure.Done -> this[T.LengthOne_Day]
        else -> with(T.valueOf("MeasureValue_${measure.name}"), value)
    }

    /** The number alone, for where the text says what it is about. Seconds need their unit. */
    fun count(measure: Measure, value: Int): String = if (measure == Measure.Seconds) held(value) else number(value.toDouble(), 0)

    fun title(challenge: Challenge): String = challenge.title ?: title(challenge.measure, challenge.mode, challenge.target, challenge.period, challenge.what, challenge.growth)

    fun title(draft: ChallengeDraft): String =
        draft.title.trim().ifEmpty { title(draft.measure, draft.mode, draft.target.takeIf { draft.mode != ChallengeMode.Most }, draft.period, draft.what.trim().ifEmpty { null }, draft.growth) }

    private fun title(measure: Measure, mode: ChallengeMode, target: Int?, period: Period, what: String?, growth: Growth?): String {
        val named = what ?: within(of(measure))
        return when {
            growth != null -> grows(what ?: of(measure), growth, period, count(measure, growth.step).whole())
            mode == ChallengeMode.Most || target == null -> with(T.ChallengeTitle_Most, named)
            measure == Measure.Done && mode == ChallengeMode.Each && period == Period.Day -> with(T.ChallengeEvery_Day, named)
            else -> {
                val amount = when (measure) {
                    Measure.Reps -> "${number(target.toDouble(), 0)} × $named"
                    Measure.Seconds -> "$named ${held(target).whole()}"
                    Measure.Done -> if (target == 1) "$named, ${this[T.LengthOne_Day]}" else with(T.ChallengeDays, named, target)
                    else -> amount(measure, target)
                }
                with(if (mode == ChallengeMode.Together) T.ChallengeTitle_Together else T.valueOf("ChallengePer_${period.name}"), amount)
            }
        }
    }

    /** Keeps a number and its unit on one line of a large title. */
    private fun String.whole() = replace(' ', '\u00A0')

    private fun grows(name: String, growth: Growth, period: Period, more: String): String = when {
        growth.every == 1 -> with(T.valueOf("ChallengeGrows_${period.name}"), name, more)
        period == Period.Day && growth.every == 7 -> with(T.ChallengeGrows_Week, name, more)
        else -> with(T.valueOf("ChallengeGrowsEvery_${period.name}"), name, more, growth.every)
    }

    /** After how long a goal goes up again: "Every day", "Every 3 weeks". */
    fun every(period: Period, count: Int): String = when {
        count == 1 -> this[T.valueOf("EveryOne_${period.name}")]
        period == Period.Day && count == 7 -> this[T.EveryOne_Week]
        else -> with(T.valueOf("EveryMore_${period.name}"), count)
    }

    /** The goal on a few days from the first to the last, so that somebody sees where it goes. */
    fun path(draft: ChallengeDraft): List<Pair<String, String>> {
        val last = draft.periods - 1
        val named = if (draft.period == Period.Day) listOf(0, 29, last / 2, last) else listOf(0, last / 2, last)
        return named.filter { it in 0..last }.distinct().sorted().map { with(T.valueOf("At_${draft.period.name}"), it + 1) to count(draft.measure, draft.goal(it)) }
    }

    /** Everything of the whole challenge added up, for who never misses. */
    fun sum(draft: ChallengeDraft): String {
        val days = (0 until draft.periods).filter { draft.period != Period.Day || draft.period.after(draft.starts, it).dayOfWeek.isoDayNumber !in draft.restDays }
        return with(T.ChallengeTotal, count(draft.measure, days.sumOf { draft.goal(it) }))
    }

    /** What comes after this day, week or month when the goal goes up then. */
    fun next(board: ChallengeBoard): String? {
        val now = board.period ?: return null
        val c = board.challenge
        val next = c.goal(now + 1)?.takeIf { c.growth != null && now + 1 < c.periods && it != board.goal && !c.rests(c.period.after(board.starts, now + 1)) } ?: return null
        return with(T.valueOf("ChallengeNext_${c.period.name}"), count(c.measure, next))
    }

    /** The button that enters what is left of today. */
    fun finish(board: ChallengeBoard): String = board.finish?.takeIf { it > 1 }?.let { with(T.EntryAll, count(board.challenge.measure, it)) } ?: this[T.EntryOne]

    /** What stands there when a challenge asks nothing more today: that the goal is reached, or how far it is when only today is done. */
    fun done(board: ChallengeBoard): String = when {
        board.reached && board.challenge.mode == ChallengeMode.Together -> this[T.ChallengeDone_Together]
        board.reached && board.challenge.period == Period.Week -> this[T.ChallengeDone_Week]
        board.reached && board.challenge.period == Period.Month -> this[T.ChallengeDone_Month]
        board.reached || board.goal == null -> this[T.ChallengesDone]
        else -> "${this[T.ChallengesDone]} · ${progress(board)}"
    }

    /** What belongs to the number of [ChallengeBoard.left]. */
    fun left(board: ChallengeBoard): String = this[T.valueOf("ChallengeLeft_${board.challenge.period.name}")]

    /** What somebody does in a ready-made challenge that the app does not measure itself. */
    fun what(preset: ChallengePreset): String = when (preset) {
        ChallengePreset.PushUps, ChallengePreset.PushUpYear -> this[T.Preset_PushUps]
        ChallengePreset.Plank -> this[T.Preset_Plank]
        ChallengePreset.Stretching -> this[T.Preset_Stretching]
        else -> ""
    }

    fun question(measure: Measure): String = this[if (measure == Measure.Done) T.ChallengeWhat_Done else T.ChallengeWhat_Reps]

    /** What happens when somebody misses more than [allowed] days, weeks or months. */
    fun misses(allowed: Int?): String = when (allowed) {
        null -> this[T.ChallengeMissesNone]
        0 -> this[T.ChallengeMissesZero]
        else -> with(T.ChallengeMissesSome, allowed)
    }

    fun confirmations(count: Int): String = this[T.valueOf("ChallengeConfirm_$count")]

    /** Everything that was agreed for a challenge apart from its goal, as a name and a value. */
    fun agreements(c: Challenge): List<Pair<String, String>> = listOfNotNull(
        c.growth?.let { this[T.ChallengeGrow] to with(T.ChallengeFromTo, count(c.measure, c.target ?: 0), count(c.measure, c.goal(c.periods - 1) ?: 0)) },
        this[T.ChallengeLength] to length(c.period, c.periods),
        if (c.restDays.isEmpty()) null else this[T.ChallengeRestDays] to c.restDays.joinToString { list(T.WeekdaysShort)[it - 1] },
        if (c.mode != ChallengeMode.Each) null else this[T.ChallengeMisses] to misses(c.misses),
        if (c.mode != ChallengeMode.Each) null else this[T.ChallengeBreaks] to of(c.breaks),
        if (c.proof == ProofRule.None) null else this[T.ChallengeProof] to of(c.proof),
        if (c.confirmations == 0) null else this[T.ChallengeConfirm] to confirmations(c.confirmations),
    )

    fun length(period: Period, count: Int): String = if (count == 1) this[T.valueOf("LengthOne_${period.name}")] else with(T.valueOf("Length_${period.name}"), count)

    fun period(board: ChallengeBoard): String {
        val round = if (board.challenge.repeats) with(T.ChallengeRound, board.round + 1) else null
        val time = when (board.phase) {
            ChallengePhase.Coming -> listOf(with(T.ChallengeStarts, date(board.starts)))
            ChallengePhase.Done -> listOf(with(T.ChallengeEnded, date(board.ends)))
            ChallengePhase.Running -> listOfNotNull(
                if (board.challenge.periods > 1) with(T.valueOf("ChallengeAt_${board.challenge.period.name}"), (board.period ?: 0) + 1, board.challenge.periods) else null,
                with(T.ChallengeLastDay, date(board.ends)),
            )
        }
        return (listOfNotNull(round) + time).joinToString(" · ")
    }

    /** How far somebody is this day, week or month, or how far the group is. For a habit the days in a row say more than "0 of 1". */
    fun progress(board: ChallengeBoard): String {
        val challenge = board.challenge
        val mine = board.mine
        val target = board.goal ?: return period(board)
        if (challenge.isHabit && mine != null) return with(T.ChallengeStreak, mine.streak)
        val now = when (challenge.mode) {
            ChallengeMode.Each -> mine?.periods?.getOrNull(board.period ?: -1)?.total ?: 0
            // The share stops at the whole goal, the total of this round goes on.
            else -> ((board.progress ?: 0.0) * target).roundToInt().coerceAtLeast(if (board.round == board.currentRound) challenge.total else 0)
        }
        return with(T.ChallengeProgress, count(challenge.measure, now), amount(challenge.measure, target))
    }

    /** When something was posted: "just now" is today with the time. */

    fun moment(at: String): String {
        val ms = Instant.parse(at).toEpochMilliseconds()
        val day = now.dayOf(ms)
        return "${relative(day)}, ${time(ms)}"
    }

    fun text(notice: Notice): String = with(T.valueOf("Notice_${notice.kind.name}"), notice.name)

    fun text(offer: RoutineOffer): String = with(T.RoutineSentYou, offer.name, offer.routine.name)

    /** [challenge] is the title of the challenge that it is about. */
    fun text(call: ChallengeCall, challenge: String, whole: Boolean): String =
        if (call.kind == CallKind.Done) with(if (whole) T.Call_Done else T.Call_Part, call.name, challenge) else with(T.Call_Nudge, call.name, of(call.nudge), challenge)

    /** What waits for an admin, such as "3 feedback, 1 product". A problem of the server comes first. */
    fun lines(waiting: Waiting): List<String> {
        val counts = listOf("Reports" to waiting.reports, "Appeals" to waiting.appeals, "Feedback" to waiting.feedback, "Products" to waiting.products).filter { it.second > 0 }
            .map { (what, n) -> if (n == 1) this[T.valueOf("AdminCount_${what}One")] else with(T.valueOf("AdminCount_$what"), n) }
        return waiting.problems.map(::of) + listOf(counts.joinToString(", ")).filter { it.isNotEmpty() }
    }

    fun title(waiting: Waiting): String = this[if (waiting.problems.isEmpty()) T.AdminWaits else T.AdminTrouble]

    fun sets(count: Int): String = if (count == 1) this[T.OneSet] else with(T.SetCount, count)

    fun people(count: Int): String = if (count == 1) this[T.GroupPeopleOne] else with(T.GroupPeople, count)

    fun comments(count: Int): String = if (count == 1) this[T.CommentCountOne] else with(T.CommentCount, count)

    /** The numbers of a card, such as "52 min · 18 sets · 6,240 kg". */
    fun text(card: PostCard): String = listOfNotNull(
        card.weightKg?.let { "${kg(it)}${card.reps?.let { r -> " × $r" } ?: ""}" },
        card.distanceKm?.let { "${number(it, 1)} km" },
        card.workouts?.let(::workouts),
        card.minutes?.let(::duration),
        card.sets?.let(::sets),
        card.volumeKg?.let { "${number(it, 0)} kg" },
        card.met?.let { met -> card.asked?.let { with(T.WeekMet, met, it) } },
        card.sleep?.let { with(T.WeekSlept, duration(it)) },
        card.logged?.let { with(T.WeekLogged, it) },
        card.day?.let(::relative),
    ).joinToString(" · ")

    fun workouts(count: Int): String = if (count == 1) this[T.OneWorkout] else with(T.WorkoutCount, count)

    // A week

    fun of(value: WeekPart) = named("WeekPart", value)

    /** "14 – 20 December", or with both months when the week lies in two of them. */
    fun weekTitle(week: Week): String {
        fun day(day: LocalDate) = with(T.DateShort, day.day.toString(), list(T.MonthsLong)[day.month.number - 1])
        return if (week.from.month == week.to.month && language != "en") "${week.from.day}${if (language == "de") "." else ""} – ${day(week.to)}" else "${day(week.from)} – ${day(week.to)}"
    }

    /** What stands on top of the page: how much somebody moved, against the week before. */
    fun headline(week: Week): String {
        val more = (week.movedMinutes - week.movedBefore).roundToInt()
        return when {
            week.movedMinutes < 1 -> this[T.WeekQuiet]
            week.movedBefore < 1 -> this[T.WeekFirst]
            more >= 10 -> with(if (week.running) T.WeekMoreSoFar else T.WeekMore, duration(more))
            more <= -10 -> with(if (week.running) T.WeekLessSoFar else T.WeekLess, duration(-more))
            else -> this[T.WeekSame]
        }
    }

    /** The whole week in one line, for a notification and for Today. */
    fun summary(week: Week): String = listOfNotNull(
        week.figure(ReportKind.Workouts)?.let { workouts(it.value.toInt()) },
        with(T.WeekMoved, duration(week.movedMinutes.roundToInt())).takeIf { week.movedMinutes >= 1 },
        week.figure(ReportKind.Sleep)?.let { with(T.WeekSlept, duration(it.value.roundToInt())) },
        week.challenges.sumOf { it.asked }.takeIf { it > 0 }?.let { with(T.WeekMet, week.challenges.sumOf { c -> c.met }, it) },
    ).joinToString(" · ")

    /** What a screen reader says about one day of the week. */
    fun spoken(day: WeekDay): String = listOfNotNull(
        weekday(day.day), duration(day.moved.roundToInt()).takeIf { day.moved >= 1 }?.let { with(T.WeekMoved, it) },
        day.asleepMinutes?.let { with(T.WeekDaySlept, duration(it)) }, with(T.WeekMet, day.met, day.asked).takeIf { day.asked > 0 },
    ).joinToString(", ")

    /** The week as plain text, to send to somebody outside the app. Only what is in [shown]. */
    fun weekText(week: Week, shown: Set<WeekPart>): String = with(T.WeekCard, weekTitle(week)) + "\n" + text(week.card("", shown)).split(" · ").joinToString("\n") { "- $it" }

    // What goes together

    fun of(value: PatternKind) = named("Pattern", value)

    /** "After a night of less than 6 h 30 you do 4% less in training." */
    fun title(pattern: Pattern): String {
        val more = if (pattern.kind == PatternKind.TrainingAndSleep) pattern.high > pattern.low else pattern.low > pattern.high
        val difference = abs(pattern.high - pattern.low)
        val text = T.valueOf("Pattern_${pattern.kind.name}_${if (more) "More" else "Less"}")
        return when (pattern.kind) {
            PatternKind.SleepAndTraining -> with(text, duration(pattern.cut.roundToInt()), percent(difference))
            PatternKind.SleepAndEnergy -> with(text, duration(pattern.cut.roundToInt()))
            PatternKind.SleepAndFood -> with(text, duration(pattern.cut.roundToInt()), kcal((difference / 10).roundToInt() * 10.0))
            PatternKind.FoodAndTraining -> with(text, kcal(pattern.cut), percent(difference))
            PatternKind.TrainingAndSleep -> with(text, duration(difference.roundToInt()))
        }
    }

    /** What the days on one side have in common, such as "Less than 6 h 30". */
    fun side(pattern: Pattern, high: Boolean): String = when (pattern.kind) {
        PatternKind.TrainingAndSleep -> this[if (high) T.PatternTrained else T.PatternRested]
        PatternKind.FoodAndTraining -> with(if (high) T.PatternFrom else T.PatternBelow, kcal(pattern.cut))
        else -> with(if (high) T.PatternFrom else T.PatternBelow, duration(pattern.cut.roundToInt()))
    }

    fun value(pattern: Pattern, high: Boolean): String = (if (high) pattern.high else pattern.low).let {
        when (pattern.kind) {
            PatternKind.SleepAndTraining, PatternKind.FoodAndTraining -> percent(it)
            PatternKind.SleepAndEnergy -> "${number(it, 1)}/5"
            PatternKind.SleepAndFood -> kcal(it)
            PatternKind.TrainingAndSleep -> duration(it.roundToInt())
        }
    }

    /** What the two numbers are, such as "Of what you usually do". */
    fun measured(kind: PatternKind): String = named("Pattern", kind, "_Of")

    /** How far a comparison is that shows nothing, or nothing yet. */
    fun state(comparison: Comparison): String = if (comparison.enough) with(T.PatternNone, comparison.days) else with(T.PatternWaits, comparison.days, Links.MIN_DAYS)

    fun text(moment: Moment): String {
        val what = if (moment.kind == SocialBook.STRENGTH) this[T.Activity_Gym] else T.entries.firstOrNull { it.name == "Activity_${moment.kind}" }?.let { this[it] } ?: this[T.Activity_Other]
        return listOfNotNull("$what, ${duration(moment.minutes)}", relative(moment.day), this[T.EnteredByHand].takeIf { moment.byHand }).joinToString(" · ")
    }

    /** A name in the middle of a line. German nouns keep their capital. */
    fun within(noun: String): String = if (language == "de" && !GERMAN_ADJECTIVE.containsMatchIn(noun)) noun else noun.replaceFirstChar { it.lowercase() }

    /** What follows a score, such as "/ 100, good estimate". */
    fun outOfHundred(value: Confidence): String = "/ 100, ${of(value).replaceFirstChar { it.lowercase() }}"

    // Milestones

    /** "Bench Press, 100 kg", "Running, 10 km" or "Body weight, 72 kg". */
    fun title(milestone: Milestone): String {
        val what = milestone.exerciseName ?: milestone.activity?.let(::of) ?: of(milestone.kind)
        return "$what, ${value(milestone, milestone.target)}"
    }

    fun value(milestone: Milestone, amount: Double): String = if (milestone.kind == MilestoneKind.Distance) distance(amount) else kg(amount)

    /** Where it stands: "Reached on 3 Mar", "On course · By 1 Jun" or "By 1 Jun". */
    fun status(progress: MilestoneProgress): String {
        val by = progress.milestone.by?.let { with(T.MilestoneUntil, if (it.year == now.today().year) date(it) else "${date(it)} ${it.year}") }
        return when (progress.pace) {
            MilestonePace.Reached -> with(T.MilestoneReached, date(progress.reachedOn ?: now.today()))
            MilestonePace.Open -> this[T.MilestonePace_Open]
            else -> listOfNotNull(named("MilestonePace", progress.pace), by).joinToString(" · ")
        }
    }

    // Names of choices

    fun of(value: Repeat) = named("Repeat", value)
    fun of(value: PlannedState) = named("Planned", value)

    /** The days of a routine in a few words. */
    fun of(schedule: Schedule?): String {
        val every = schedule?.everyDays
        return when {
            schedule == null || schedule.isEmpty -> this[T.Repeat_None]
            every == 1 || schedule.weekdays.size == 7 -> this[T.EveryDay]
            every != null -> with(T.EveryDays, every)
            else -> schedule.weekdays.sorted().joinToString { list(T.WeekdaysShort)[it - 1].removeSuffix(".") }
        }
    }

    /** The first training from now on, with its day. */
    fun next(planned: PlannedTraining): String = with(T.Day_Rest_Body, planned.routine.name, soon(planned.day))

    /** What follows a pause: "Plank · 30 s". */
    fun next(clock: WorkoutClock): String? = clock.next?.let { name -> listOfNotNull(name, clock.seconds?.let(::held)).joinToString(" · ") }

    fun title(moment: ClockMoment): String = when (moment.starts) {
        Running.Hold, Running.Ready -> with(T.HoldNow, moment.name.orEmpty())
        Running.Rest -> this[T.HoldOver]
        null -> this[if (moment.ended == Running.Rest) T.RestOver else T.HoldLast]
    }

    fun about(moment: ClockMoment): String = when (moment.starts) {
        Running.Hold, Running.Ready -> moment.seconds?.let(::held).orEmpty()
        else -> moment.name?.let { with(T.RestNext, listOfNotNull(it, moment.seconds?.let(::held)).joinToString(" · ")) }.orEmpty()
    }

    /** The name of a day as a title: "Today", "Tomorrow", "Friday 25 December". */
    fun title(day: LocalDate): String = if (now.today().daysUntil(day) in -1..1) relative(day) else "${weekday(day)} ${with(T.DateShort, day.day.toString(), list(T.MonthsLong)[day.month.number - 1])}"

    /** How much there is to do on a day: "2 things to do, about 55 min of training". */
    fun about(plan: DayPlan): String = when {
        plan.left == 0 && (plan.trainings.isNotEmpty() || plan.challenges.isNotEmpty()) && plan.day == now.today() -> this[T.DayAllDone]
        plan.left == 0 -> if (plan.trainings.isEmpty() && plan.others.isEmpty()) this[T.DayFree] else ""
        else -> listOfNotNull(if (plan.left == 1) this[T.DayOneLeft] else with(T.DayLeft, plan.left), plan.minutesLeft.takeIf { it > 0 }?.let { with(T.DayMinutes, duration(it)) }).joinToString(", ")
    }

    /** "still to do · about 45 min", or how long it took. */
    fun about(training: DayTraining): String {
        val first = training.planned.from?.let { with(T.CatchUpFrom, weekday(it)) }
        val workout = training.workout ?: return listOfNotNull(of(training.planned.state), with(T.DayMinutes, duration(training.minutes)), first).joinToString(" · ")
        return "${of(training.planned.state)} · ${size(workout)}"
    }

    /** "still to do · 20 / 50 a day". It only says "done" when the whole goal is there, and else how far it is. */
    fun about(day: DayChallenge): String {
        val c = day.challenge
        val state = of(day.state)
        if (c.measure == Measure.Done && (day.goal ?: 1) == 1) return state
        val goal = day.goal ?: return if (day.done == 0) state else listOfNotNull(state.takeIf { day.state != PlannedState.Done }, amount(c.measure, day.done)).joinToString(" · ")
        val asked = if (c.period == Period.Day) count(c.measure, goal) else with(T.valueOf("ChallengePer_${c.period.name}"), count(c.measure, goal))
        val part = day.total in 1 until goal
        return listOfNotNull(state.takeIf { !part || day.state != PlannedState.Done }, if (part) "${count(c.measure, day.total)} / $asked" else asked).joinToString(" · ")
    }

    fun missed(catchUp: CatchUp): String = with(T.Missed, catchUp.missed.routine.name)

    /** A day to choose, on its own: "Today", "Friday". */
    fun choice(day: LocalDate): String = soon(day).replaceFirstChar(Char::uppercase)

    /** Whether it still fits in this week, for a card that leads to the whole answer. */
    fun fits(catchUp: CatchUp): String = catchUp.day?.let { with(T.MissedFits, soon(it)) } ?: this[T.MissedFull]

    /** What happens when somebody agrees: "Pull moves to Friday. The same muscles work two days in a row." */
    fun about(catchUp: CatchUp): List<String> = when {
        catchUp.day == null -> listOf(this[T.MissedFull], this[T.CatchUpFull])
        catchUp.moves.isEmpty() -> listOf(this[T.CatchUpStays])
        else -> catchUp.moves.map { with(T.CatchUpMove, it.training.routine.name, soon(it.to)) }
    } + listOfNotNull(this[T.CatchUpTight].takeIf { catchUp.tight })

    /** One day of the plan, read aloud. */
    fun spoken(day: PlannedDay): String =
        (listOf(weekday(day.day)) + day.trainings.map { "${it.routine.name}, ${of(it.state)}" } + listOfNotNull(of(PlannedState.Done).takeIf { day.trained && day.trainings.none { it.state == PlannedState.Done } })).joinToString(": ")

    fun weekdayShort(iso: Int): String = list(T.WeekdaysShort)[iso - 1].removeSuffix(".")
    fun weekday(iso: Int): String = list(T.WeekdaysLong)[iso - 1]

    /** Why somebody should not eat this little, with their own numbers when those are known. */
    fun whyNotLower(proposal: TargetProposal?, lowest: Int?): List<String> {
        val resting = proposal?.restingKcal
        val maintenance = proposal?.maintenanceKcal
        val own = if (resting == null || maintenance == null || lowest == null) null else with(T.Say_LowGoal_Own, kcal(resting.toDouble()), kcal(maintenance.toDouble()), kcal(lowest.toDouble()))
        return listOfNotNull(this[T.Say_LowGoal], own)
    }

    fun of(value: Topic) = named("Ask", value)
    fun of(value: CoachStep) = named("Do", value)

    fun of(value: MilestoneKind) = named("MilestoneKind", value)
    fun of(value: MilestoneBook.Problem) = named("MilestoneProblem", value)

    fun of(value: GoalType) = named("Goal", value)
    fun of(value: Experience) = named("Experience", value)
    fun of(value: EnergySex) = named("EnergySex", value)
    fun of(value: ActivityLevel) = named("ActivityLevel", value)
    fun of(value: Equipment) = named("Equipment", value)
    fun of(value: ActivityType) = named("Activity", value)
    fun of(value: Muscle) = named("Muscle", value)
    fun of(value: Readiness) = named("Readiness", value)
    fun of(value: SessionKind) = named("Session", value)
    fun of(value: Side) = named("Side", value)

    /** "40 s, both sides" */
    fun about(step: SessionStep): String = held(step.hold).let { if (step.side == Side.Both) it else with(T.Session_BothSides, it) }

    /** Which muscles are not ready yet, in a line for the tired ones and one for those that recover. */
    fun tired(states: List<MuscleState>): List<String> = listOf(Readiness.Tired, Readiness.Recovering).mapNotNull { which ->
        states.filter { it.readiness == which }.sortedByDescending { it.tired }.takeIf { it.isNotEmpty() }?.joinToString { of(it.muscle).lowercased() }?.let { "${of(which)}: $it" }
    }.ifEmpty { listOf(this[T.Body_Rested]) }

    /** German gives every noun a capital. */
    private fun String.lowercased() = if (language == "de") this else replaceFirstChar(Char::lowercase)

    /** How far a muscle is and when it is ready. */
    fun about(state: MuscleState): String = listOfNotNull(
        with(T.Body_Percent, percent(state.percent.toDouble())).takeIf { state.readiness != Readiness.Ready },
        state.readyAtMs?.let { with(T.Body_ReadyOn, soon(now.dayOf(it))) },
        state.trainedAtMs?.let { with(T.Body_Trained, inLine(now.dayOf(it))) } ?: this[T.Body_NotTrained],
    ).joinToString(" · ")
    fun of(value: HomeCard) = named("Card", value)
    fun of(value: SetKind) = named("SetKind", value)
    fun of(value: RecordKind) = named("Record", value)
    fun of(value: WorkLevel) = named("WorkLevel", value)
    fun of(value: Span) = named("Span", value)
    fun of(value: Measured) = named("Measured", value)
    fun of(value: Spot) = named("Spot", value)
    fun of(value: VolumeVerdict) = named("Verdict", value)
    fun of(value: ProgressStep) = named("Step", value)
    fun of(value: Meal) = named("Meal", value)

    /** A household measure from our own food list. Free text from a package is not translated, so it reads as a portion. */
    fun serving(label: String?): String = this[T.entries.firstOrNull { it.name == "Serving_$label" } ?: T.Serving_portion]

    fun of(value: FoodSource) = named("FoodSource", value)
    fun of(value: PlateSize) = named("Plate", value)

    /** Such as "3 pieces · 180 g · 140 kcal". */
    fun about(item: PlateItem): String {
        val pieces = when (item.pieces) { 0 -> null; 1 -> this[T.Plate_Piece]; else -> with(T.Plate_Pieces, item.pieces) }
        return listOfNotNull(pieces, "${number(item.grams)} g", item.kcal?.let(::kcal)).joinToString(" · ")
    }
    fun of(value: Allergen) = named("Allergen", value)
    fun of(value: Extra) = named("Extra", value)
    fun of(value: Level) = named("Level", value)
    fun of(value: Suits) = named("Suits", value)
    fun of(value: Judged) = named("Judged", value)
    fun of(value: Diet) = named("Diet", value)
    fun of(value: ProductAsk) = named("ProductAsk", value)

    /** Salt is on every label, but the app itself counts sodium. */
    fun of(value: Watched) = if (value == Watched.Salt) this[T.Extra_Salt] else of(value.nutrient!!)

    fun nova(group: Int): String = this[T.valueOf("Nova_$group")]

    fun amount(extra: Extra, value: Double): String = "${number(value, if (extra.unit == "g" && value < 1) 2 else 1)} ${extra.unit}"

    /** A portion in the unit of the package. */
    fun portion(product: Product, amount: Double = product.portion): String = "${number(amount, 1)} ${product.unit}"

    internal fun much(key: T, noun: String): String = elide(with(key, within(noun)))

    internal fun grams(value: Double, noun: String): String = elide("${number(value, if (value < 1) 2 else 1)} g ${if (language == "fr") "de " else ""}${within(noun)}")

    /** French writes "d’acides" and not "de acides". */
    private fun elide(text: String): String = if (language == "fr") text.replace(BEFORE_VOWEL, "d’") else text

    /** Names in a sentence, such as "milk, nuts and soy". */
    fun allergens(values: Collection<Allergen>): String = and(values.sorted().map { within(of(it)) })

    internal fun and(words: List<String>): String = if (words.size < 2) words.joinToString() else "${words.dropLast(1).joinToString()} ${this[T.And]} ${words.last()}"

    fun of(value: Nutrient) = named("Nutrient", value)
    fun of(value: EnergyAim) = named("Aim", value)
    fun of(value: TargetNote) = named("Note", value)
    fun of(value: Targets.ManualProblem) = named("Problem", value)
    fun of(value: Metric) = named("Metric", value)
    fun of(value: RecoveryBand) = named("Band", value)
    fun of(value: Confidence) = named("Confidence", value)
    fun of(value: RecoveryFactor) = named("Factor", value)
    fun of(value: LinkStrength) = named("Link", value)
    fun of(value: DataSource) = named("Source", value)
    fun of(value: CoachPermission) = named("Permission", value)
    fun of(value: CloudProblem) = named("Cloud", value)
    fun of(value: ServerProblem) = if (value == ServerProblem.Old) with(T.ServerProblem_Old, AdminBook.NEWEST_FILE) else named("ServerProblem", value)
    fun of(value: Nudge) = named("Nudge", value)
    fun of(value: ReportReason) = named("ReportReason", value)
    fun of(value: FeedbackKind) = named("Feedback", value)
    fun of(value: ChallengeMode) = named("Mode", value)

    fun of(value: Move): String = named("Move", value)

    /** A server that only knows repetitions counts the seconds of a plank as those, so its name has to say what the number is. */
    fun of(value: Move, measure: Measure): String = named("Move", value).let { if (value.seconds && measure == Measure.Reps) with(T.MoveInSeconds, it) else it }

    fun of(value: DecisionKind) = named("Decision", value)

    /** The same for the admin who decides, and what the person then reads when the admin writes nothing else. */
    fun choice(kind: DecisionKind) = named("AdminDo", kind)
    fun reason(kind: DecisionKind) = named("AdminSays", kind)

    fun name(member: Member): String = member.name ?: member.email ?: member.id

    fun about(member: Member): String = listOfNotNull(
        member.email.takeIf { member.name != null },
        listOfNotNull(
            this[T.AdminHelper].takeIf { member.helper },
            member.paused?.let { with(T.AdminPaused, dayOf(it)) },
            this[T.AdminUnconfirmed].takeIf { !member.confirmed },
            with(T.AdminSince, dayOf(member.since)),
        ).joinToString(" · "),
    ).joinToString("\n")

    /** Everything the server knows about somebody, line by line. */
    fun facts(member: Member): List<Pair<String, String>> = listOfNotNull(
        this[T.AdminDevices] to number(member.devices.toDouble()),
        this[T.AdminStored] to size(member.bytes),
        (this[T.AdminTimesReported] to number(member.reports.toDouble())).takeIf { member.name != null },
    )

    fun notes(member: Member): List<String> = listOfNotNull(
        this[T.AdminHelper].takeIf { member.helper },
        member.paused?.let { with(T.AdminPaused, dayOf(it)) },
        this[T.AdminUnconfirmed].takeIf { !member.confirmed },
        this[T.AdminUnder18].takeIf { member.minor == true },
        this[T.AdminNoFriends].takeIf { member.name == null },
        with(T.AdminSince, dayOf(member.since)),
        member.seen?.let { with(T.AdminSeen, dayOf(it)) },
        member.ways.takeIf { it.isNotEmpty() }?.let { ways -> with(T.AdminWays, ways.joinToString(", ") { if (it == "email") "e-mail" else it.replaceFirstChar(Char::uppercase) }) },
    )

    fun numbers(server: ServerNumbers): List<Pair<String, String>> = listOf(
        this[T.AdminCount_People] to number(server.people.toDouble()),
        this[T.AdminCount_Fresh] to number(server.fresh.toDouble()),
        this[T.AdminCount_Active] to number(server.active.toDouble()),
        this[T.AdminCount_Members] to number(server.members.toDouble()),
        this[T.AdminCount_Posts] to number(server.posts.toDouble()),
        this[T.Challenges] to number(server.challenges.toDouble()),
        this[T.AdminCount_Files] to "${number(server.files.toDouble())}, ${size(server.fileBytes)}",
        this[T.AdminCount_Data] to size(server.dataBytes),
    )

    private fun dayOf(at: String): String = dateLong(now.dayOf(Instant.parse(at).toEpochMilliseconds()))
    fun of(value: Measure) = named("Measure", value)
    fun of(value: VitalState) = named("VitalState", value)
    fun of(value: Phase) = named("Stage", value)
    fun of(value: Vital) = if (value == Vital.Variability) of(Metric.HeartRateVariability) else named("Vital", value)
    fun rule(measure: Measure) = named("MeasureNote", measure)
    fun of(value: PeriodState) = named("PeriodState", value)
    fun of(value: Period) = named("Period", value)
    fun of(value: BreakRule) = named("BreakRule", value)
    fun of(value: ProofRule) = named("ProofRule", value)
    fun of(value: BreakReason) = named("BreakReason", value)
    fun of(value: BreakState) = named("BreakState", value)
    fun of(value: ScoreState) = named("ScoreState", value)
    fun of(value: RecipeTrouble) = named("RecipeTrouble", value)
    fun of(value: ReactionKind) = named("Reaction", value)
    fun of(value: Reminder) = named("Reminder", value)
    fun message(value: Reminder) = named("ReminderText", value)
    fun about(value: CoachPermission) = named("Permission", value, "_Body")
    fun cues(value: MovementPattern): List<String> = named("Cue", value).split(" / ")

    /** Name of a day in a generated plan. */
    fun planDay(split: Split, index: Int): String {
        val names = when (split) {
            Split.FullBody -> listOf(T.Split_FullBody)
            Split.UpperLower -> listOf(T.Split_Upper, T.Split_Lower)
            Split.PushPullLegs -> listOf(T.Split_Push, T.Split_Pull, T.Split_Legs)
        }
        return with(names[index % names.size], ('A' + index / names.size).toString())
    }

    // Sentences

    fun set(entry: SetEntry): String = when {
        entry.weightKg != null && entry.reps != null -> "${number(entry.weightKg, 2)} × ${entry.reps}"
        entry.reps != null -> with(T.RepsCount, entry.reps)
        entry.seconds != null -> listOfNotNull(entry.weightKg?.takeIf { it > 0 }?.let(::kg), held(entry.seconds)).joinToString(" · ")
        entry.metres != null -> distance(entry.metres)
        else -> "–"
    }

    /** "45 s", or "2:30" when it takes longer. */
    fun held(seconds: Int): String = if (seconds < 120) "$seconds s" else clock(seconds)

    /** "40 × Push-ups" */
    fun done(work: ChallengeWork): String = if (work.timed) "${work.what} ${held(work.reps)}" else "${number(work.reps.toDouble())} × ${work.what}"

    /** "50 × Burpees" or "20 × Kettlebell swing · 16 kg" */
    fun done(extra: ExtraWork): String =
        (if (extra.timed) "${extra.name} ${held(extra.amount)}" else "${number(extra.amount.toDouble())} × ${extra.name}") + extra.kg?.let { " · ${kg(it)}" }.orEmpty()

    fun why(work: ChallengeWork): String = work.challenge?.let { with(T.ForChallengeNamed, it) } ?: this[T.ForChallenge]

    /** How long it took and how many sets, or which muscles when only those are known. */
    fun size(workout: Workout): String =
        listOfNotNull(duration(workout.minutes), if (workout.workingSets > 0) sets(workout.workingSets) else workout.muscles.takeIf { it.isNotEmpty() }?.let { m -> m.take(3).joinToString { within(of(it)) } }).joinToString(" · ")

    /** One row of the history, below its name. */
    fun about(logged: Logged): String {
        val workout = logged.workout ?: return listOfNotNull(relative(logged.day), logged.work?.let(::why)).joinToString(" · ")
        return "${relative(logged.day)} · ${size(workout)}"
    }

    /** A training of this app between the other activities: when, how long, how much and what it burned. */
    fun facts(workout: Workout): String {
        val energy = workout.energyKcal?.let { if (workout.energyEstimated) with(T.EnergyEstimated, number(it)) else kcal(it) }
        return listOfNotNull(relative(now.dayOf(workout.startedAtMs)), size(workout), energy).joinToString(" · ")
    }

    /** "3 × 8–12", "3 × 20–40 s" or "1 × 5:00–10:00". */
    fun plan(exercise: RoutineExercise): String {
        val (low, high) = exercise.reps
        val kg = exercise.kg
        if (low == high) return listOfNotNull("${exercise.sets} × ${if (exercise.timed == true) held(high) else "$high"}", kg?.let(::kg)).joinToString(" · ")
        if (exercise.timed != true) return with(T.SetsTimesReps, exercise.sets, low, high)
        return with(T.SetsTimesReps, exercise.sets, if (high < 120) low else clock(low), held(high))
    }

    fun plates(perSide: List<Double>, rest: Double): String {
        val list = if (perSide.isEmpty()) this[T.PlatesNone] else with(T.PlatesPerSide, perSide.groupBy { it }.entries.joinToString(" + ") { (kg, n) -> if (n.size > 1) "${n.size}×${number(kg, 2)}" else number(kg, 2) })
        return if (rest > 0.01) "$list. ${with(T.PlatesRest, number(rest, 2))}" else list
    }

    // The programme towards one goal

    fun of(value: Aim): String = this[
        when (value) {
            Aim.PullUps -> T.Move_PullUps
            Aim.PushUps -> T.Move_PushUps
            Aim.Plank -> T.Move_Plank
            Aim.Squats -> T.Move_Squats
            Aim.Weight -> T.AimWeight
        },
    ]

    /** "50 push-ups in a row", "Your first pull-up", "Plank for 3 min" or "Bench press: 100 kg". */
    fun name(programme: Programme): String = goal(programme.aim, programme.target, programme.name)

    fun goal(aim: Aim, target: Double, exercise: String): String = when (aim) {
        Aim.PullUps -> if (target < 2) this[T.AimFirstPullUp] else with(T.AimPullUps, target.roundToInt())
        Aim.PushUps -> with(T.AimPushUps, target.roundToInt())
        Aim.Squats -> with(T.AimSquats, target.roundToInt())
        Aim.Plank -> with(T.AimPlank, amount(aim, target))
        Aim.Weight -> "$exercise: ${kg(target)}"
    }

    /** "22", "45 s", "3 min" or "82,5 kg". */
    fun amount(aim: Aim, value: Double): String = when {
        aim == Aim.Weight -> kg(value)
        aim.seconds -> value.roundToInt().let { if (it >= 60 && it % 60 == 0) "${it / 60} min" else held(it) }
        else -> number(floor(value + 0.001))
    }

    /** What somebody should be able to do at the end of a week. Before the first one there is only the way there. */
    fun level(aim: Aim, week: GoalWeek): String = if (week.level < 1) this[T.AimGround] else amount(aim, week.level)

    /** "13 weeks, until about 26 March". */
    fun length(progress: GoalProgress): String = with(T.AimLength, progress.programme.weeks, dateLong(progress.ends))

    /** "Week 3 of 13". */
    fun week(progress: GoalProgress): String = with(T.AimWeekOf, progress.week, progress.programme.weeks)

    fun of(turn: ProgrammeTurn): String = this[
        when (turn) {
            ProgrammeTurn.Onward -> T.AimOnward
            ProgrammeTurn.Again -> T.AimAgain
            ProgrammeTurn.Easier -> T.AimEasier
            ProgrammeTurn.Ahead -> T.AimAhead
            ProgrammeTurn.Rested -> T.AimRested
        },
    ]

    /** What is on the list for one training. A test asks for as many as possible. */
    fun work(programme: Programme, step: ProgrammeStep): List<String> = step.work.mapIndexed { i, e -> "${e.name}, ${task(programme, step, i)}" }

    /** What one exercise of a training asks. */
    fun task(programme: Programme, step: ProgrammeStep, index: Int): String {
        val exercise = step.work[index]
        return if (!step.test || index > 0) plan(exercise) else if (programme.aim == Aim.Weight) kg(step.expected) else this[if (programme.aim.seconds) T.AimTestHold else T.AimTestMost]
    }

    /** How to ask what somebody can do now. */
    fun able(aim: Aim): String = this[if (aim == Aim.Weight) T.AimAbleWeight else if (aim.seconds) T.BestHeld else T.BestReps]

    /** What stands in the way of a goal, or null when nothing was filled in yet. */
    fun problem(aim: Aim, proposal: GoalProposal): String? = when (proposal.problem) {
        null, GoalProblem.Missing -> null
        GoalProblem.AlreadyThere -> this[T.AimAlreadyThere]
        GoalProblem.TooMuch -> this[T.AimTooMuch]
        GoalProblem.TooFar -> with(T.AimTooFar, amount(aim, proposal.reach ?: 0.0))
    }

    /** What somebody needs or should watch out for. */
    fun hints(programme: Programme): List<String> = buildList {
        if (programme.aim == Aim.PullUps) add(this@Texts[T.AimNeedsBar])
        if (programme.aim == Aim.Weight) add(this@Texts[T.AimSpotter])
        add(this@Texts[T.AimFollows])
    }

    /** "42" or "1:35", large on the page of a record. */
    fun score(move: Move, value: Int): String = if (move.seconds) clock(value) else number(value.toDouble(), 0)

    /** "100 kg", or "80 kg × 5". */
    fun lift(kg: Double, reps: Int): String = if (reps == 1) kg(kg) else "${kg(kg)} × $reps"

    /** What a lift of a few repetitions says about one. */
    fun oneRep(mark: LiftMark): String? = mark.estimatedMax?.let { with(T.LiftEstimate, kg(round(it * 2) / 2)) }

    fun attempt(attempt: Attempt): String = "${of(attempt.move)} ${if (attempt.move.seconds) held(attempt.value) else with(T.RepsCount, attempt.value)}"

    fun record(record: PersonalRecord): String = recordValue(record.kind, record.value)
    fun recordBefore(record: PersonalRecord): String? = record.previous?.let { with(T.RecordWas, recordValue(record.kind, it)) }

    private fun recordValue(kind: RecordKind, value: Double): String = when (kind) {
        RecordKind.HeaviestWeight, RecordKind.EstimatedMax -> "${number(value, 1)} kg"
        RecordKind.MostReps -> with(T.RepsCount, value.roundToInt())
        RecordKind.LongestHold -> held(value.roundToInt())
    }

    fun value(part: RecoveryPart): String = partValue(part.factor, part.value)
    fun usual(part: RecoveryPart): String? = part.usual?.let {
        when (part.factor) {
            RecoveryFactor.Sleep -> with(T.GoalValue, partValue(part.factor, it))
            RecoveryFactor.CheckIn, RecoveryFactor.TrainingLoad -> null
            else -> with(T.UsualValue, partValue(part.factor, it))
        }
    }

    private fun partValue(factor: RecoveryFactor, value: Double): String = when (factor) {
        RecoveryFactor.Sleep -> duration(value.roundToInt())
        RecoveryFactor.HeartRateVariability -> metric(Metric.HeartRateVariability, value)
        RecoveryFactor.RestingHeartRate -> metric(Metric.RestingHeartRate, value)
        RecoveryFactor.TrainingLoad -> percent(value * 100)
        RecoveryFactor.CheckIn -> "${number(value, 1)}/5"
    }

    fun title(insight: Insight): String {
        val fact = insight.facts.firstOrNull()
        return when (insight.kind) {
            InsightKind.Stalled -> with(T.Insight_Stalled, fact?.name ?: "")
            InsightKind.MuscleBehind -> with(T.Insight_MuscleBehind, of(Muscle.valueOf(fact?.name ?: Muscle.Abs.name)))
            InsightKind.Together -> fact?.pattern?.let(::title) ?: this[T.Insight_Together]
            InsightKind.OnARoll -> with(T.Insight_OnARoll, (fact?.value ?: 0.0).roundToInt())
            else -> named("Insight", insight.kind)
        }
    }

    fun body(insight: Insight): String = named("Insight", insight.kind, "_Body")

    fun label(fact: Fact): String = fact.pattern?.let { side(it, fact.label == "pattern_high") } ?: T.valueOf("Fact_${fact.label}").let { if (it == T.Fact_next_weight) fact.name else this[it] }

    fun value(fact: Fact): String = when (fact.amount) {
        Amount.Five -> "${number(fact.value, 1)}/5"
        Amount.Minutes -> duration(fact.value.roundToInt())
        Amount.Kilograms -> kg(fact.value)
        Amount.Grams -> "${number(fact.value)} g"
        Amount.Kilocalories -> kcal(fact.value)
        Amount.Count -> number(fact.value, 1)
        Amount.Percent -> percent(fact.value)
        Amount.Score -> "${number(fact.value)}/100"
        Amount.Name -> of(LinkStrength.valueOf(fact.name))
    }

    fun change(change: ProposedChange): String = when (change) {
        is ProposedChange.NewTarget -> with(T.ProposalEnergy, change.before.energyKcal ?: 0, change.after.energyKcal ?: 0)
        is ProposedChange.NewRoutine -> {
            val grown = change.after.exercises.firstOrNull { after -> change.before.exercises.any { it.id == after.id && it.sets < after.sets } }
            with(T.ProposalSet, grown?.name ?: "", change.after.name)
        }
    }

    companion object {
        val SUPPORTED = listOf("en", "nl", "fr", "de")
        val ownNames = mapOf("en" to "English", "nl" to "Nederlands", "fr" to "Français", "de" to "Deutsch")
        private val BEFORE_VOWEL = Regex("\\bde (?=[aeiouyàâéèêëîïôûœ])")

        /** Such as "Gesättigtes Fett", which starts with a small letter inside a sentence. */
        private val GERMAN_ADJECTIVE = Regex("^\\p{Lu}\\p{L}*(?:es|er) \\p{Lu}")
        private val GROUPS = mapOf("en" to ",", "nl" to ".", "fr" to "\u202F", "de" to ".")
    }
}
