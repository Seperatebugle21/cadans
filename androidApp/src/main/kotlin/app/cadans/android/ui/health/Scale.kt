package app.cadans.android.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Quiet
import app.cadans.text.T

/** Five steps that grow like the strokes of the logo. Tapping the chosen one clears the answer. */
@Composable
fun Scale(title: String, low: String, high: String, value: Int?, onPick: (Int?) -> Unit) {
    val t = LocalTexts.current
    val color = LocalDomains.current.recover
    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            (1..5).forEach { step ->
                Box(
                    Modifier.weight(1f).height(60.dp).clip(MaterialTheme.shapes.small)
                        .selectable(value == step, role = Role.RadioButton) { onPick(if (value == step) null else step) }
                        .semantics { contentDescription = t.with(T.AnswerOf, title, step) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val on = value != null && step <= value
                    Box(Modifier.fillMaxWidth().height((20 + step * 8).dp).clip(MaterialTheme.shapes.small).background(if (on) color else MaterialTheme.colorScheme.surfaceContainerHighest))
                }
            }
        }
        Row {
            Quiet(low, Modifier.weight(1f))
            Quiet(high)
        }
    }
}
