package app.cadans

import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import app.cadans.training.CountState
import app.cadans.training.CountStep
import app.cadans.training.CountedMove
import app.cadans.training.RepCounter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
            counter.see(ms, null, side(counter.move, degrees + off))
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
        /** The elbows or the knees then bend to about 120 degrees. */
        const val SHALLOW = 0.17
        const val HALF_SQUAT = 0.21

        /** A half body in which only the asked joint has the given angle. */
        fun side(move: CountedMove, degrees: Double, confidence: Double = 0.9): BodySide {
            val a = degrees * PI / 180
            val still = BodyPoint(0.5, 0.5, confidence)
            val up = BodyPoint(0.5, 0.2, confidence)
            val end = BodyPoint(0.5 + 0.3 * sin(a), 0.5 - 0.3 * cos(a), confidence)
            val any = BodyPoint(0.1, 0.9, confidence)
            return when (move) {
                CountedMove.Knee -> BodySide(any, any, any, hip = up, knee = still, ankle = end)
                CountedMove.Hip -> BodySide(shoulder = up, elbow = any, wrist = any, hip = still, knee = end, ankle = any)
                CountedMove.Elbow -> BodySide(shoulder = up, elbow = still, wrist = end, hip = any, knee = any, ankle = any)
                else -> BodySide(shoulder = still, elbow = end, wrist = any, hip = up, knee = any, ankle = any)
            }
        }

        val RANGE = mapOf(CountedMove.Knee to (172.0 to 85.0), CountedMove.Hip to (175.0 to 95.0), CountedMove.Elbow to (165.0 to 60.0), CountedMove.Shoulder to (15.0 to 90.0))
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
    fun nobodyHasToStandStillFirst() {
        val counter = RepCounter(CountedMove.Elbow)
        val scene = Scene(counter, 20)
        scene.move(165.0, 0.2)
        scene.rep(165.0, 60.0, 2.0)
        assertEquals(0, counter.reps)
        assertEquals(CountState.GetReady, counter.state)
        // The second one that looks the same makes it certain, and then the first one counts after all.
        scene.rep(165.0, 60.0, 2.0)
        assertEquals(2, counter.reps)
        assertEquals(CountState.Counting, counter.state)
        repeat(6) { scene.rep(165.0, 60.0, 2.0) }
        assertEquals(8, counter.reps)
    }

    @Test
    fun aPauseHalfwayIsNotANewStart() {
        val counter = RepCounter(CountedMove.Elbow)
        val scene = Scene(counter, 20)
        scene.move(165.0, 0.2)
        scene.hold(1.5)
        repeat(5) { scene.rep(165.0, 60.0, 2.0, pause = 1.5) }
        assertEquals(5, counter.reps)
    }

    @Test
    fun smallMovesBetweenRepetitionsDoNotCount() {
        val counter = RepCounter(CountedMove.Knee)
        val scene = Scene(counter, 20)
        scene.hold(1.5)
        repeat(3) { scene.rep(170.0, 90.0, 2.0) }
        repeat(6) { scene.rep(170.0, 150.0, 1.0) }
        scene.hold(3.0)
        assertEquals(3, counter.reps)
    }

    @Test
    fun aRepetitionCountsOnlyWhenItIsFinished() {
        val counter = RepCounter(CountedMove.Elbow)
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
        val counter = RepCounter(CountedMove.Knee)
        val scene = Scene(counter, 20)
        assertEquals(CountState.NotVisible, counter.state)
        scene.hold(1.5)
        repeat(4) { scene.rep(170.0, 90.0, 2.0) }
        scene.gone(3.0)
        assertEquals(CountState.NotVisible, counter.state)
        assertEquals(4, counter.reps)
        counter.correct(-1)
        assertEquals(3, counter.reps)
        repeat(5) { counter.correct(-1) }
        assertEquals(0, counter.reps)
    }

    @Test
    fun theSideThatIsHiddenIsNotUsed() {
        val counter = RepCounter(CountedMove.Knee)
        var ms = 0L
        fun see(degrees: Double) = counter.see(ms.also { ms += 50 }, side(CountedMove.Knee, 40.0 + ms % 90, confidence = 0.2), side(CountedMove.Knee, degrees))
        repeat(30) { see(170.0) }
        repeat(20) { see(170.0 - it * 4) }
        repeat(20) { see(94.0 + it * 4) }
        assertEquals(1, counter.reps)
    }

    @Test
    fun itDoesNotSayTheSameThingAfterEachShallowRepetition() {
        val counter = RepCounter(CountedMove.PushUp)
        var shallow = 0
        val said = mutableListOf<Long>()
        val lens = Lens(90.0, 20, 0.3, seed = 3) { ms, left, right ->
            if (counter.see(ms, left, right) == CountStep.Shallow) {
                shallow++
                assertEquals(CountState.TooShallow, counter.state)
            }
            if (counter.speaks) said += ms
        }
        lens.to(Pose.pushUp(0.0), 1.0)
        repeat(6) {
            lens.rep(2.0, SHALLOW, Pose::pushUp)
            lens.hold(0.5)
        }
        assertEquals(0, counter.reps)
        assertEquals(6, shallow)
        assertEquals(2, said.size)
        assertTrue(said[1] - said[0] >= 10_000)
        lens.rep(2.0, 1.0, Pose::pushUp)
        lens.hold(0.2)
        assertEquals(1, counter.reps)
        assertEquals(CountState.Counting, counter.state)
    }

    /** Counts what somebody does in front of a phone, from beside, in front and in between. */
    private fun everywhere(move: CountedMove, reps: Int, shallow: Int, act: Lens.() -> Unit) {
        val wrong = mutableListOf<String>()
        for (turned in listOf(0.0, 30.0, 60.0, 90.0)) for (fps in listOf(10, 20, 30)) for (height in listOf(0.1, 0.5)) for (seed in 1..8) {
            val counter = RepCounter(move)
            var called = 0
            Lens(turned, fps, height, seed = seed) { ms, left, right -> if (counter.see(ms, left, right) == CountStep.Shallow) called++ }.act()
            // With only ten pictures a second it may say nothing about one of them, but it never counts it.
            val told = if (fps == 10 && shallow > 0) called in shallow - 1..shallow else called == shallow
            if (counter.reps != reps || !told) wrong += "$turned degrees, $height m high, $fps pictures, seed $seed: ${counter.reps} counted and $called too shallow"
        }
        assertEquals(emptyList(), wrong, "$move")
    }

    @Test
    fun pushUpsCountFromEverySideAndAtEverySpeed() {
        for (seconds in listOf(1.0, 1.8, 4.0)) everywhere(CountedMove.PushUp, 8, 0) {
            // No waiting: from standing straight into the first one.
            hold(0.5)
            to(Pose.pushUp(0.0), 1.0)
            repeat(8) { rep(seconds, 0.75 + 0.25 * (it % 2), Pose::pushUp) }
        }
    }

    @Test
    fun squatsCountFromEverySideAndAtEverySpeed() {
        for (seconds in listOf(1.2, 2.0, 5.0)) everywhere(CountedMove.Squat, 8, 0) {
            hold(0.5)
            repeat(8) { rep(seconds, 0.8 + 0.2 * (it % 2), Pose::squat) }
        }
    }

    @Test
    fun oneThatIsNotDeepEnoughIsCalledShallowAndDoesNotCount() {
        everywhere(CountedMove.PushUp, 5, 2) {
            to(Pose.pushUp(0.0), 1.0)
            for (depth in listOf(1.0, 0.9, SHALLOW, 1.0, SHALLOW, 0.9, 1.0)) {
                rep(2.0, depth, Pose::pushUp)
                hold(0.4)
            }
        }
        everywhere(CountedMove.Squat, 5, 2) {
            hold(1.0)
            for (depth in listOf(1.0, 0.9, HALF_SQUAT, 1.0, HALF_SQUAT, 0.9, 1.0)) {
                rep(2.0, depth, Pose::squat)
                hold(0.4)
            }
        }
    }

    @Test
    fun aSmallBounceIsNothing() {
        everywhere(CountedMove.PushUp, 2, 0) {
            to(Pose.pushUp(0.0), 1.0)
            rep(2.0, 1.0, Pose::pushUp)
            repeat(4) { rep(0.8, 0.05, Pose::pushUp) }
            rep(2.0, 1.0, Pose::pushUp)
        }
    }

    @Test
    fun walkingAndStandingDoNotCount() {
        for (move in listOf(CountedMove.PushUp, CountedMove.Squat)) everywhere(move, 0, 0) {
            repeat(8) { step -> move(0.6) { Pose.walk(if (step % 2 == 0) 2 * it - 1 else 1 - 2 * it) } }
            to(Pose.walk(0.0), 0.3)
            hold(2.0)
        }
    }

    @Test
    fun aBodyInTheWrongPositionDoesNotCount() {
        // Squats are not push-ups, also not when the arms go up and down with them.
        everywhere(CountedMove.PushUp, 0, 0) {
            hold(1.0)
            repeat(5) { rep(2.0, 1.0, Pose::squat) }
        }
    }
}
