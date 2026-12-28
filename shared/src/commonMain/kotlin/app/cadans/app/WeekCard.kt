package app.cadans.app

import app.cadans.store.RecordStore
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The card on the first screen that leads to the page about the week. It has done its work once somebody saw it and left
 * the app twice after that. Closing the app counts the same as putting it away.
 *
 * What it remembers belongs to the phone and does not travel with the account.
 */
class WeekCard internal constructor(private val store: RecordStore) {
    /** The Monday of the [week] whose card somebody saw, and how often they [left] since. [open] while the app is in front. */
    @Serializable
    private data class Glance(val week: LocalDate, val left: Int = 0, val open: Boolean = true)

    private var started = false

    /** An app that was still open when it was last heard of, was closed without a word. */
    private fun glance(): Glance? {
        val known = store.setting(GLANCE)?.let { try { Json.decodeFromString(Glance.serializer(), it) } catch (_: IllegalArgumentException) { null } }
        val first = !started
        started = true
        return if (first && known?.open == true) leave(known) else known
    }

    private fun keep(glance: Glance) = store.putSetting(GLANCE, Json.encodeToString(Glance.serializer(), glance))

    private fun leave(glance: Glance): Glance = glance.copy(left = glance.left + 1, open = false).also {
        keep(it)
        if (it.left == ENOUGH) store.tell()
    }

    /** Whether the card about the week that starts on [monday] still has something to say. */
    internal fun wanted(monday: LocalDate): Boolean = glance().let { it == null || it.week != monday || it.left < ENOUGH }

    /** Somebody has the card about [week] in front of them. */
    fun seen(week: Week) {
        if (glance()?.week != week.from) keep(Glance(week.from))
    }

    /** The app comes to the front. */
    fun cameIn() {
        glance()?.takeIf { !it.open }?.let { keep(it.copy(open = true)) }
    }

    /** The app goes away. Somebody who never saw the card leaves nothing behind here. */
    fun wentOut() {
        glance()?.takeIf { it.open }?.let(::leave)
    }

    private companion object {
        const val GLANCE = "week_card"
        const val ENOUGH = 2
    }
}
