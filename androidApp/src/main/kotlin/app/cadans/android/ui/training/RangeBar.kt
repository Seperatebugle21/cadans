package app.cadans.android.ui.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.animated
import app.cadans.android.ui.parts.rememberGrowth

/** A bar over the recommended range, which is drawn as a band behind it. */
@Composable
fun RangeBar(label: String, value: Double, range: IntRange, amount: String, verdict: String) {
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val shown = animated(value / maxOf(range.last * 1.5, value))
    val end = maxOf(range.last * 1.5, value)
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(mergeDescendants = true) { }) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(amount, style = MaterialTheme.typography.titleMedium)
        }
        Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(28.dp)) {
            fun x(v: Number) = (v.toDouble() / end * size.width).toFloat()
            drawRoundRect(ground.panel, Offset(x(range.first), 0f), Size(x(range.last) - x(range.first), size.height), CornerRadius(12.dp.toPx()))
            val inside = 7.dp.toPx()
            if (value > 0) drawRoundRect(ground.mark, Offset(0f, inside), Size((size.width * shown * grown()).coerceAtLeast(size.height - 2 * inside), size.height - 2 * inside), CornerRadius(size.height / 2))
        }
        Quiet(verdict)
    }
}
