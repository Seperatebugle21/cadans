package app.cadans

import app.cadans.social.Move
import app.cadans.training.CountedMove
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The records of push-ups, a plank, squats and pull-ups at the bottom of Training. */
class BestTest {
    private val now = TestNow()
    private val core = core(now)
    private val training = core.training

    @Test
    fun onlyMoreThanBeforeIsANewRecord() {
        assertTrue(training.bests().all { it.best == null && it.attempts.isEmpty() })
        assertTrue(training.addAttempt(Move.PushUps, 20, byCamera = true))
        now.time += 60_000
        assertFalse(training.addAttempt(Move.PushUps, 20, byCamera = false))
        assertFalse(training.addAttempt(Move.PushUps, 12, byCamera = false))
        val best = training.best(Move.PushUps)
        assertEquals(listOf(12, 20, 20), best.attempts.map { it.value }.sorted())
        // Doing as many again leaves the record on the day on which it was set.
        assertTrue(best.best!!.byCamera)
        assertEquals(1, best.attempts.count { it.byCamera })
        assertTrue(training.addAttempt(Move.PushUps, 21, byCamera = false))
        assertEquals(21, training.best(Move.PushUps).best?.value)
        assertNull(training.best(Move.Plank).best)
    }

    @Test
    fun aDeletedAttemptIsNoRecordAndCanComeBack() {
        training.addAttempt(Move.Plank, 60, byCamera = true)
        now.time += 60_000
        training.addAttempt(Move.Plank, 95, byCamera = true)
        training.deleteAttempt(training.best(Move.Plank).best!!.id)
        assertEquals(60, training.best(Move.Plank).best?.value)
        val item = core.trash.items().single()
        assertTrue("95 s" in item.title, item.title)
        core.trash.restore(item)
        assertEquals(95, training.best(Move.Plank).best?.value)
    }

    @Test
    fun whatNobodyCanDoIsNotKept() {
        for (value in listOf(0, -3, 10_000)) assertFalse(training.addAttempt(Move.Squats, value, byCamera = false))
        assertFalse(training.addAttempt(Move.Plank, 13 * 3600, byCamera = false))
        assertTrue(training.bests().all { it.attempts.isEmpty() })
    }

    @Test
    fun everyRecordHasADrawingAndIsWatchedInItsOwnWay() {
        for (best in training.bests()) assertNotNull(training.drawing(training.exercise(best.exerciseId)!!), best.exerciseId)
        assertEquals(listOf(CountedMove.PushUp, null, CountedMove.Squat, CountedMove.Elbow), training.bests().map { it.counted })
    }

    @Test
    fun theCameraFollowsTheWholeBodyOnlyWhereItCanSeeIt() {
        fun move(id: String) = CountedMove.of(training.exercise(id) ?: error("There is no $id"))
        for (id in listOf("pushups", "incline-push-up", "push-ups-with-feet-elevated")) assertEquals(CountedMove.PushUp, move(id), id)
        for (id in listOf("barbell-squat", "bodyweight-squat", "goblet-squat", "bodyweight-walking-lunge")) assertEquals(CountedMove.Squat, move(id), id)
        for (id in listOf("leg-press", "leg-extensions")) assertEquals(CountedMove.Knee, move(id), id)
        for (id in listOf("pullups", "barbell-curl", "barbell-bench-press-medium-grip")) assertEquals(CountedMove.Elbow, move(id), id)
        for (id in listOf("plank", "crunches", "push-up-to-side-plank")) assertNull(move(id), id)
        for (id in listOf("diamond-push-up", "archer-push-up", "weighted-push-up")) assertEquals(CountedMove.PushUp, move(id), id)
        for (id in listOf("wall-push-up", "elevated-pike-push-up")) assertEquals(CountedMove.Elbow, move(id), id)
        for (id in listOf("pistol-squat", "cossack-squat", "goblet-lateral-lunge")) assertEquals(CountedMove.Knee, move(id), id)
        for (id in listOf("scapular-push-up", "squat-pulse", "warrior-ii", "machine-pullover", "dumbbell-cuban-rotation", "dumbbell-man-maker")) assertNull(move(id), id)
    }
}
