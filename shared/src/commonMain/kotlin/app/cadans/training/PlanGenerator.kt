package app.cadans.training

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.GoalType
import app.cadans.model.MovementPattern
import app.cadans.model.MovementPattern.Core
import app.cadans.model.MovementPattern.Hinge
import app.cadans.model.MovementPattern.Lunge
import app.cadans.model.MovementPattern.PullHorizontal
import app.cadans.model.MovementPattern.PullVertical
import app.cadans.model.MovementPattern.PushHorizontal
import app.cadans.model.MovementPattern.PushVertical
import app.cadans.model.MovementPattern.Squat
import app.cadans.model.Muscle
import app.cadans.model.Profile
import app.cadans.model.RepRange
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import kotlinx.datetime.LocalDate

enum class Split { FullBody, UpperLower, PushPullLegs }

data class TrainingPlan(val split: Split, val routines: List<Routine>)

/** One place in a session, filled with the best exercise the user has equipment for. */
private data class Slot(val pattern: MovementPattern? = null, val muscle: Muscle? = null)

/**
 * Builds a plan from templates and the exercise library. It is a set of rules, not a language
 * model, so the same answers always give the same plan and every choice can be explained.
 */
class PlanGenerator(private val library: List<Pair<Exercise, Int>>, private val newId: () -> String) {

    fun generate(profile: Profile, today: LocalDate, planName: String, dayNames: (Split, Int) -> String): TrainingPlan {
        val days = profile.trainingDaysPerWeek.coerceIn(1, 6)
        val split = when {
            days <= 3 || profile.experience == Experience.Beginner -> Split.FullBody
            days == 4 || days == 5 -> Split.UpperLower
            else -> Split.PushPullLegs
        }
        val templates = templates(split)
        // With more training days than templates, the user simply cycles through the same routines.
        val count = minOf(days, templates.size)
        val used = mutableSetOf<String>()
        val scheme = scheme(profile, today)
        val routines = (0 until count).map { index ->
            val picked = mutableListOf<RoutineExercise>()
            val limit = exercisesFor(profile.sessionMinutes)
            for ((position, slot) in templates[index].withIndex()) {
                if (picked.size >= limit) break
                val taken = picked.map { it.exerciseId }.toSet()
                val exercise = pick(slot, profile, avoid = used, taken = taken) ?: continue
                used += exercise.id
                picked += scheme(newId(), exercise, position)
            }
            Routine(newId(), dayNames(split, index), planName, index, picked)
        }
        return TrainingPlan(split, routines.filter { it.exercises.isNotEmpty() })
    }

    private fun exercisesFor(minutes: Int): Int = when {
        minutes <= 30 -> 4
        minutes <= 45 -> 5
        minutes <= 60 -> 6
        minutes <= 75 -> 7
        else -> 8
    }

    private fun pick(slot: Slot, profile: Profile, avoid: Set<String>, taken: Set<String>): Exercise? {
        val fits = library.asSequence()
            .filter { (e, rank) -> rank > 0 && e.id !in taken }
            .filter { (e, _) -> e.fits(profile.equipment, profile.experience) }
            .filter { (e, _) ->
                if (slot.pattern != null) e.movement == slot.pattern
                else slot.muscle in e.primary && e.movement == MovementPattern.Isolation
            }
        // Something not used on another day first, then real load over body weight, then the curated rank.
        return fits.sortedWith(
            compareBy<Pair<Exercise, Int>>({ it.first.id in avoid }, { preference(it.first.equipment, profile.experience) }, { it.second }, { it.first.id }),
        ).firstOrNull()?.first
    }

