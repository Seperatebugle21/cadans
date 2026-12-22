package app.cadans.android.ui.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.parts.Quiet

/** A bar over the recommended range, which is drawn as a band behind it. */
@Composable
fun RangeBar(label: String, value: Double, range: IntRange, amount: String, verdict: String) {
    val color = LocalDomains.current.train
    val band = MaterialTheme.colorScheme.outlineVariant
    val end = maxOf(range.last * 1.5, value)
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) { }) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(amount, style = MaterialTheme.typography.bodyLarge)
        }
        Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(18.dp)) {
            fun x(v: Number) = (v.toDouble() / end * size.width).toFloat()
            drawRoundRect(band, Offset(x(range.first), 0f), Size(x(range.last) - x(range.first), size.height), CornerRadius(4.dp.toPx()))
            if (value > 0) drawRoundRect(color, Offset(0f, size.height / 2 - 4.dp.toPx()), Size(x(value), 8.dp.toPx()), CornerRadius(4.dp.toPx()))
        }
        Quiet(verdict)
    }
}
