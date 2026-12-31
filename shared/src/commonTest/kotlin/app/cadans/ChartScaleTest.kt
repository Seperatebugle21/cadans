package app.cadans

import app.cadans.model.Metric
import app.cadans.store.Now
import app.cadans.text.ChartScale
import app.cadans.text.Texts
import app.cadans.training.Aim
import kotlinx.datetime.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChartScaleTest {
    private val clock = object : Now {
        override fun ms() = 1_797_940_000_000
        override fun zone() = TimeZone.UTC
    }
    private val all = Texts.SUPPORTED.map { Texts(it, clock) }
    private val en = Texts("en", clock)

    private fun ChartScale.labels(low: Double, high: Double, format: (Double) -> String) = ticks(low, high).map { label(it, format(it)) }

    @Test
    fun linesAreRoundAndCoverTheData() {
        assertEquals(listOf(0.0, 25.0, 50.0, 75.0), ChartScale.Whole.ticks(0.0, 74.0))
        assertEquals(listOf(0.0, 1000.0, 2000.0, 3000.0), ChartScale.Whole.ticks(0.0, 2300.0))
        assertEquals(listOf(4.0, 5.0, 6.0), ChartScale.Whole.ticks(5.0, 5.0), "One value stands in the middle")
        assertEquals(listOf(0.0, 1.0), ChartScale.Whole.ticks(0.0, 0.0))
        val random = Random(7)
        repeat(5000) {
            val scale = ChartScale.entries.random(random)
            val low = if (random.nextBoolean()) 0.0 else random.nextDouble(0.0, 500.0)
            val high = low + random.nextDouble(0.01, listOf(1.0, 10.0, 300.0, 20_000.0).random(random))
            val ticks = scale.ticks(low, high)
            assertTrue(ticks.first() <= low + 1e-6 && ticks.last() >= high - 1e-6 && ticks.size in 2..6, "$scale from $low to $high: $ticks")
        }
    }

    @Test
    fun hoursAreNotCutOff() {
        // This was 0, 100, 200 and 300 minutes with 0, 1, 3 and 5 next to it.
        assertEquals(listOf("0", "2 h", "4 h"), ChartScale.Minutes.labels(0.0, 210.0) { en.duration(it.roundToInt()) })
        assertEquals(listOf("0", "20 min", "40 min", "1 h"), ChartScale.Minutes.labels(0.0, 55.0) { en.duration(it.roundToInt()) })
        assertEquals(listOf("0", "3 h", "6 h", "9 h"), ChartScale.Hours.labels(0.0, 8.0) { en.duration((it * 60).roundToInt()) })
        assertEquals(listOf("0", "50 h", "100 h"), ChartScale.Hours.labels(0.0, 100.0) { en.duration((it * 60).roundToInt()) })
    }

    @Test
    fun aPlankCountsInHalfMinutes() {
        assertEquals(listOf("30 s", "1 min", "90 s", "2 min"), ChartScale.of(Aim.Plank).labels(57.0, 120.0) { en.amount(Aim.Plank, it) })
        assertEquals(listOf("0", "60 s", "2:00", "3:00"), ChartScale.Seconds.labels(0.0, 170.0) { en.held(it.roundToInt()) })
    }

    @Test
    fun theTextNextToALineSaysWhereItIs() {
        val random = Random(3)
        for (t in all) repeat(400) {
            val metric = Metric.entries.random(random)
            val low = if (random.nextBoolean()) 0.0 else random.nextDouble(0.0, 200.0)
            val scale = ChartScale.of(metric)
            for (tick in scale.ticks(low, low + random.nextDouble(0.3, 900.0))) {
                val label = scale.label(tick, t.metric(metric, tick))
                if (scale == ChartScale.Minutes) {
                    assertTrue(tick < 60 || abs(tick % 60) < 1e-9, "$tick min in ${t.language}")
                    assertEquals(if (tick == 0.0) "0" else t.duration(tick.roundToInt()), label)
                } else {
                    val said = label.filter { it.isDigit() || it in ".," }
                    val number = (if (t.language == "en") said.replace(",", "") else said.replace(".", "").replace(',', '.')).toDouble()
                    assertEquals(tick, number, 1e-6, "$metric in ${t.language}: $label")
                }
            }
        }
    }
}
