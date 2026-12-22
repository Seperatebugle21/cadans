package app.cadans.app

import app.cadans.store.RecordStore
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

enum class Reminder(val defaultMinute: Int) { CheckIn(8 * 60), Water(15 * 60), Training(17 * 60), Food(20 * 60), Bedtime(22 * 60), Week(19 * 60) }

/** Reminder times belong to this device and are not synced, because a tablet should not also ring. */
class ReminderBook internal constructor(
    private val store: RecordStore,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
) {
    /** Minutes after midnight, or null when switched off. */
    fun time(kind: Reminder): Int? = store.setting("reminder_${kind.name}")?.toIntOrNull()

    fun set(kind: Reminder, minuteOfDay: Int?) {
        require(minuteOfDay == null || minuteOfDay in 0 until 24 * 60) { "Not a time" }
        store.putSetting("reminder_${kind.name}", minuteOfDay?.toString())
    }

    /** The look back at the week comes on Sunday, the others every day. */
    fun falls(kind: Reminder, day: LocalDate): Boolean = kind != Reminder.Week || day.dayOfWeek == DayOfWeek.SUNDAY

    /** A reminder for something that is already done today is only noise. */
    fun due(kind: Reminder): Boolean {
        if (time(kind) == null) return false
        val today = store.now.today()
        if (!falls(kind, today)) return false
        return when (kind) {
            Reminder.CheckIn -> health.checkIn(today) == null
            Reminder.Training -> training.activeWorkout() == null && today !in training.trainedDays(today, today)
            Reminder.Food -> nutrition.logs(today).isEmpty()
            Reminder.Water -> nutrition.water(today) < profiles.target().waterMl
            Reminder.Bedtime, Reminder.Week -> true
        }
    }
}
