package app.cadans.text

import app.cadans.training.MuscleFocus
import app.cadans.training.PlanIntensity
import app.cadans.training.PlanNote
import app.cadans.training.PlanProposal
import app.cadans.training.PlanSession

fun Texts.of(value: MuscleFocus): String = if (value == MuscleFocus.Back) this[T.FocusBack] else of(value.muscles.first())

/** What one session trains, such as "Upper body A" or "Chest, triceps". */
internal fun Texts.planDay(focus: List<MuscleFocus>, split: Int, letter: String): String {
    val legs = listOf(MuscleFocus.Quads, MuscleFocus.Hamstrings, MuscleFocus.Glutes, MuscleFocus.Calves)
    val push = listOf(MuscleFocus.Chest, MuscleFocus.Shoulders, MuscleFocus.Triceps)
    val pull = listOf(MuscleFocus.Back, MuscleFocus.Biceps)
    val core = focus - MuscleFocus.Core
    val key = when {
        focus.size == MuscleFocus.entries.size -> T.Split_FullBody
        core.size == 9 -> T.Split_FullBody
        core.toSet() == (push + pull).toSet() -> T.Split_Upper
        core.toSet() == legs.toSet() -> if (split == 2) T.Split_Lower else T.Split_Legs
        core.toSet() == push.toSet() -> T.Split_Push
        core.toSet() == pull.toSet() && split > 1 -> T.Split_Pull
        else -> null
    }
    if (key != null) return with(key, letter).trim()
    val names = focus.mapIndexed { index, one -> of(one).let { if (index == 0) it else within(it) } }
    val shown = if (names.size > 3) names.take(2).joinToString() + " +${names.size - 2}" else names.joinToString()
    return "$shown $letter".trim()
}

fun Texts.of(value: PlanIntensity): String = this[T.valueOf("Intensity_${value.name}")]

/** What this way of training comes down to. */
fun Texts.effort(value: PlanIntensity): String = this[T.valueOf("Intensity_${value.name}_Body")]

/** What somebody should know about it. Without [fixedDays] the days do not matter. */
fun Texts.notes(proposal: PlanProposal, fixedDays: Boolean): List<String> =
    proposal.notes.filter { fixedDays || (it !is PlanNote.NoRest && it !is PlanNote.Busy) }.map { of(it) }

/** "Monday, about 55 min" */
fun Texts.about(session: PlanSession, fixedDays: Boolean): String =
    with(T.PlanMinutes, session.minutes).let { if (fixedDays) "${weekday(session.weekday)}, $it" else it }.replaceFirstChar { it.uppercase() }

internal fun Texts.of(note: PlanNote): String = when (note) {
    is PlanNote.FewerDays -> with(T.PlanNote_FewerDays, note.days)
    PlanNote.Careful -> this[T.PlanNote_Careful]
    PlanNote.Enough -> this[T.PlanNote_Enough]
    PlanNote.NoMoreExercises -> this[T.PlanNote_NoMoreExercises]
    is PlanNote.Along -> with(T.PlanNote_Along, and(note.focus.map { within(of(it)) }))
    is PlanNote.NoTime -> with(T.PlanNote_NoTime, and(note.focus.map { within(of(it)) }))
    is PlanNote.NoRest -> with(T.PlanNote_NoRest, and(note.days.map { weekday(it) }))
    is PlanNote.Busy -> with(T.PlanNote_Busy, weekday(note.day), note.names.joinToString())
}

/** Why these days, for the days that the app picked itself. */
fun Texts.daysWhy(proposal: PlanProposal): String = this[if (proposal.usual) T.PlanDaysUsual else T.PlanDaysSpread]
