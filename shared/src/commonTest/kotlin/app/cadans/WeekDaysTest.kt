package app.cadans

import app.cadans.training.WeekDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeekDaysTest {
    @Test
    fun daysAreSpreadAndTheWeekendStaysFree() {
        val expected = mapOf(1 to 1, 2 to 14, 3 to 135, 4 to 1245, 5 to 12345, 6 to 123456)
        for ((count, days) in expected) assertEquals("$days", WeekDays.suggest(count, emptySet(), emptyMap()).joinToString(""), "$count days")
    }

    @Test
    fun aDayThatIsTakenIsLeftAloneAsLongAsPossible() {
        for (count in 1..4) assertTrue(WeekDays.suggest(count, setOf(1, 3, 5), emptyMap()).none { it in setOf(1, 3, 5) }, "$count days")
        assertEquals(5, WeekDays.suggest(5, setOf(1, 3, 5), emptyMap()).size)
    }

    @Test
    fun theDaysOnWhichSomebodyTrainsComeFirst() {
        assertEquals(listOf(2, 4, 6), WeekDays.suggest(3, emptySet(), mapOf(2 to 0.35, 4 to 0.35, 6 to 0.3)))
        // Only when that leaves enough rest: nobody is sent to train three days in a row out of habit.
        assertEquals(2, WeekDays.suggest(2, emptySet(), mapOf(1 to 0.4, 2 to 0.35, 3 to 0.25)).size)
    }
}
