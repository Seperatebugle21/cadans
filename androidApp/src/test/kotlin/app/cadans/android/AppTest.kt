package app.cadans.android

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.text
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.readDispatcher
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

const val PHONE = "w411dp-h891dp-xhdpi"
const val TABLET = "w1280dp-h800dp-xhdpi"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
abstract class AppTest {
    @get:Rule
    val ui = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun readInPlace() {
        readDispatcher = Dispatchers.Unconfined
    }

    fun Harness.show(start: Route = Route.Today): Harness {
        ui.setContent { CadansRoot(core, device, start) }
        ui.waitForIdle()
        return this
    }

    fun see(text: String) {
        ui.waitUntil(5000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    fun tap(text: String) {
        see(text) // a menu needs a moment to open
        ui.onAllNodesWithText(text).onFirst().performClick()
    }

    /** Scrolls until [what] stands free of the bars that float over the beginning and the end of a screen. */
    fun reach(what: SemanticsMatcher) {
        val list = ui.onAllNodes(hasScrollToNodeAction()).onFirst()
        list.performScrollToNode(what)
        ui.waitForIdle()
        val far = with(ui.density) { 160.dp.toPx() }
        val place = ui.onAllNodes(what).onFirst().fetchSemanticsNode().boundsInRoot
        val room = list.fetchSemanticsNode().boundsInRoot
        val more = if (place.bottom > room.bottom - far) far else if (place.top < room.top + far) -far else return
        ui.runOnUiThread { list.fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, more) }
        ui.waitForIdle()
    }

    fun scrollTo(text: String) {
        ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text))
    }

    fun tapIcon(label: String) = ui.onNodeWithContentDescription(label).performClick()
    fun type(label: String, text: String) = ui.onNode(hasSetTextAction() and hasText(label, substring = true)).performTextReplacement(text)

    @OptIn(ExperimentalRoborazziApi::class)
    fun shoot(name: String) {
        ui.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }
}
