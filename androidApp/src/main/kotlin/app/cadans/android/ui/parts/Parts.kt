package app.cadans.android.ui.parts

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.text.T
import kotlin.math.roundToInt

val PageWidth = 680.dp
val WideFrom = 840.dp

/** The same edge as the title in the bar. */
val Edge = 16.dp

/**
 * A screen with a title bar. The content starts under the title and keeps a readable width. On a
 * phone [lead] comes before it and [trail] after it, on a wide window both stand next to it.
 */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {},
    fab: @Composable () -> Unit = {},
    snackbar: @Composable () -> Unit = {},
    lead: @Composable (ColumnScope.() -> Unit)? = null,
    trail: @Composable (ColumnScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val t = LocalTexts.current
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection).imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { if (onBack != null) Action(R.drawable.ic_arrow_back, t[T.Back], onBack) },
                actions = actions,
                scrollBehavior = scroll,
            )
        },
        bottomBar = bottom,
        floatingActionButton = fab,
        snackbarHost = snackbar,
    ) { inner ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WideFrom && (lead != null || trail != null)
            val top = inner.calculateTopPadding() + 4.dp
            val end = inner.calculateBottomPadding() + 32.dp
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LazyColumn(
                    Modifier.weight(1f, fill = false).widthIn(max = PageWidth).fillMaxHeight(),
                    contentPadding = PaddingValues(start = Edge, end = Edge, top = top, bottom = end),
                ) {
                    // No keys here: a list holds on to the item with the key it showed first, and
                    // would jump to the end when the content arrives above it.
                    if (!wide && lead != null) item { Column(content = lead) }
                    content()
                    if (!wide && trail != null) item { Column(content = trail) }
                }
                if (wide) Column(Modifier.width(400.dp).verticalScroll(rememberScrollState()).padding(top = top, bottom = end, end = Edge)) {
                    lead?.invoke(this)
                    if (lead != null && trail != null) Rule()
                    trail?.invoke(this)
                }
            }
        }
    }
}

/** A text button whose text lines up with the text around it. */
@Composable
fun Flush(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    TextButton(onClick, modifier.offset(x = (-12).dp), enabled = enabled, content = content)

@Composable
fun Action(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick) { Icon(painterResource(icon), label) }
}

@Composable
fun Glyph(@DrawableRes icon: Int, tint: Color, modifier: Modifier = Modifier) = Icon(painterResource(icon), null, modifier.size(20.dp), tint)

/** A part of a page: an icon with a title, its content, and space instead of a box around it. */
@Composable
fun Section(
    title: String,
    @DrawableRes icon: Int? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    onOpen: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp)) {
        val header = if (onOpen != null) Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onOpen) else Modifier
        Row(header.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Glyph(icon, tint)
                Spacer(Modifier.width(8.dp))
            }
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            trailing?.invoke()
            if (onOpen != null) Glyph(R.drawable.ic_chevron_right, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

@Composable
fun Rule() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)

