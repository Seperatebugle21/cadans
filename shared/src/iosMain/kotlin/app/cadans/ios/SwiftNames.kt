package app.cadans.ios

import app.cadans.app.AppCore
import app.cadans.app.CoachStep
import app.cadans.app.HealthBook
import app.cadans.app.Measured
import app.cadans.app.MilestoneBook
import app.cadans.app.RecipeTrouble
import app.cadans.app.Reminder
import app.cadans.app.ReportGroup
import app.cadans.app.ReportKind
import app.cadans.app.SocialBook
import app.cadans.app.Span
import app.cadans.app.WeekPart
import app.cadans.coach.Diet
import app.cadans.coach.Topic
import app.cadans.health.Confidence
import app.cadans.health.LinkStrength
import app.cadans.health.PatternKind
import app.cadans.health.Phase
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryFactor
import app.cadans.health.Vital
import app.cadans.home.HomeCard
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.DataSource
import app.cadans.model.EnergyAim
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.FoodSource
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.MilestoneKind
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Repeat
import app.cadans.model.SetKind
import app.cadans.model.Spot
import app.cadans.nutrition.PlateNumbers
import app.cadans.nutrition.PlateSize
import app.cadans.nutrition.TargetNote
import app.cadans.nutrition.Targets
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.product.Allergen
import app.cadans.product.Judged
import app.cadans.product.ProductAsk
import app.cadans.session.SessionKind
import app.cadans.session.Side
import app.cadans.social.BreakReason
import app.cadans.social.BreakRule
import app.cadans.social.BreakState
import app.cadans.social.ChallengeMode
import app.cadans.social.DecisionKind
import app.cadans.social.FeedbackKind
import app.cadans.social.Measure
import app.cadans.social.MediaFile
import app.cadans.social.Move
import app.cadans.social.Nudge
import app.cadans.social.Period
import app.cadans.social.PeriodState
import app.cadans.social.ProofRule
import app.cadans.social.ReactionKind
import app.cadans.social.ReportReason
import app.cadans.social.ScoreState
import app.cadans.social.ServerProblem
import app.cadans.sync.CloudDevice
import app.cadans.sync.CloudProblem
import app.cadans.text.Texts
import app.cadans.text.of
import app.cadans.training.Aim
import app.cadans.training.MuscleFocus
import app.cadans.training.PlanIntensity
import app.cadans.training.PlannedState
import app.cadans.training.ProgrammeTurn
import app.cadans.training.ProgressStep
import app.cadans.training.Readiness
import app.cadans.training.RecordKind
import app.cadans.training.Strength
import app.cadans.training.VolumeVerdict
import app.cadans.training.WorkLevel
import app.cadans.training.WorkoutSteps
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import kotlinx.datetime.LocalDate
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy
import kotlin.time.Instant

/**
 * One name for all the `of` functions of [Texts]. Kotlin tells them apart by type, but in Swift
 * they would be called `of(value:)`, `of(value_:)`, `of(value__:)` and so on.
 */
