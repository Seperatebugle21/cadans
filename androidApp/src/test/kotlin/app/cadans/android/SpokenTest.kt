package app.cadans.android

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals

/** What Android itself passes on to a screen reader. */
class SpokenTest : AppTest() {
    @Test
    fun theBarTellsWhichPartIsOpen() {
        val t = Harness().apply { fill() }.show().core.texts()
        val parts = listOf(T.TabToday, T.TabTraining, T.TabCoach, T.TabFood, T.TabHealth)
        for (open in parts) {
            tapIcon(t[open])
            ui.waitForIdle()
            assertEquals(listOf(open), parts.filter { heard(ui.onNodeWithContentDescription(t[it]).fetchSemanticsNode().id).isSelected })
        }
    }

    private fun heard(id: Int): AccessibilityNodeInfo {
        fun all(view: View): List<View> = listOf(view) + ((view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
        return ui.runOnUiThread { all(ui.activity.window.decorView).firstNotNullOf { it.accessibilityNodeProvider?.createAccessibilityNodeInfo(id) } }
    }
}
