package app.cadans.app

import app.cadans.model.Routine
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

enum class Reminder(val defaultMinute: Int) { CheckIn(8 * 60), Water(15 * 60), Training(17 * 60), Food(20 * 60), Bedtime(22 * 60), Week(19 * 60), Challenge(19 * 60 + 30) }

/** Reminder times belong to this device and are not synced, because a tablet should not also ring. */
class ReminderBook internal constructor(
    private val store: RecordStore,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
    private val challenges: (LocalDate) -> List<DayChallenge>,
) {
    /** Minutes after midnight, or null when switched off. Who joins a challenge asked for it, so that one is on until somebody switches it off. */
    fun time(kind: Reminder): Int? = store.setting("reminder_${kind.name}").let { if (it == null && kind == Reminder.Challenge) kind.defaultMinute else it?.toIntOrNull() }

    fun set(kind: Reminder, minuteOfDay: Int?) {
        require(minuteOfDay == null || minuteOfDay in 0 until 24 * 60) { "Not a time" }
        store.putSetting("reminder_${kind.name}", minuteOfDay?.toString() ?: OFF.takeIf { kind == Reminder.Challenge })
    }

    /** A good moment to start with. For training that is an hour after somebody usually begins. */
    fun suggested(kind: Reminder): Int = (if (kind == Reminder.Training) training.usualMinute() else null) ?: kind.defaultMinute

    /** The look back at the week comes on Sunday, training on the planned days, and the others every day. */
    @Throws(Exception::class)
    fun falls(kind: Reminder, day: LocalDate): Boolean = when (kind) {
        Reminder.Week -> day.dayOfWeek == DayOfWeek.SUNDAY
        Reminder.Training -> !training.hasSchedule() || training.waiting(day).isNotEmpty()
        Reminder.Challenge -> asked(day).isNotEmpty()
        else -> true
    }

    /** The challenges that ask something on [day]. Once somebody did a part of a goal of more days, the rest can wait. */
    private fun asked(day: LocalDate) = challenges(day).filter { it.waits }

    /** What the reminder says on [day]. It names the training or the challenges that are still open. */
    @Throws(Exception::class)
    fun message(kind: Reminder, day: LocalDate, texts: Texts): String {
        if (kind == Reminder.Challenge) return texts.with(T.ReminderText_Challenge, asked(day).joinToString(", ") { texts.title(it.challenge) })
        val names = if (kind == Reminder.Training) training.waiting(day).map(Routine::name) else emptyList()
        return if (names.isEmpty()) texts.message(kind) else texts.with(T.ReminderText_Planned, names.joinToString(" + "))
    }

    /** A reminder for something that is already done today is only noise. */
    @Throws(Exception::class)
    fun due(kind: Reminder): Boolean {
        if (time(kind) == null) return false
        val today = store.now.today()
        if (!falls(kind, today)) return false
        return when (kind) {
            Reminder.CheckIn -> health.checkIn(today) == null
            // With days of its own the plan decides, and [falls] already looked at that.
            Reminder.Training -> training.activeWorkout() == null && (training.hasSchedule() || today !in training.trainedDays(today, today))
            Reminder.Food -> nutrition.logs(today).isEmpty()
            Reminder.Water -> nutrition.water(today) < profiles.target().waterMl
            Reminder.Bedtime, Reminder.Week, Reminder.Challenge -> true
        }
    }

    private companion object {
        const val OFF = "off"
    }
}
