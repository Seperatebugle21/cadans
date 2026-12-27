package app.cadans.android

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.MutableDoubleState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.parts.ExerciseFigure
import org.junit.Test
import org.robolectric.util.ReflectionHelpers
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The drawing of an exercise moves, but only where somebody can see it. */
class FigureTest : AppTest() {
    @Test
    fun aDrawingThatNobodySeesStandsStill() {
        val drawing = with(Harness("en").core.training) { drawing(exercise("pushups")!!)!! }
        assertTrue(drawing.moves)
        val scroll = ScrollState(0)
        var poses = 0
        val counting = Snapshot.registerGlobalWriteObserver { if (it is MutableDoubleState) poses++ }
        // The test would stop everything without an end by itself otherwise.
        ui.mainClock.autoAdvance = false
        ui.setContent {
            Column(Modifier.verticalScroll(scroll)) {
                ExerciseFigure(drawing, Modifier.size(200.dp))
                Spacer(Modifier.height(4000.dp))
            }
        }

        fun posesInASecond(): Int {
            ui.mainClock.advanceTimeBy(200)
            ui.waitForIdle()
            poses = 0
            repeat(10) { ui.mainClock.advanceTimeBy(100) }
            return poses
        }
        assertTrue(posesInASecond() > 30, "it moves")
        ui.runOnUiThread { scroll.dispatchRawDelta(3000f) }
        assertEquals(0, posesInASecond(), "scrolled away")
        ui.runOnUiThread { scroll.dispatchRawDelta(-3000f) }
        assertTrue(posesInASecond() > 30, "back in sight")
        // Android takes the attention away from this window when a dialog, a sheet or another app comes over it.
        attention(false)
        assertEquals(0, posesInASecond(), "under another page")
        attention(true)
        assertTrue(posesInASecond() > 30, "free again")
        counting.dispose()
    }

    private fun attention(has: Boolean) = ui.runOnUiThread {
        ReflectionHelpers.callInstanceMethod<Unit>(ui.activity.window.decorView.viewTreeObserver, "dispatchOnWindowFocusChange", ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, has))
    }
}