fun Texts.name(value: Any): String = when (value) {
    is GoalType -> of(value)
    is Experience -> of(value)
    is EnergySex -> of(value)
    is ActivityLevel -> of(value)
    is Equipment -> of(value)
    is ActivityType -> of(value)
    is Muscle -> of(value)
    is Readiness -> of(value)
    is SessionKind -> of(value)
    is Side -> of(value)
    is HomeCard -> of(value)
    is SetKind -> of(value)
    is RecordKind -> of(value)
    is VolumeVerdict -> of(value)
    is ProgressStep -> of(value)
    is Meal -> of(value)
    is FoodSource -> of(value)
    is PlateSize -> of(value)
    is Nutrient -> of(value)
    is EnergyAim -> of(value)
    is TargetNote -> of(value)
    is Targets.ManualProblem -> of(value)
    is Metric -> of(value)
    is RecoveryBand -> of(value)
    is Confidence -> of(value)
    is RecoveryFactor -> of(value)
    is LinkStrength -> of(value)
    is PatternKind -> of(value)
    is WeekPart -> of(value)
    is DataSource -> of(value)
    is CoachPermission -> of(value)
    is CloudProblem -> of(value)
    is ServerProblem -> of(value)
    is Nudge -> of(value)
    is ReportReason -> of(value)
    is FeedbackKind -> of(value)
    is ChallengeMode -> of(value)
    is DecisionKind -> of(value)
    is Measure -> of(value)
    is PeriodState -> of(value)
    is Period -> of(value)
    is BreakRule -> of(value)
    is ProofRule -> of(value)
    is BreakReason -> of(value)
    is BreakState -> of(value)
    is ScoreState -> of(value)
    is RecipeTrouble -> of(value)
    is ReactionKind -> of(value)
    is Reminder -> of(value)
    is ReportGroup -> of(value)
    is ReportKind -> of(value)
    is MilestoneKind -> of(value)
    is MilestoneBook.Problem -> of(value)
    is Topic -> of(value)
    is CoachStep -> of(value)
    is Repeat -> of(value)
    is PlannedState -> of(value)
    is Allergen -> of(value)
    is Diet -> of(value)
    is MuscleFocus -> of(value)
    is PlanIntensity -> of(value)
    is Judged -> of(value)
    is ProductAsk -> of(value)
    is Phase -> of(value)
    is Vital -> of(value)
    is Move -> of(value)
    is Aim -> of(value)
    is ProgrammeTurn -> of(value)
    is Span -> of(value)
    is Measured -> of(value)
    is Spot -> of(value)
    is WorkLevel -> of(value)
    else -> error("No text for $value")
}

fun emptyAnswers(): OnboardingAnswers = OnboardingAnswers()

fun goal(type: GoalType): Goal = Goal(type)

fun HealthBook.isSensible(metric: Metric, value: Double): Boolean = value in sensible(metric)

/** The plates on each side of a bar of 20 kg, the heaviest first. */
fun WorkoutSteps.platesPerSide(totalKg: Double): List<Double> = Strength.plates(totalKg).first

/** Which plates go on each side of a 20 kg bar. */
fun Texts.barHint(totalKg: Double): String = Strength.plates(totalKg).let { (plates, rest) -> plates(plates, rest) }

fun AppCore.dayOf(epochMs: Long): LocalDate = store.now.dayOf(epochMs)

/** The moment a device was last seen, from the text the server sends. */
fun CloudDevice.lastSeenDay(core: AppCore): LocalDate? = lastSeen?.let { core.store.now.dayOf(Instant.parse(it).toEpochMilliseconds()) }

/** Copies the file in one go. Byte for byte from Swift, a video would take seconds. */
@OptIn(ExperimentalForeignApi::class)
fun mediaFile(data: NSData, video: Boolean, width: Int, height: Int): MediaFile {
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    return MediaFile(bytes, video, width, height)
}

/** The numbers from Core ML, copied in one go. */
fun plateNumbers(present: NSData, here: NSData, weight: NSData, middle: NSData, food: NSData, mass: NSData, rich: NSData): PlateNumbers =
    PlateNumbers(present.floats(), here.floats(), weight.floats(), middle.floats(), food.floats(), mass.floats(), rich.floats())

@OptIn(ExperimentalForeignApi::class)
private fun NSData.floats(): FloatArray {
    val numbers = FloatArray(length.toInt() / Float.SIZE_BYTES)
    if (numbers.isNotEmpty()) numbers.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return numbers
}

fun MediaFile.asData(): NSData = bytes.toData()

@Throws(Exception::class)
suspend fun SocialBook.photoData(media: String): NSData = photo(media).toData()

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toData(): NSData = memScoped { NSData.create(bytes = allocArrayOf(this@toData), length = size.toULong()) }
