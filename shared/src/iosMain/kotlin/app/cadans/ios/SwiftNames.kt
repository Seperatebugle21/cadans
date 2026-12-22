package app.cadans.ios

import app.cadans.app.HealthBook
import app.cadans.app.Reminder
import app.cadans.health.Confidence
import app.cadans.health.LinkStrength
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryFactor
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
import app.cadans.model.GoalType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.SetKind
import app.cadans.nutrition.TargetNote
import app.cadans.nutrition.Targets
import app.cadans.sync.CloudProblem
import app.cadans.text.Texts
import app.cadans.training.ProgressStep
import app.cadans.training.RecordKind
import app.cadans.training.VolumeVerdict

/**
 * One name for all the `of` functions of [Texts]. Kotlin tells them apart by type, but in Swift
 * they would be called `of(value:)`, `of(value_:)`, `of(value__:)` and so on.
 */
fun Texts.name(value: Enum<*>): String = when (value) {
    is GoalType -> of(value)
    is Experience -> of(value)
    is EnergySex -> of(value)
    is ActivityLevel -> of(value)
    is Equipment -> of(value)
    is ActivityType -> of(value)
    is Muscle -> of(value)
    is HomeCard -> of(value)
    is SetKind -> of(value)
    is RecordKind -> of(value)
    is VolumeVerdict -> of(value)
    is ProgressStep -> of(value)
    is Meal -> of(value)
    is FoodSource -> of(value)
    is Nutrient -> of(value)
    is EnergyAim -> of(value)
    is TargetNote -> of(value)
    is Targets.ManualProblem -> of(value)
    is Metric -> of(value)
    is RecoveryBand -> of(value)
    is Confidence -> of(value)
    is RecoveryFactor -> of(value)
    is LinkStrength -> of(value)
    is DataSource -> of(value)
    is CoachPermission -> of(value)
    is CloudProblem -> of(value)
    is Reminder -> of(value)
    else -> error("No text for $value")
}

fun HealthBook.isSensible(metric: Metric, value: Double): Boolean = value in sensible(metric)
