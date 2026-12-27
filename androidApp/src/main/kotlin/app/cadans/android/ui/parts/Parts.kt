package app.cadans.android.ui.parts

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.StatusBarOn
import app.cadans.text.T
import kotlin.math.roundToInt

val PageWidth = 680.dp
val WideFrom = 840.dp

/** The same edge everywhere. */
val Edge = 20.dp

/** Room that the bar with the parts of the app takes at the bottom of a screen. */
val LocalBarRoom = compositionLocalOf { 0.dp }

/** Large text that never breaks inside a word: it becomes smaller until the longest word fits. */
private data class WholeWords(val most: TextUnit, val least: TextUnit = 11.sp) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = most
        while (size > least) {
            val layout = performLayout(constraints, text, size)
            val broken = (0 until layout.lineCount - 1).any { val end = layout.getLineEnd(it); end in 1 until text.length && !text[end - 1].isWhitespace() && (text[end].isLetterOrDigit() && text[end - 1] !in "-/") }
            if (!broken && !layout.hasVisualOverflow) return size
            size *= 0.93f
        }
        return least
    }
}

@Composable
fun Headline(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displaySmall, color: Color = LocalContentColor.current) =
    Fitted(text, modifier.semantics { heading() }, style, color)

/** Text that becomes smaller rather than break a word. */
@Composable
fun Fitted(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = LocalContentColor.current, lines: Int = Int.MAX_VALUE) =
    Text(text, modifier, color = color, style = style, autoSize = WholeWords(style.fontSize), maxLines = lines)

/** Lets everything in a list come up one after the other when the screen opens. */
private class Arriving(private val inner: LazyListScope) : LazyListScope by inner {
    private var count = 0

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val order = count++
        inner.item(key, contentType) { Column(Modifier.arrive(order)) { this@item.content() } }
    }

    override fun items(count: Int, key: ((index: Int) -> Any)?, contentType: (index: Int) -> Any?, itemContent: @Composable LazyItemScope.(index: Int) -> Unit) {
        val order = this.count
        this.count += count
        inner.items(count, key, contentType) { index -> Column(Modifier.arrive(order + index)) { this@items.itemContent(index) } }
    }
}

/**
 * A screen that is one field of colour with a large title. When the title scrolls away, a small one takes its
 * place at the top. On a phone [lead] comes before the content and [trail] after it, on a wide window both stand next to it.
 */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {},
    snackbar: @Composable () -> Unit = {},
    lead: @Composable (ColumnScope.() -> Unit)? = null,
    trail: @Composable (ColumnScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val ground = LocalGround.current
    val list = rememberLazyListState()
    val away by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 120 } }
    val arrival = rememberArrival()
    StatusBarOn(ground)
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = ground.field,
        contentColor = ground.ink,
        topBar = { TopRow(title.takeIf { away }, onBack, actions) },
        bottomBar = bottom,
        snackbarHost = { Box(Modifier.padding(bottom = LocalBarRoom.current)) { snackbar() } },
    ) { inner ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WideFrom && (lead != null || trail != null)
            val top = inner.calculateTopPadding()
            val end = inner.calculateBottomPadding() + LocalBarRoom.current + 32.dp
            CompositionLocalProvider(LocalArrival provides arrival) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    LazyColumn(
                        Modifier.weight(1f, fill = false).widthIn(max = PageWidth).fillMaxHeight(),
                        list,
                        contentPadding = PaddingValues(start = Edge, end = Edge, top = top, bottom = end),
                    ) {
                        // No keys here: a list holds on to the item with the key it showed first, and
                        // would jump to the end when the content arrives above it.
                        Arriving(this).run {
                            item { Headline(title, Modifier.padding(top = 4.dp, bottom = 16.dp)) }
                            if (!wide && lead != null) item { Column(content = lead) }
                            content()
                            if (!wide && trail != null) item { Column(content = trail) }
                        }
                    }
                    if (wide) Column(Modifier.width(420.dp).verticalScroll(rememberScrollState()).padding(top = top, bottom = end, end = Edge).arrive(2)) {
                        lead?.invoke(this)
                        trail?.invoke(this)
                    }
                }
            }
        }
    }
}

