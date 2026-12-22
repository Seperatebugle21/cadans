package app.cadans

import app.cadans.health.Confidence
import app.cadans.health.LinkStrength
import app.cadans.health.Links
import app.cadans.health.Recovery
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryFactor
import app.cadans.health.Statistics
import app.cadans.health.circularDeviationMinutes
import app.cadans.model.CheckIn
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.SleepNight
import app.cadans.store.Days
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HealthTest {
    private val today = Days.of(2026, 12, 22)

    private fun night(minutes: Int) = SleepNight("n", today, 0, 0, minutes)

    private fun series(metric: Metric, days: Int, now: Double, past: (Int) -> Double) =
        (1..days).map { Measurement("$metric$it", metric, past(it), Days.shift(today, -it), 0) } + Measurement("now", metric, now, today, 0)

    @Test
    fun oneSourceIsNotACombinedEstimate() {
        assertNull(Recovery.estimate(today, listOf(night(480)), emptyList(), null, null))
        assertNull(Recovery.estimate(today, emptyList(), emptyList(), null, null))
    }

    @Test
    fun missingInputsAreLeftOutAndSharesAddUp() {
        val result = assertNotNull(Recovery.estimate(today, listOf(night(480)), emptyList(), null, CheckIn("c", today, energy = 3)))
        assertEquals(setOf(RecoveryFactor.Sleep, RecoveryFactor.CheckIn), result.parts.map { it.factor }.toSet())
        assertEquals(1.0, result.parts.sumOf { it.share }, 1e-9)
        assertEquals(Confidence.Low, result.confidence)
        assertEquals(67, result.score)
    }

    @Test
    fun heartDataNeedsAWeekOfHistory() {
        val short = Recovery.estimate(today, listOf(night(480)), series(Metric.RestingHeartRate, 5, 60.0) { 55.0 }, null, CheckIn("c", today, mood = 3))
        assertTrue(short!!.parts.none { it.factor == RecoveryFactor.RestingHeartRate })
    }

    @Test
    fun aRaisedHeartRateLowersAndAHigherHrvRaisesTheScore() {
        val rhr = series(Metric.RestingHeartRate, 20, 62.0) { 54.0 + it % 3 }
        val high = Recovery.estimate(today, listOf(night(480)), rhr, null, null)!!
        assertTrue(high.parts.single { it.factor == RecoveryFactor.RestingHeartRate }.score < 20)
        val hrv = series(Metric.HeartRateVariability, 20, 80.0) { 60.0 + it % 5 }
        assertTrue(Recovery.estimate(today, listOf(night(480)), hrv, null, null)!!.parts.single { it.factor == RecoveryFactor.HeartRateVariability }.score > 80)
    }

    @Test
    fun aBadNightAndABadMoodGiveALowScore() {
        val result = Recovery.estimate(today, listOf(night(270)), emptyList(), null, CheckIn("c", today, 1, 2, 1, 2))!!
        assertEquals(RecoveryBand.Low, result.band)
    }

    @Test
    fun scoresStayInsideTheScale() {
        for (minutes in 30..1000 step 97) {
            val result = Recovery.estimate(today, listOf(night(minutes)), series(Metric.RestingHeartRate, 10, 150.0) { 50.0 }, null, null)!!
            assertTrue(result.score in 0..100 && result.parts.all { it.score in 0..100 })
        }
    }

    @Test
    fun spearmanFindsCurvedButSteadyRelations() {
        assertEquals(1.0, Statistics.spearman((1..10).map { it.toDouble() to (it * it * it).toDouble() })!!, 1e-9)
        assertEquals(-1.0, Statistics.spearman((1..10).map { it.toDouble() to -it.toDouble() })!!, 1e-9)
        assertNull(Statistics.spearman(List(10) { 1.0 to it.toDouble() }))
    }

    @Test
    fun randomDataRarelyLooksLikeALink() {
        val random = Random(7)
        val found = (1..300).count {
            val a = (0 until 40).associate { Days.shift(today, -it) to random.nextDouble() }
            val b = a.mapValues { random.nextDouble() }
            Links.between(a, b) != null
        }
        assertTrue(found <= 12, "$found of 300 random pairs were reported as a link")
    }

    @Test
    fun realLinksAreFoundAndShortSeriesAreNot() {
        val random = Random(3)
        val sleep = (0 until 60).associate { Days.shift(today, -it) to 400 + random.nextDouble() * 120 }
        val energy = sleep.mapValues { it.value / 100 + random.nextDouble() * 0.3 }
        assertEquals(LinkStrength.Strong, Links.between(sleep, energy)!!.strength)
        assertNull(Links.between(sleep.entries.take(15).associate { it.key to it.value }, energy))
    }

    @Test
    fun bedtimesAroundMidnightAreClose() {
        assertEquals(10.0, circularDeviationMinutes(listOf(23 * 60 + 50, 10)), 0.5)
        assertTrue(circularDeviationMinutes(listOf(22 * 60, 60, 23 * 60, 2 * 60)) > 80)
    }
}
