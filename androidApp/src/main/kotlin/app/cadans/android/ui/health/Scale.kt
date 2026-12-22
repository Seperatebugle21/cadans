package app.cadans.android.ui.health

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.bounce
import app.cadans.text.T

/** Five steps that grow like the strokes of the logo. Tapping the chosen one clears the answer. */
@Composable
fun Scale(title: String, low: String, high: String, value: Int?, onPick: (Int?) -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val haptics = LocalHapticFeedback.current
    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            (1..5).forEach { step ->
                val on = value != null && step <= value
                val color by animateColorAsState(if (on) ground.action else ground.panel, label = "step")
                val tall by animateFloatAsState((28 + step * 12) * (if (value == step) 1.14f else 1f), bounce(), label = "tall")
                Box(
                    Modifier.weight(1f).height(104.dp).selectable(value == step, role = Role.RadioButton) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onPick(if (value == step) null else step)
                    }.semantics { contentDescription = t.with(T.AnswerOf, title, step) },
                    contentAlignment = Alignment.BottomCenter,
                ) { Box(Modifier.fillMaxWidth().height(tall.dp).background(color, RoundedCornerShape(24.dp))) }
            }
        }
        Row {
            Quiet(low, Modifier.weight(1f))
            Quiet(high)
        }
    }
}