/** The row above a screen: back, a small title once the large one is gone, and what else can be done. */
@Composable
fun TopRow(title: String?, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit, back: Color = LocalGround.current.field) {
    val ground = LocalGround.current
    val cover by animateFloatAsState(if (title != null) 1f else 0f, settle(), label = "cover")
    Row(
        Modifier.fillMaxWidth().drawBehind { drawRect(back, alpha = cover.coerceIn(0f, 1f)) }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = 64.dp).padding(horizontal = Edge - 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) Round(R.drawable.ic_arrow_back, LocalTexts.current[T.Back], onBack)
        AnimatedContent(title, Modifier.weight(1f).padding(horizontal = 12.dp), { (slideInVertically(settle()) { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) }, label = "title") { shown ->
            // The large title is the one that is read out.
            Text(shown ?: "", Modifier.fillMaxWidth().clearAndSetSemantics { }, color = ground.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
        }
        actions()
    }
}

@Composable
fun Glyph(@DrawableRes icon: Int, tint: Color = LocalContentColor.current, modifier: Modifier = Modifier) =
    Icon(painterResource(icon), null, modifier.defaultMinSize(22.dp, 22.dp), tint)

/** A part of a page: a title, its content, and space instead of a box around it. */
@Composable
fun Section(title: String, onOpen: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp)) {
        val header = if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier
        Row(header.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            trailing?.invoke()
            if (onOpen != null) Arrow()
        }
        content()
    }
}

/** Tells that a row opens something. */
@Composable
fun Arrow() {
    val ground = LocalGround.current
    Box(Modifier.size(36.dp).background(ground.panel, CircleShape), contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_arrow_forward, ground.ink, Modifier.size(18.dp)) }
}

/** A quiet block for things that belong together. Buttons, fields and meters on it are a step darker, or they would disappear. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color = LocalGround.current.panel, content: @Composable ColumnScope.() -> Unit) {
    val touch = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    val ground = LocalGround.current
    CompositionLocalProvider(LocalGround provides ground.copy(panel = ground.ink.copy(alpha = 0.09f).compositeOver(color))) {
        Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).then(touch).background(color).padding(20.dp), content = content)
    }
}

/** A card with one line and what it is about, that leads to a page. */
@Composable
fun LeadPanel(title: String, note: String, modifier: Modifier = Modifier, onOpen: () -> Unit) = Panel(modifier, onOpen) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Quiet(note)
        }
        Arrow()
    }
}

@Composable
fun Rule() = Box(Modifier.fillMaxWidth().height(1.5.dp).background(LocalGround.current.rule))

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = LocalGround.current.quiet, textAlign = align)

/** Text on the left, a value on the right. */
@Composable
fun Line(label: String, value: String, note: String? = null, onClick: (() -> Unit)? = null, @DrawableRes icon: Int? = null) {
    val click = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(click.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Glyph(icon)
            Spacer(Modifier.width(14.dp))
        }
        val large = LocalDensity.current.fontScale > 1.3f
        val name = @Composable { modifier: Modifier ->
            Column(modifier) {
                if (large) Fitted(label, style = MaterialTheme.typography.titleMedium) else Text(label, style = MaterialTheme.typography.titleMedium)
                if (note != null) Quiet(note)
            }
        }
        val amount = @Composable { Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End) }
        if (large || value.length > 14) {
            // The value goes below the name when both do not fit, instead of breaking words.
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
fun Entry(title: String, note: String? = null, @DrawableRes icon: Int? = null, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Glyph(icon)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Fitted(title, style = MaterialTheme.typography.titleMedium)
            if (note != null) Fitted(note, style = MaterialTheme.typography.bodyMedium, color = LocalGround.current.quiet)
        }
        if (trailing != null) trailing() else Arrow()
    }
}

/** How hard something felt, from 1 to 10: ten bars that grow taller. Tap or drag. Without an answer nothing is chosen. */
@Composable
fun Effort(value: Int?, onChange: (Int) -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val haptics = LocalHapticFeedback.current
    val spoken = value?.let { t.with(T.EffortValue, it) } ?: t[T.NotAnswered]
    val pick by rememberUpdatedState { new: Int -> if (new != value) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onChange(new) } }
    Column {
        Rolling(value?.toString() ?: "–", Figure.large, Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().height(96.dp).pointerInput(Unit) {
                awaitEachGesture {
                    var x: Float? = awaitFirstDown().position.x
                    while (x != null) {
                        pick((x / size.width * 10).toInt().coerceIn(0, 9) + 1)
                        val change = awaitPointerEvent().changes.first()
                        change.consume()
                        x = change.position.x.takeIf { change.pressed }
                    }
                }
            }.clearAndSetSemantics {
                stateDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo((value ?: 1).toFloat(), 1f..10f, 8)
                setProgress { pick(it.roundToInt().coerceIn(1, 10)); true }
            },
            Arrangement.spacedBy(6.dp), Alignment.Bottom,
        ) {
            for (step in 1..10) {
                val color by animateColorAsState(if (step <= (value ?: 0)) ground.mark else ground.panel, label = "effort")
                val tall by animateFloatAsState((0.3f + 0.7f * step / 10) * (if (step == value) 1f else 0.86f), bounce(), label = "tall")
                Box(Modifier.weight(1f).fillMaxHeight(tall.coerceIn(0f, 1f)).background(color, CircleShape))
            }
        }
        Quiet(t[T.EffortScale], Modifier.padding(top = 10.dp))
    }
}

