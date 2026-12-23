package app.cadans

import app.cadans.text.T
import app.cadans.training.PlankCue
import app.cadans.training.PlankPhase
import app.cadans.training.PlankTimer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A plank for a record, from the first tap until the time is known. */
class PlankTimerTest {
    private val plank = PlankTimer()
    private val cues = mutableListOf<PlankCue>()
    private val lens = Lens(20.0) { ms, left, right ->
        cues += plank.tick(ms)
        cues += plank.see(ms, left, right)
    }

    private fun heard() = cues.filter { it != PlankCue.Nothing }

    @Test
    fun theTimeRunsFromTheCountdownUntilTheBodyTouchesTheFloor() {
        assertEquals(PlankPhase.Ready to T.PlankReady, plank.phase to plank.message)
        lens.to(Pose.plank(), 1.0)
        plank.start(1000)
        assertEquals(PlankPhase.Countdown to 5, plank.phase to plank.seconds)
        lens.hold(5.2)
        assertEquals(List(4) { PlankCue.Tick } + PlankCue.Go, heard())
        assertEquals(PlankPhase.Holding, plank.phase)
        lens.hold(12.0)
        assertEquals(T.PlankHolding, plank.message)
        lens.to(Pose.plank(fall = 1.0), 0.6)
        lens.hold(3.0)
        assertEquals(PlankPhase.Over to T.PlankOver, plank.phase to plank.message)
        assertTrue(plank.seconds in 11..13, "${plank.seconds}")
        assertEquals(listOf(PlankCue.Slip, PlankCue.Over), heard().takeLast(2))
        // What the camera sees after that changes nothing.
        val kept = plank.seconds
        lens.to(Pose.plank(), 1.0)
        lens.hold(4.0)
        assertEquals(kept, plank.seconds)
    }

    @Test
    fun somebodyCanStopItAtAnyMoment() {
        lens.to(Pose.plank(), 1.0)
        plank.start(1000)
        lens.hold(2.0)
        plank.stop()
        assertEquals(PlankPhase.Ready to 0, plank.phase to plank.seconds, "Nothing was held yet")
        plank.start(3000)
        lens.hold(15.0)
        plank.stop()
        assertEquals(PlankPhase.Over to T.PlankDone, plank.phase to plank.message)
        assertTrue(plank.seconds in 9..11, "${plank.seconds}")
    }
}
