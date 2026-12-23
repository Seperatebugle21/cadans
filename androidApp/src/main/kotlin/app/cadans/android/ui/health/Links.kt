package app.cadans.android.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.health.Pattern
import app.cadans.health.PatternKind
import app.cadans.home.Place
import app.cadans.text.T

/** What goes together over the past year, and what was compared without showing anything. */
@Composable
fun LinksScreen(go: Navigator) {
    val t = LocalTexts.current
    val all = live { it.patterns.comparisons() }
    Screen(t[T.LinksTitle], go::back) {
        if (all == null) return@Screen
        val found = all.mapNotNull { it.pattern }
        val others = all.filter { it.pattern == null }
        item { Quiet(t[if (found.isEmpty()) T.LinksEmpty else T.LinksNote], Modifier.padding(bottom = 4.dp)) }
        found.forEach { pattern -> item { PatternCard(pattern) } }
        if (others.isNotEmpty()) item {
            Section(t[T.PatternOthers]) {
                others.forEachIndexed { index, one ->
                    if (index > 0) Rule()
                    Line(t.of(one.kind), "", t.state(one))
                }
            }
        }
    }
}

private val PatternKind.place get() = when (this) {
    PatternKind.SleepAndTraining, PatternKind.FoodAndTraining -> Place.Training
    PatternKind.SleepAndEnergy -> Place.Friends
    PatternKind.SleepAndFood -> Place.Food
    PatternKind.TrainingAndSleep -> Place.Sky
}

/** A pattern in one sentence, with the two averages it comes from. */
@Composable
private fun PatternCard(pattern: Pattern) = Painted(pattern.kind.place) {
    val t = LocalTexts.current
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(24.dp)) {
        Text(t.of(pattern.kind), style = MaterialTheme.typography.titleMedium)
        Headline(t.title(pattern), Modifier.padding(top = 6.dp, bottom = 18.dp), MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (high in listOf(false, true)) Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                Fitted(t.value(pattern, high), style = Figure.medium)
                Text(t.side(pattern, high), style = MaterialTheme.typography.titleSmall)
                Quiet(t.with(T.PatternDays, if (high) pattern.highDays else pattern.lowDays))
            }
        }
        Quiet(t.measured(pattern.kind), Modifier.padding(top = 16.dp))
        Quiet(t.with(T.LinkStrength, t.of(pattern.link.strength), pattern.link.days))
    }
}
