package app.cadans.app

import app.cadans.model.Activity
import app.cadans.model.Experience
import app.cadans.model.Guide
import app.cadans.model.Muscle
import app.cadans.model.Workout
import app.cadans.session.CueKind
import app.cadans.session.Session
import app.cadans.session.SessionCue
import app.cadans.session.SessionKind
import app.cadans.session.SessionMaker
import app.cadans.session.Side
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.Drawing

/** Sessions that lead somebody from one exercise to the next, such as ten minutes of yoga. */
class SessionBook internal constructor(private val store: RecordStore, private val profiles: ProfileBook, private val training: TrainingBook, private val health: HealthBook, private val texts: () -> Texts) {
    private var turns = 0

    /** The length that somebody chose the last time, when this kind has it. */
    fun usualMinutes(kind: SessionKind): Int = store.setting(MINUTES)?.toIntOrNull()?.takeIf { it in kind.minutes } ?: kind.minutes[1]

    // Another one every day, and the same one while somebody looks at it.
    fun make(kind: SessionKind, minutes: Int = usualMinutes(kind)): Session = make(kind, minutes, store.now.today().toEpochDays().toInt() + turns)

    /** The same turn always gives the same exercises. */
    fun make(kind: SessionKind, minutes: Int, turn: Int): Session = SessionMaker(profiles.profile()?.experience ?: Experience.Beginner, training::exercise).make(kind, minutes, turn)

    /** The exercise that stands for a kind on its card. */
    fun cover(kind: SessionKind): Drawing? = training.exercise(kind.cover)?.let(training::drawing)

    /** The same length with other exercises. */
    fun other(session: Session): Session {
        // With few choices two turns can give the same row.
        repeat(8) {
            turns++
            make(session.kind, session.minutes).takeIf { it.steps != session.steps }?.let { return it }
        }
        return session
    }

    fun ofLength(session: Session, minutes: Int): Session {
        store.putSetting(MINUTES, "$minutes")
        return make(session.kind, minutes, session.turn)
    }

    fun guide(session: Session, index: Int): Guide? = training.guide(session.steps[index].exercise, brief = true)

    /** What the voice says, or null for a moment that only has a sound. */
    fun spoken(session: Session, cue: SessionCue): String? {
        val t = texts()
        return when (cue.kind) {
            CueKind.Announce -> {
                val step = session.steps[cue.index]
                if (step.side == Side.Second) "${t[T.Side_Second]}." else listOfNotNull("${step.exercise.name}.", guide(session, cue.index)?.how).joinToString(" ")
            }
            CueKind.Done -> t[T.Session_Done]
            else -> null
        }
    }

    /** Keeps what was done as an activity. Null when it was less than a minute. */
    fun finish(session: Session, elapsedMs: Long, startedAtMs: Long): Activity? {
        val minutes = (elapsedMs.coerceAtMost(session.seconds * 1000L) / 60_000.0).let { if (it < 1) return null else kotlin.math.round(it).toInt() }
        return health.addActivity(session.kind.activity, store.now.dayOf(startedAtMs), startedAtMs, minutes, null, null, texts().of(session.kind))
    }

    /** The stretching that suits a workout: for the legs, for the upper body, or for everything. */
    fun after(workout: Workout): SessionKind {
        val sets = workout.exercises.flatMap { e -> training.exercise(e.exerciseId)?.primary.orEmpty().map { it to e.sets.count { set -> set.countsAsWork } } }
        val all = sets.sumOf { it.second }
        if (all == 0) return SessionKind.StretchAll
        val legs = sets.filter { it.first in LEGS }.sumOf { it.second }.toDouble() / all
        return if (legs >= 0.65) SessionKind.StretchLegs else if (legs <= 0.35) SessionKind.StretchUpper else SessionKind.StretchAll
    }

    private companion object {
        const val MINUTES = "session_minutes"
        val LEGS = setOf(Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Calves, Muscle.Adductors, Muscle.Abductors)
    }
}