/** Tells what will be here and offers the way to get there. */
@Composable
fun Empty(title: String?, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, color = LocalGround.current.quiet, style = MaterialTheme.typography.bodyLarge)
        if (action != null) Button(onAction, Modifier.padding(top = 8.dp)) { Text(action) }
    }
}

/** A few choices next to each other. The filled pill slides to the chosen one. */
@Composable
fun <V> Segments(options: List<V>, selected: V, name: (V) -> String, onPick: (V) -> Unit) {
    val ground = LocalGround.current
    val place by animateFloatAsState(options.indexOf(selected).toFloat(), settle(), label = "segment")
    // Next to each other only while the words fit.
    if (LocalDensity.current.fontScale > 1.3f) return Choices(options, { it == selected }, name, onPick = onPick)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).background(ground.panel, CircleShape).padding(4.dp).drawBehind {
            val one = size.width / options.size
            drawRoundRect(ground.action, Offset(one * place, 0f), Size(one, size.height), CornerRadius(size.height / 2))
        },
    ) {
        options.forEach { option ->
            val ink by animateColorAsState(if (option == selected) ground.onAction else ground.ink, label = "segment ink")
            Box(Modifier.weight(1f).clip(CircleShape).selectable(option == selected, role = Role.Tab) { onPick(option) }.heightIn(min = 48.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text(name(option), color = ink, maxLines = 1, style = MaterialTheme.typography.labelLarge, autoSize = TextAutoSize.StepBased(10.sp, 16.sp, 0.5.sp))
            }
        }
    }
}

/** Something that is on or off, with a round mark that jumps in. */
@Composable
fun Tick(on: Boolean, modifier: Modifier = Modifier, size: Dp = 32.dp, enabled: Boolean = true) {
    val ground = LocalGround.current
    val grown by animateFloatAsState(if (on) 1f else 0f, if (LocalReducedMotion.current) snap() else bounce(), label = "tick")
    Box(modifier.size(size).border(2.5.dp, if (enabled) ground.ink else ground.outline, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).graphicsLayer { scaleX = grown; scaleY = grown }.background(ground.action, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(size * 0.62f), ground.onAction)
        }
    }
}

private val fieldShape = RoundedCornerShape(24.dp)

@Composable
private fun fieldColors(): TextFieldColors {
    val ground = LocalGround.current
    val back = ground.ink.copy(alpha = 0.1f)
    return TextFieldDefaults.colors(
        focusedContainerColor = back, unfocusedContainerColor = back, errorContainerColor = back, disabledContainerColor = back,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
        focusedLabelColor = ground.quiet, unfocusedLabelColor = ground.quiet, focusedPlaceholderColor = ground.quiet, unfocusedPlaceholderColor = ground.quiet,
        focusedLeadingIconColor = ground.ink, unfocusedLeadingIconColor = ground.ink, focusedTrailingIconColor = ground.ink, unfocusedTrailingIconColor = ground.ink,
        focusedSuffixColor = ground.quiet, unfocusedSuffixColor = ground.quiet, cursorColor = ground.ink,
    )
}

/** A line springs around the field where somebody types, or stays there in red when something is wrong. */
@Composable
private fun Modifier.ring(source: InteractionSource, wrong: Boolean): Modifier {
    val ground = LocalGround.current
    val focused by source.collectIsFocusedAsState()
    val line by animateFloatAsState(if (focused || wrong) 1f else 0f, settle(), label = "ring")
    return drawWithContent {
        drawContent()
        val wide = 2.5.dp.toPx() * line
        // A message about what is wrong stands under the field and stays outside.
        if (wide > 0.1f) drawRoundRect(if (wrong) ground.error else ground.ink, Offset(wide / 2, wide / 2), Size(size.width - wide, minOf(size.height, if (wrong) 56.dp.toPx() else size.height) - wide), CornerRadius(24.dp.toPx()), Stroke(wide))
    }
}

