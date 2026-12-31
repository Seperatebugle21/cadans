package app.cadans.android.ui.training

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LeadPanel
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.model.Exercise
import app.cadans.model.ExtraWork
import app.cadans.text.T
import kotlinx.datetime.LocalDate

/** The button to fill in what somebody did today, or on [day]. */
@Composable
fun Trained(go: Navigator, day: LocalDate? = null) = SoftButton({ go.open(Route.Log(day?.toString())) }) {
    Icon(painterResource(R.drawable.ic_check), null, Modifier.padding(end = 8.dp).size(20.dp))
    Text(LocalTexts.current[T.LogOpen])
}

/** The button for [exercise] on its own, done without a training. Only the number is asked. */
@Composable
fun AddExtra(go: Navigator, exercise: Exercise) {
    var open by rememberSaveable { mutableStateOf(false) }
    SoftButton({ open = true }) {
        Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(end = 8.dp).size(20.dp))
        Text(LocalTexts.current[T.ExtraAdd])
    }
    if (open) ExtraSheet(go, null, exercise, null, { open = false })
}

/** One of those in a list. A tap changes it or takes it away. */
@Composable
fun ExtraRow(extra: ExtraWork, note: String?, go: Navigator) {
    var open by rememberSaveable(extra.id) { mutableStateOf(false) }
    Entry(LocalTexts.current.done(extra), note, R.drawable.ic_check) { open = true }
    if (open) ExtraSheet(go, extra, null, extra.day, { open = false })
}

/** What it was, how many times or how long, and when. [onKept] comes after something new is saved. */
@Composable
fun ExtraSheet(go: Navigator, extra: ExtraWork?, fixed: Exercise?, start: LocalDate?, onDismiss: () -> Unit, onKept: () -> Unit = {}) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val book = core.training.extras
    val today = core.store.now.today()
    val suggested = remember { book.suggested() }
    var id by rememberSaveable { mutableStateOf(extra?.exerciseId ?: fixed?.id) }
    val exercise = remember(id) { id?.let(core.training::exercise) }
    var timed by rememberSaveable { mutableStateOf(extra?.timed ?: fixed?.timed ?: false) }
    var minutes by rememberSaveable { mutableStateOf(extra?.takeIf { it.timed && it.amount >= 60 }?.let { "${it.amount / 60}" }.orEmpty()) }
    var units by rememberSaveable { mutableStateOf(extra?.let { if (it.timed) "${it.amount % 60}" else "${it.amount}" }.orEmpty()) }
    var kg by rememberSaveable { mutableStateOf(extra?.kg?.let { t.number(it, 2) }.orEmpty()) }
    var day by remember { mutableStateOf(start ?: today) }
    var searching by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    val amount = if (timed) (minutes.toIntOrNull() ?: 0) * 60 + (units.toIntOrNull() ?: 0) else units.toIntOrNull()
    val heavy = extra?.kg != null || exercise?.let(book::takesWeight) == true
    val weight = if (heavy) t.parse(kg) else null
    val ready = (exercise != null || extra != null) && book.canKeep(amount, timed, weight) && (!heavy || kg.isBlank() || weight != null)
    val challenge = remember(id, day) { id?.takeIf { extra == null && day == today }?.let(core::challengeWith) }

    fun pick(picked: Exercise) {
        id = picked.id
        timed = picked.timed
    }
    Sheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding().animateContentSize(), Arrangement.spacedBy(14.dp)) {
            Headline(extra?.name ?: fixed?.name ?: t[T.ExtraWhat], style = MaterialTheme.typography.headlineSmall)
            if (extra == null && fixed == null) Column {
                // What was found in the library stands in front, so that it shows what is chosen.
                Choices(listOfNotNull(exercise?.takeIf { e -> suggested.none { it.id == e.id } }) + suggested, { it.id == id }, { it.name }, onPick = ::pick)
                Flush({ searching = true }) { Text(t[T.ExtraOther]) }
            }
            CountIn(timed) { timed = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (timed) NumberField(t[T.Minutes], minutes, { minutes = it.take(3) }, Modifier.weight(1f), whole = true)
                NumberField(t[if (timed) T.Seconds else T.RepsLong], units, { units = it.take(4) }, Modifier.weight(1f), whole = true, last = !heavy)
            }
            if (heavy) NumberField(t[T.ExtraKg], kg, { kg = it }, Modifier.fillMaxWidth(), last = true)
            DayLine(t[T.LiftWhen], day, today) { day = it }
            if (challenge != null) LeadPanel(t.title(challenge), t[T.ExtraChallenge]) { onDismiss(); go.open(Route.Challenge(challenge.id)) }
            Go(t[T.Save], {
                val kept = if (extra != null) book.change(extra, amount ?: 0, timed, weight, day) else exercise != null && book.add(exercise, amount ?: 0, timed, weight, day)
                if (kept) {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onDismiss()
                    onKept()
                }
            }, enabled = ready, icon = R.drawable.ic_check)
            if (extra != null) Flush({ deleting = true }) { Text(t[T.Delete]) }
        }
    }
    if (searching) ExercisePicker(t[T.LiftWhich], { searching = false }, ::pick)
    if (deleting && extra != null) Confirm("${t[T.Delete]}: ${t.done(extra)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { onDismiss(); book.delete(extra.id) }
}
