package app.cadans.store

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/** The only source of time in the core, so tests can move the clock. */
interface Now {
    fun ms(): Long
    fun zone(): TimeZone

    fun today(): LocalDate = dayOf(ms())
    fun dayOf(epochMs: Long): LocalDate = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone()).date
    fun minuteOfDay(epochMs: Long): Int = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone()).let { it.hour * 60 + it.minute }
    fun startOf(day: LocalDate): Long = day.atStartOfDayIn(zone()).toEpochMilliseconds()

    /** The moment the clock shows [minuteOfDay] on [day], also on days when the clock changes. */
    fun at(day: LocalDate, minuteOfDay: Int): Long = day.atTime(minuteOfDay / 60, minuteOfDay % 60).toInstant(zone()).toEpochMilliseconds()
}

object SystemNow : Now {
    override fun ms(): Long = Clock.System.now().toEpochMilliseconds()
    override fun zone(): TimeZone = TimeZone.currentSystemDefault()
}

/** Date helpers with plain names, mainly for Swift. */
object Days {
    fun parse(iso: String): LocalDate = LocalDate.parse(iso)
    fun of(year: Int, month: Int, day: Int): LocalDate = LocalDate(year, month, day)
    fun shift(day: LocalDate, days: Int): LocalDate = day.plus(days, DateTimeUnit.DAY)
    fun startOfWeek(day: LocalDate): LocalDate = day.minus(day.dayOfWeek.ordinal, DateTimeUnit.DAY)
    fun iso(day: LocalDate): String = day.toString()
    fun month(day: LocalDate): Int = day.month.number
}

/**
 * Hybrid logical clock. Text values sort by age, and a change made after seeing another device's
 * change always sorts later, even when the wall clocks of the two devices disagree.
 */
class HybridClock(private val now: Now, private val node: String, last: String? = null) {
    private var ms = 0L
    private var count = 0

    init {
        require(node.length == NODE_LENGTH) { "Node id must have $NODE_LENGTH characters" }
        last?.let(::observe)
    }

    fun tick(): String {
        val wall = now.ms()
        if (wall > ms) {
            ms = wall
            count = 0
        } else {
            count++
        }
        return format()
    }

    /** A clock far in the future would win every conflict, so it is ignored beyond a day ahead. */
    fun observe(clock: String) {
        val (otherMs, otherCount) = parse(clock) ?: return
        if (otherMs > now.ms() + DAY_MS) return
        if (otherMs > ms || (otherMs == ms && otherCount > count)) {
            ms = otherMs
            count = otherCount
        }
    }

    private fun format(): String = "${ms.toString().padStart(15, '0')}-${count.toString(16).padStart(4, '0')}-$node"

    companion object {
        const val NODE_LENGTH = 8
        private const val DAY_MS = 86_400_000L

        fun parse(text: String): Pair<Long, Int>? {
            val parts = text.split('-')
            if (parts.size != 3) return null
            return (parts[0].toLongOrNull() ?: return null) to (parts[1].toIntOrNull(16) ?: return null)
        }
    }
}