@Composable
fun Field(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, label: @Composable (() -> Unit)? = null, placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null, trailingIcon: @Composable (() -> Unit)? = null, suffix: @Composable (() -> Unit)? = null, supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false, enabled: Boolean = true, singleLine: Boolean = false, minLines: Int = 1, keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default, textStyle: TextStyle = LocalTextStyle.current,
) {
    val source = remember { MutableInteractionSource() }
    TextField(
        value, onValueChange, modifier.ring(source, isError), enabled = enabled, textStyle = textStyle, label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon, suffix = suffix,
        supportingText = supportingText, isError = isError, singleLine = singleLine, minLines = minLines, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, interactionSource = source, shape = fieldShape, colors = fieldColors(),
    )
}

/** For dialogs: there the field above keeps laying itself out and never settles, this newer one does. */
@Composable
fun Field(
    state: TextFieldState, modifier: Modifier = Modifier, label: @Composable (() -> Unit)? = null, suffix: @Composable (() -> Unit)? = null, supportingText: @Composable (() -> Unit)? = null, isError: Boolean = false,
    inputTransformation: InputTransformation? = null, lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val source = remember { MutableInteractionSource() }
    TextField(
        state, modifier.ring(source, isError), label = label?.let { { it() } }, suffix = suffix, supportingText = supportingText, isError = isError, inputTransformation = inputTransformation,
        lineLimits = lineLimits, keyboardOptions = keyboardOptions, interactionSource = source, shape = fieldShape, colors = fieldColors(),
    )
}

/** Tapping it selects everything, so that typing replaces the number that was there. */
@Composable
fun NumberField(label: String, text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, unit: String? = null, whole: Boolean = false, error: String? = null, last: Boolean = false) {
    var typed by remember { mutableStateOf(TextFieldValue(text)) }
    val value = if (typed.text == text) typed else TextFieldValue(text, TextRange(text.length))
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // In Android 8 the first field of a window has the focus before anybody touched it. The first tap counts there too.
    var touched by remember { mutableStateOf(false) }
    fun all(of: TextFieldValue) = of.copy(selection = TextRange(0, of.text.length))
    LaunchedEffect(focused) { if (focused) typed = all(value) else touched = false }
    TextField(
        value,
        {
            if (it.text.isNumberInput(whole)) {
                typed = if (it.text == text && focused && !touched) all(it) else it
                touched = true
                if (it.text != text) onChange(it.text)
            }
        },
        modifier.ring(source, error != null),
        label = { Text(label) },
        suffix = unit?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (whole) KeyboardType.Number else KeyboardType.Decimal, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        interactionSource = source,
        shape = fieldShape,
        colors = fieldColors(),
    )
}

/** A barcode has up to 14 digits. */
private fun CharSequence.isNumberInput(whole: Boolean) = length <= 14 && all { it.isDigit() || (!whole && it in ",.") }

@Composable
fun DialogNumberField(label: String, state: TextFieldState, modifier: Modifier = Modifier, unit: String? = null, error: String? = null) {
    Field(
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
fun Stepper(label: String, value: Int, range: IntRange, step: Int = 1, format: ((Int) -> String)? = null, onChange: (Int) -> Unit) {
    val t = LocalTexts.current
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Round(R.drawable.ic_remove, "$label −$step", { onChange((value - step).coerceIn(range)) }, enabled = value > range.first)
            Box(Modifier.widthIn(min = 76.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Rolling(format?.invoke(value) ?: t.number(value.toDouble()), Figure.small) }
            Round(R.drawable.ic_add, "$label +$step", { onChange((value + step).coerceIn(range)) }, enabled = value < range.last)
        }
    }
}

/** Comes up from below with everything on it, never half. */
@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        CompositionLocalProvider(LocalGround provides LocalGround.current.onSheet) { content() }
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

/** The button that deletes one entry. It asks first, and only a second tap deletes. */
@Composable
fun Trash(name: String, onDelete: () -> Unit) {
    val t = LocalTexts.current
    var asking by remember { mutableStateOf(false) }
    Action(R.drawable.ic_delete, "${t[T.Delete]}: $name") { asking = true }
    if (asking) Confirm("${t[T.Delete]}: $name", t[T.DeleteBody], t[T.Delete], { asking = false }, onDelete)
}

@Composable
fun rememberDraft(vararg keys: Any?, initial: () -> String) = rememberSaveable(*keys) { mutableStateOf(initial()) }

/** Shows a list in one block, with thin lines between the rows. */
fun <V> LazyListScope.rows(items: List<V>, key: ((V) -> Any)? = null, row: @Composable (V) -> Unit) {
    items(items.size, key = key?.let { k -> { k(items[it]) } }) { index ->
        Column(Modifier.animateItem()) {
            if (index > 0) Rule()
            row(items[index])
        }
    }
}
