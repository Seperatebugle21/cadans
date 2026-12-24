package app.cadans.android.ui.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.SoftButton
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.social.Person
import app.cadans.text.T

/** Who gets this routine. */
@Composable
fun SendRoutineScreen(go: Navigator, id: String) {
    val core = LocalCore.current
    val book = core.social ?: return
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val routine = remember(id) { core.training.routine(id) } ?: return
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var sent by remember { mutableStateOf(false) }
    LaunchedEffect(book.signedIn) { if (book.signedIn) requests.run { book.refresh() } }
    Screen(routine.name, go::back) {
        if (!book.signedIn) {
            item { Empty(t[T.SocialNeedsAccount], t[T.SocialIntro], t[T.Account]) { go.open(Route.Account) } }
            return@Screen
        }
        val now = state
        item {
            Problem(requests)
            if (sent) {
                Empty(null, t.with(T.RoutineSent, now?.accepted.orEmpty().filter { it.id in chosen }.joinToString { it.name }), t[T.Done], go::back)
                return@item
            }
            Text(t[T.RoutineSendBody])
        }
        if (sent || now == null) return@Screen
        when {
            !book.canSend -> item { Quiet(t[T.RoutineSendLater], Modifier.padding(top = 16.dp)) }
            now.accepted.isEmpty() -> item { Empty(null, t[T.RoutineSendNone], t[T.Friends]) { go.open(Route.Friends) } }
            now.me?.suspended == false -> item {
                Column(Modifier.padding(top = 12.dp)) {
                    PickPeople(now.accepted.map { Person(it.id, it.name) }, chosen) { chosen = it }
                    Go(t[T.Send], {
                        requests.run {
                            book.send(routine, chosen)
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            sent = true
                        }
                    }, Modifier.padding(top = 16.dp), enabled = chosen.isNotEmpty() && !requests.busy)
                }
            }
        }
    }
}

/** A routine from a friend: first a look, and then one tap. */
@Composable
fun SentRoutineScreen(go: Navigator, id: Long) {
    val core = LocalCore.current
    val book = core.social ?: return
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val requests = rememberRequests()
    // It stays on the page after an answer, when it is no longer with what waits.
    val offer = remember(id) { book.offer(id) }
    var taken by remember { mutableStateOf<Routine?>(null) }
    Screen(offer?.routine?.name ?: t[T.Routines], go::back) {
        if (offer == null) {
            item { Empty(null, t[T.NewsNone]) }
            return@Screen
        }
        item { Quiet(t.with(T.RoutineFrom, offer.name), Modifier.padding(bottom = 8.dp)) }
        item { Column { (taken ?: offer.routine).exercises.forEachIndexed { index, exercise -> Exercise(exercise, index, go) } } }
        item {
            val mine = taken
            Column(Modifier.padding(top = 20.dp)) {
                if (mine == null) {
                    Go(t[T.RoutineTake], {
                        requests.run {
                            taken = book.take(offer)
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        }
                    }, enabled = !requests.busy)
                    Flush({ requests.run { book.decline(offer); go.back() } }, Modifier.padding(top = 8.dp), enabled = !requests.busy) { Text(t[T.RoutineNoThanks]) }
                    Flush({ go.open(Route.ReportPerson(offer.person, offer.name)) }) { Text(t[T.ReportPerson]) }
                } else {
                    Text(t[T.RoutineTaken])
                    SoftButton({ go.open(Route.RoutineEditor(mine.id)) }, Modifier.padding(top = 12.dp)) { Text(t[T.ChooseDays]) }
                }
            }
        }
    }
}

/** What the sender made opens nothing until somebody takes the routine over. */
@Composable
private fun Exercise(exercise: RoutineExercise, index: Int, go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val known = remember(exercise.exerciseId) { core.training.exercise(exercise.exerciseId) != null }
    if (index > 0) Rule()
    if (known) Entry(exercise.name, t.plan(exercise)) { go.open(Route.ExerciseDetail(exercise.exerciseId)) } else Line(exercise.name, t.plan(exercise))
}