/** How far along something is. Beyond the goal the bar simply stays full; the text says by how much. */
@Composable
fun Meter(value: Double, goal: Double, color: Color, label: String, modifier: Modifier = Modifier) {
    val share = if (goal > 0) (value / goal).coerceIn(0.0, 1.0).toFloat() else 0f
    val shown by animateFloatAsState(share, if (LocalReducedMotion.current) snap() else tween(250), label = "meter")
    BoxWithConstraints(
        modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(color.copy(alpha = 0.2f))
            .clearAndSetSemantics {
                contentDescription = label
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(share, 0f..1f)
            },
    ) {
        Box(Modifier.width(maxWidth * shown).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** Text on the left, a value on the right. */
@Composable
fun Line(label: String, value: String, note: String? = null, onClick: (() -> Unit)? = null, @DrawableRes icon: Int? = null, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val click = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(click.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Glyph(icon, tint)
            Spacer(Modifier.width(12.dp))
        }
        val name = @Composable { modifier: Modifier ->
            Column(modifier) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                if (note != null) Quiet(note)
            }
        }
        val amount = @Composable { Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End) }
        if (LocalDensity.current.fontScale > 1.3f) {
            // With large text the value goes below the name when both do not fit, instead of breaking words.
            FlowRow(Modifier.weight(1f), Arrangement.SpaceBetween) { name(Modifier.padding(end = 12.dp)); amount() }
        } else {
            name(Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            amount()
        }
    }
}

/** A row that opens something. */
@Composable
fun Entry(title: String, note: String? = null, @DrawableRes icon: Int? = null, tint: Color = MaterialTheme.colorScheme.primary, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    ListItem(
        onClick,
        supportingContent = note?.let { { Text(it) } },
        leadingContent = icon?.let { { Glyph(it, tint) } },
        trailingContent = trailing ?: { Glyph(R.drawable.ic_chevron_right, MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) { Text(title) }
}

/** How hard something felt, from 1 to 10. */
@Composable
fun Effort(value: Int, onChange: (Int) -> Unit) {
    val t = LocalTexts.current
    val state = rememberSliderState(value.toFloat(), 8, 1f..10f)
    val spoken = t.with(T.EffortValue, value)
    Column {
        Text(spoken, style = Figure.small)
        Slider(state, { state.value = it; onChange(state.value.roundToInt()) }, Modifier.semantics { stateDescription = spoken })
        Quiet(t[T.EffortScale])
    }
}

/** Tells what will be here and offers the way to get there. */
@Composable
fun Empty(title: String?, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
        Quiet(body)
        if (action != null) Button(onAction, Modifier.padding(top = 8.dp)) { Text(action) }
    }
}

@Composable
fun <V> Choices(options: List<V>, selected: (V) -> Boolean, name: (V) -> String, onPick: (V) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> FilterChip(selected(option), { onPick(option) }, { Text(name(option)) }) }
    }
}

@Composable
fun NumberField(label: String, text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, unit: String? = null, whole: Boolean = false, error: String? = null, last: Boolean = false) {
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.isNumberInput(whole)) onChange(it) },
        modifier = modifier,
        label = { Text(label) },
        suffix = unit?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (whole) KeyboardType.Number else KeyboardType.Decimal, imeAction = if (last) ImeAction.Done else ImeAction.Next),
    )
}

private fun CharSequence.isNumberInput(whole: Boolean) = length <= 9 && all { it.isDigit() || (!whole && it in ",.") }

/** For dialogs: there the text field above keeps laying itself out and never settles, this newer one does. */
@Composable
fun DialogNumberField(label: String, state: TextFieldState, modifier: Modifier = Modifier, unit: String? = null, error: String? = null) {
    OutlinedTextField(
        state = state,
        modifier = modifier,
        label = { Text(label) },
        suffix = unit?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        inputTransformation = { if (!asCharSequence().isNumberInput(whole = false)) revertAllChanges() },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}

@Composable
fun Stepper(label: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton({ onChange((value - step).coerceIn(range)) }, enabled = value > range.first) { Icon(painterResource(R.drawable.ic_remove), "$label −$step") }
        Text(t.number(value.toDouble()), Modifier.widthIn(min = 40.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
        IconButton({ onChange((value + step).coerceIn(range)) }, enabled = value < range.last) { Icon(painterResource(R.drawable.ic_add), "$label +$step") }
    }
}

/** Asks before something that is hard to take back. */
@Composable
fun Confirm(title: String, body: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val t = LocalTexts.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
    )
}

@Composable
fun rememberDraft(vararg keys: Any?, initial: () -> String) = rememberSaveable(*keys) { mutableStateOf(initial()) }

/** Shows a list in one block, with hairlines between the rows. */
fun <V> LazyListScope.rows(items: List<V>, key: ((V) -> Any)? = null, row: @Composable (V) -> Unit) {
    items(items.size, key = key?.let { k -> { k(items[it]) } }) { index ->
        Column(Modifier.animateItem()) {
            if (index > 0) Rule()
            row(items[index])
        }
    }
}
