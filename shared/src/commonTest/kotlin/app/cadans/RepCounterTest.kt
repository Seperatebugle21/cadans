package app.cadans

import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import app.cadans.training.CountState
import app.cadans.training.CountedJoint
import app.cadans.training.RepCounter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Imitates what a camera sees. The pictures tremble, some are missing and some are plainly wrong. */
class RepCounterTest {
    private class Scene(val counter: RepCounter, val fps: Int, val noise: Double = 3.0, val missing: Double = 0.0, val wrong: Double = 0.0, seed: Int = 1) {
        private val random = Random(seed)
        private var ms = 0L
        private var angle = 170.0

        fun picture(degrees: Double) {
            angle = degrees
            ms += 1000L / fps + random.nextInt(-8, 9)
            if (random.nextDouble() < missing) return counter.see(ms, null, null).let { }
            val off = if (random.nextDouble() < wrong) random.nextDouble(-80.0, 80.0) else (random.nextDouble() + random.nextDouble() - 1) * noise * 2
            counter.see(ms, null, side(counter.joint, degrees + off))
        }

        fun hold(seconds: Double) = repeat((seconds * fps).toInt()) { picture(angle) }

        fun move(to: Double, seconds: Double) {
            val from = angle
            val steps = maxOf(1, (seconds * fps).toInt())
            for (i in 1..steps) picture(from + (to - from) * (1 - cos(PI * i / steps)) / 2)
        }

        fun gone(seconds: Double) = repeat((seconds * fps).toInt()) { ms += 1000L / fps; counter.see(ms, null, null) }

        fun rep(from: Double, to: Double, seconds: Double, pause: Double = 0.0) {
            move(to, seconds / 2)
            hold(pause)
            move(from, seconds / 2)
        }
    }

    private companion object {
        /** A half body in which only the asked joint has the given angle. */
        fun side(joint: CountedJoint, degrees: Double, confidence: Double = 0.9): BodySide {
            val a = degrees * PI / 180
            val still = BodyPoint(0.5, 0.5, confidence)
            val up = BodyPoint(0.5, 0.2, confidence)
            val end = BodyPoint(0.5 + 0.3 * sin(a), 0.5 - 0.3 * cos(a), confidence)
            val any = BodyPoint(0.1, 0.9, confidence)
            return when (joint) {
                CountedJoint.Knee -> BodySide(any, any, any, hip = up, knee = still, ankle = end)
                CountedJoint.Hip -> BodySide(shoulder = up, elbow = any, wrist = any, hip = still, knee = end, ankle = any)
                CountedJoint.Elbow -> BodySide(shoulder = up, elbow = still, wrist = end, hip = any, knee = any, ankle = any)
                CountedJoint.Shoulder -> BodySide(shoulder = still, elbow = end, wrist = any, hip = up, knee = any, ankle = any)
            }
        }

        val RANGE = mapOf(CountedJoint.Knee to (172.0 to 85.0), CountedJoint.Hip to (175.0 to 95.0), CountedJoint.Elbow to (165.0 to 60.0), CountedJoint.Shoulder to (15.0 to 90.0))
    }

    @Test
    fun itCountsEverySpeedJointAndCamera() {
        val wrong = mutableListOf<String>()
        for ((joint, range) in RANGE) for (seconds in listOf(1.0, 1.6, 3.0, 6.0)) for (fps in listOf(12, 20, 30)) for (seed in 1..40) {
            val counter = RepCounter(joint)
            val scene = Scene(counter, fps, missing = 0.08, wrong = 0.03, seed = seed)
            val (from, to) = range
            scene.move(from, 0.2)
            scene.hold(1.5)
            repeat(10) { scene.rep(from, to, seconds, pause = if (it % 3 == 0) 0.4 else 0.0); scene.hold(0.15) }
            scene.hold(0.5)
            if (counter.reps != 10) wrong += "$joint $seconds s, $fps pictures, seed $seed: ${counter.reps}"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun walkingToTheBarDoesNotCount() {
        val counter = RepCounter(CountedJoint.Knee)
        val scene = Scene(counter, 20)
        repeat(8) { scene.rep(170.0, 115.0, 1.0) }
        assertEquals(0, counter.reps)
        assertEquals(CountState.HoldStill, counter.state)
        scene.move(172.0, 0.3)
        scene.hold(1.5)
        assertEquals(CountState.Counting, counter.state)
        scene.rep(172.0, 90.0, 2.0)
        assertEquals(1, counter.reps)
    }

    @Test
    fun smallMovesBetweenRepetitionsDoNotCount() {
        val counter = RepCounter(CountedJoint.Knee)
        val scene = Scene(counter, 20)
        scene.hold(1.5)
        repeat(3) { scene.rep(170.0, 90.0, 2.0) }
        repeat(6) { scene.rep(170.0, 150.0, 1.0) }
        scene.hold(3.0)
        assertEquals(3, counter.reps)
    }

    @Test
    fun aRepetitionCountsOnlyWhenItIsFinished() {
        val counter = RepCounter(CountedJoint.Elbow)
        val scene = Scene(counter, 20)
        scene.hold(1.5)
        scene.move(65.0, 1.0)
        scene.hold(4.0)
        assertEquals(0, counter.reps)
        scene.move(165.0, 1.0)
        assertEquals(1, counter.reps)
    }

    @Test
    fun outOfViewKeepsTheCountAndWaitsAgain() {
        val counter = RepCounter(CountedJoint.Knee)
        val scene = Scene(counter, 20)
        assertEquals(CountState.NotVisible, counter.state)
        scene.hold(1.5)
        repeat(4) { scene.rep(170.0, 90.0, 2.0) }
        scene.gone(3.0)
        assertEquals(CountState.NotVisible, counter.state)
        assertEquals(4, counter.reps)
        repeat(4) { scene.rep(170.0, 115.0, 1.0) }
        assertEquals(4, counter.reps)
        counter.correct(-1)
        assertEquals(3, counter.reps)
        repeat(5) { counter.correct(-1) }
        assertEquals(0, counter.reps)
    }

    @Test
    fun theSideThatIsHiddenIsNotUsed() {
        val counter = RepCounter(CountedJoint.Knee)
        var ms = 0L
        fun see(degrees: Double) = counter.see(ms.also { ms += 50 }, side(CountedJoint.Knee, 40.0 + ms % 90, confidence = 0.2), side(CountedJoint.Knee, degrees))
        repeat(30) { see(170.0) }
        repeat(20) { see(170.0 - it * 4) }
        repeat(20) { see(94.0 + it * 4) }
        assertEquals(1, counter.reps)
    }
}
