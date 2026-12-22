package app.cadans.android.ui.parts

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.cadans.android.ui.LocalTexts
import app.cadans.text.T
import kotlinx.datetime.LocalDate

private const val DAY_MS = 86_400_000L

@Composable
fun DayPicker(day: LocalDate?, latest: LocalDate, onDismiss: () -> Unit, typed: Boolean = false, earliest: LocalDate? = null, onPick: (LocalDate) -> Unit) {
    val t = LocalTexts.current
    val state = rememberDatePickerState(
        initialSelectedDateMillis = day?.let { it.toEpochDays() * DAY_MS },
        yearRange = (earliest?.year ?: (latest.year - 110))..latest.year,
        initialDisplayMode = if (typed) DisplayMode.Input else DisplayMode.Picker,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest.toEpochDays() * DAY_MS && (earliest == null || utcTimeMillis >= earliest.toEpochDays() * DAY_MS)
            override fun isSelectableYear(year: Int) = year <= latest.year && year >= (earliest?.year ?: 0)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ state.selectedDateMillis?.let { onPick(LocalDate.fromEpochDays(it / DAY_MS)) }; onDismiss() }, enabled = state.selectedDateMillis != null) { Text(t[T.Done]) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
    ) { DatePicker(state) }
}

@Composable
fun TimePick(minuteOfDay: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val t = LocalTexts.current
    val state = rememberTimePickerState(minuteOfDay / 60, minuteOfDay % 60, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onPick(state.hour * 60 + state.minute); onDismiss() }) { Text(t[T.Done]) } },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
        text = { Column { TimePicker(state) } },
    )
}

@Composable
fun DayLine(label: String, day: LocalDate, latest: LocalDate, earliest: LocalDate? = null, onPick: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Line(label, LocalTexts.current.relative(day), onClick = { open = true })
    if (open) DayPicker(day, latest, { open = false }, earliest = earliest, onPick = onPick)
}

@Composable
fun TimeLine(label: String, minuteOfDay: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Line(label, clockOf(minuteOfDay), onClick = { open = true })
    if (open) TimePick(minuteOfDay, { open = false }, onPick)
}

fun clockOf(minuteOfDay: Int): String = "${minuteOfDay / 60}:${(minuteOfDay % 60).toString().padStart(2, '0')}"
