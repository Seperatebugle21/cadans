package app.cadans

import app.cadans.training.HoldState
import app.cadans.training.HoldWatcher
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals

/** Planks in front of a phone that stands beside the body, in front of it or in between. */
class HoldWatcherTest {
    private fun watch(turned: List<Double> = listOf(0.0, 30.0, 60.0, 90.0), state: HoldState, seconds: Double, act: Lens.(HoldWatcher) -> Unit) {
        val wrong = mutableListOf<String>()
        for (angle in turned) for (fps in listOf(10, 25)) for (height in listOf(0.1, 0.5)) for (seed in 1..8) {
            val watcher = HoldWatcher()
            Lens(angle, fps, height, seed = seed) { ms, left, right -> watcher.see(ms, left, right) }.act(watcher)
            if (watcher.state != state || abs(watcher.heldMs / 1000.0 - seconds) > 0.6) wrong += "$angle degrees, $height m high, $fps pictures, seed $seed: ${watcher.state} after ${watcher.heldMs} ms"
        }
        assertEquals(emptyList(), wrong)
    }

    private fun Lens.plank(watcher: HoldWatcher, seconds: Double) {
        to(Pose.plank(), 1.0)
        hold(2.0)
        watcher.go()
        hold(seconds)
    }

    @Test
    fun aPlankGoesOnAsLongAsItIsHeld() = watch(state = HoldState.Holding, seconds = 30.0) { plank(it, 30.0) }

    @Test
    fun itEndsWhenTheBodyTouchesTheFloor() = watch(state = HoldState.Ended, seconds = 12.3) {
        plank(it, 12.0)
        to(Pose.plank(fall = 1.0), 0.6)
        hold(3.0)
    }

    @Test
    fun fromTheSideItAlsoSeesTheHipsAndTheKnees() {
        for (end in listOf(Pose.plank(sag = 1.0), Pose.plank(knees = 1.0))) watch(listOf(0.0, 30.0), HoldState.Ended, 12.3) {
            plank(it, 12.0)
            to(end, 0.6)
            hold(3.0)
        }
    }

    @Test
    fun gettingUpEndsItToo() = watch(state = HoldState.Ended, seconds = 12.5) {
        plank(it, 12.0)
        to(Pose.walk(0.0), 1.0)
        hold(3.0)
    }

    @Test
    fun aShortSlipIsForgiven() = watch(state = HoldState.Holding, seconds = 15.0) {
        plank(it, 8.0)
        to(Pose.plank(fall = 1.0), 0.3)
        to(Pose.plank(), 0.3)
        hold(6.4)
    }

    @Test
    fun theTimeStartsOnlyInTheRightPosition() = watch(state = HoldState.Holding, seconds = 10.0) {
        hold(2.0)
        it.go()
        // Still standing when the countdown is over.
        hold(3.0)
        assertEquals(HoldState.GetReady, it.state)
        to(Pose.plank(), 1.0)
        hold(10.0)
    }

    @Test
    fun outOfSightGoesOnForAWhile() {
        watch(state = HoldState.Holding, seconds = 19.0) {
            plank(it, 8.0)
            nobody(3.0)
            assertEquals(HoldState.Unseen, it.state)
            hold(8.0)
        }
        // Only what was seen counts in the end.
        watch(state = HoldState.Ended, seconds = 8.0) {
            plank(it, 8.0)
            nobody(12.0)
        }
    }
}