    private fun scheme(profile: Profile, today: LocalDate): (String, Exercise, Int) -> RoutineExercise {
        val main = profile.goals.firstOrNull()?.type ?: GoalType.GeneralHealth
        // Heavy low-rep work is left out for minors and beginners until technique is settled.
        val heavy = main == GoalType.GetStronger && profile.experience != Experience.Beginner && !profile.ageBandOn(today).isMinor
        return { id, e, position ->
            val core = e.movement == Core
            val reps = when {
                e.timed -> Holds.range(e.seconds)
                core -> RepRange(8, 15)
                heavy && position < 2 && e.compound -> RepRange(3, 6)
                e.compound && position < 3 -> RepRange(6, 10)
                e.compound -> RepRange(8, 12)
                else -> RepRange(10, 15)
            }
            val sets = when {
                profile.experience == Experience.Beginner -> if (e.compound) 3 else 2
                heavy && position < 2 && e.compound -> 4
                else -> 3
            }
            val rest = when {
                !e.timed && reps.high <= 6 -> 180
                e.compound -> 120
                else -> 75
            }
            RoutineExercise(id, e.id, e.name, sets, reps, rest, timed = e.timed)
        }
    }

    private fun templates(split: Split): List<List<Slot>> = when (split) {
        Split.FullBody -> listOf(
            slots(Squat, PushHorizontal, PullHorizontal, Hinge, PushVertical, Core, Muscle.Biceps, Muscle.Triceps),
            slots(Hinge, PushVertical, PullVertical, Lunge, PushHorizontal, Core, Muscle.Shoulders, Muscle.Calves),
            slots(Lunge, PushHorizontal, PullHorizontal, Squat, PullVertical, Core, Muscle.Triceps, Muscle.Biceps),
        )
        Split.UpperLower -> listOf(
            slots(PushHorizontal, PullHorizontal, PushVertical, PullVertical, Muscle.Biceps, Muscle.Triceps, Muscle.Shoulders),
            slots(Squat, Hinge, Lunge, Muscle.Hamstrings, Muscle.Calves, Core, Muscle.Quads),
            slots(PushVertical, PullVertical, PushHorizontal, PullHorizontal, Muscle.Shoulders, Muscle.Biceps, Muscle.Triceps),
            slots(Hinge, Squat, Lunge, Muscle.Quads, Muscle.Calves, Core, Muscle.Hamstrings),
            slots(PushHorizontal, PullVertical, Squat, Hinge, Core, Muscle.Shoulders),
        )
        Split.PushPullLegs -> listOf(
            slots(PushHorizontal, PushVertical, PushHorizontal, Muscle.Shoulders, Muscle.Triceps, Muscle.Triceps),
            slots(PullVertical, PullHorizontal, PullHorizontal, Muscle.Biceps, Muscle.Biceps, Core),
            slots(Squat, Hinge, Lunge, Muscle.Hamstrings, Muscle.Calves, Core),
            slots(PushVertical, PushHorizontal, PushHorizontal, Muscle.Shoulders, Muscle.Triceps, Muscle.Triceps),
            slots(PullHorizontal, PullVertical, PullVertical, Muscle.Biceps, Muscle.Biceps, Core),
            slots(Hinge, Squat, Lunge, Muscle.Quads, Muscle.Calves, Core),
        )
    }

    private fun slots(vararg parts: Any): List<Slot> = parts.map {
        if (it is MovementPattern) Slot(pattern = it) else Slot(muscle = it as Muscle)
    }
}

/** What to reach for first. Machines and dumbbells are easier to learn than a barbell. */
internal fun preference(equipment: Equipment?, experience: Experience): Int {
    val order = if (experience == Experience.Beginner) {
        listOf(Equipment.Machine, Equipment.Dumbbell, Equipment.Cable, Equipment.PullUpBar, Equipment.Kettlebell, Equipment.Barbell, Equipment.Bands)
    } else {
        listOf(Equipment.Barbell, Equipment.PullUpBar, Equipment.Dumbbell, Equipment.Cable, Equipment.Machine, Equipment.Kettlebell, Equipment.Bands)
    }
    return order.indexOf(equipment).let { if (it < 0) order.size else it }
}

/** Whether somebody with this experience can do it with what they have. Body weight is always there. */
internal fun Exercise.fits(equipment: Set<Equipment>, experience: Experience): Boolean =
    (this.equipment == null || this.equipment == Equipment.Bodyweight || this.equipment in equipment) && (level <= experience || level == Experience.Beginner)
