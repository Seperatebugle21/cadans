package app.cadans.android.ui.training

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.camera.hasCamera
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Night
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.StatusBarOn
import app.cadans.android.ui.groundOf
import app.cadans.android.ui.parts.Barbell
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Celebration
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Effort
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.ExerciseTile
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.Tick
import app.cadans.android.ui.parts.animated
import app.cadans.android.ui.parts.bounce
import app.cadans.android.ui.parts.rememberParty
import app.cadans.android.ui.parts.rising
import app.cadans.android.ui.parts.settle
import app.cadans.android.ui.readDispatcher
import app.cadans.android.workout.TrainingClock
import app.cadans.android.workout.WorkoutService
import app.cadans.home.Place
import app.cadans.model.Exercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.text.T
import app.cadans.text.cheer
import app.cadans.training.CountedMove
import app.cadans.training.Counting
import app.cadans.training.Running
import app.cadans.training.Strength
import app.cadans.training.WorkoutClock
import app.cadans.training.WorkoutSteps
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun WorkoutScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    // Typing changes this copy at once. Every change is also stored, so a crash loses nothing.
    var workout by remember { mutableStateOf(core.training.activeWorkout()) }
    var adding by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { WorkoutService.start(context) }
    LaunchedEffect(Unit) {
        if (workout == null) return@LaunchedEffect go.back()
        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else WorkoutService.start(context)
    }
    val current = workout ?: return

    fun save(new: Workout) {
        workout = new
        core.training.saveWorkout(new)
    }
    val clock = TrainingClock.clock.collectAsStateWithLifecycle().value

    fun change(index: Int, exercise: WorkoutExercise?) {
        val list = current.exercises.toMutableList()
        if (exercise == null) list.removeAt(index) else list[index] = exercise
        save(current.copy(exercises = list))
    }
    val ground = LocalGround.current
    val pages = rememberPagerState(remember { WorkoutSteps.firstOpen(current) }) { current.exercises.size + 1 }
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    val all = current.exercises.sumOf { it.sets.size }
    fun show(page: Int, after: Long = 0) = scope.launch {
        delay(after)
        if (still) pages.scrollToPage(page) else pages.animateScrollToPage(page, animationSpec = settle())
    }

    val party = rememberParty()
    val cheered = remember { mutableSetOf<String>() }

    /** The sets that are done now and were not before can break a record. */
    fun celebrate(before: Workout, after: Workout) = scope.launch {
        val done = before.exercises.flatMap { it.sets }.filter { it.done }.map { it.id }.toSet()
        val new = after.exercises.flatMap { it.sets }.filter { it.done && it.id !in done && it.id !in cheered }
        val record = withContext(readDispatcher) { new.firstNotNullOfOrNull { set -> core.progress.broken(after, set.id)?.let { set.id to it } } } ?: return@launch
        if (cheered.add(record.first)) party.begin(t.cheer(listOf(record.second)))
    }

    fun check(index: Int, set: SetEntry) {
        val done = set.copy(done = !set.done)
        val before = current.exercises[index]
        change(index, before.copy(sets = before.sets.map { if (it.id == set.id) done else it }))
        workout?.let { celebrate(current, it) }
        if (!done.done || done.kind == SetKind.Warmup) return
        val now = workout ?: return
        TrainingClock.set(core, core.training.clocks.after(now, index, core.store.now.ms()))
        WorkoutSteps.goesTo(now, index)?.let { show(it, after = 750) }
    }
    val play = rememberSounds()
    LaunchedEffect(Unit) {
        TrainingClock.attach(core)
        launch {
            // A set in seconds is checked off by the clock itself.
            TrainingClock.turns.collect { turn ->
                workout?.let { celebrate(it, turn.step.workout) }
                workout = turn.step.workout
                val page = turn.step.workout.exercises.indexOfFirst { it.id == turn.step.page }
                if (page >= 0 && page != pages.currentPage) show(page, after = 750)
            }
        }
        while (true) delay(TrainingClock.tick(core, play).coerceAtMost(200))
    }
    val here = current.exercises.getOrNull(pages.settledPage)
    LaunchedEffect(current, here?.id) { TrainingClock.aim(core, current, here?.id.orEmpty()) }
    DisposableEffect(Unit) { onDispose { TrainingClock.aim(core, current, null) } }
    val holding = clock != null && clock.running != Running.Rest
    StatusBarOn(if (holding) groundOf(Place.Night) else ground)
    Box {
        // The screen fills up with every set that is done.
        CompositionLocalProvider(LocalGround provides if (ground.dark) ground else ground.onSheet) {
            Column(
                Modifier.fillMaxSize().background(if (ground.dark) ground.field else ground.sheet).rising(if (all == 0) 0.0 else 1.0 - WorkoutSteps.openSets(current).toDouble() / all, if (ground.dark) Color(0xFF6B2411) else ground.field).imePadding()
                    .then(if (holding) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).heightIn(min = 64.dp).padding(horizontal = Edge - 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Round(R.drawable.ic_arrow_back, t[T.Back], go::back)
                    Box(Modifier.weight(1f).padding(start = 4.dp)) { Elapsed(current.startedAtMs) }
                    SoundButton()
                    Button({ finishing = true }) { Text(t[T.Done]) }
                    Box {
                        Round(R.drawable.ic_more_vert, t[T.More], { menu = true })
                        DropdownMenu(menu, { menu = false }) { DropdownMenuItem({ Text(t[T.DiscardWorkout]) }, { menu = false; discarding = true }) }
                    }
                }
                Steps(current, pages.currentPage)
                HorizontalPager(pages, Modifier.weight(1f), key = { current.exercises.getOrNull(it)?.id ?: "more" }) { page ->
                    val exercise = current.exercises.getOrNull(page)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Edge).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth()) {
                            if (exercise == null) {
                                Headline(current.name, Modifier.padding(top = 8.dp, bottom = 16.dp))
                                Go(t[T.AddExercise], { adding = true }, icon = R.drawable.ic_add)
                            } else ExercisePage(exercise, page, current.exercises.size, go, onChange = { change(page, it) }) { check(page, it) }
                        }
                    }
                }
                BottomPanel(
                    current, current.exercises.getOrNull(pages.currentPage), clock,
                    onSet = { check(pages.currentPage, it) },
                    onNext = { show(it) },
                    onFinish = { finishing = true },
                )
            }
            AnimatedVisibility(holding, enter = if (still) fadeIn() else slideInVertically(settle()) { it }, exit = if (still) fadeOut() else slideOutVertically(settle()) { it }) {
                // The last one stays while the page slides away.
                val last = remember { mutableStateOf(clock) }
                if (holding) last.value = clock
                last.value?.let { Holding(it, current) }
            }
        }
        Celebration(party)
    }
    if (adding) ExercisePicker(t[T.AddExercise], { adding = false }) { save(current.copy(exercises = current.exercises + core.training.added(it))); show(current.exercises.size) }
    if (discarding) Confirm(t[T.DiscardWorkout], t[T.DiscardWorkoutBody], t[T.DiscardWorkout], { discarding = false }) {
        TrainingClock.set(core, null)
        core.training.discard(current.id)
        go.back()
    }
    if (finishing) FinishSheet(current, { finishing = false }) { effort, note ->
        finishing = false
        TrainingClock.set(core, null)
        val finished = core.training.finish(current.copy(note = note.trim()), effort)
        if (finished == null) go.back() else go.replace(Route.WorkoutDetail(finished.workout.id, justFinished = true))
    }
}

@Composable
private fun Elapsed(sinceMs: Long) {
    val core = LocalCore.current
    var now by remember { mutableLongStateOf(core.store.now.ms()) }
    LaunchedEffect(sinceMs) {
        while (true) {
            now = core.store.now.ms()
            delay(1000)
        }
    }
    Fitted(LocalTexts.current.clock(((now - sinceMs) / 1000).toInt()), style = MaterialTheme.typography.titleLarge)
}

/** One stroke for each exercise, filled as far as its sets are done. */
@Composable
private fun Steps(workout: Workout, page: Int) {
    val ground = LocalGround.current
    Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp).clearAndSetSemantics { }, Arrangement.spacedBy(5.dp)) {
        workout.exercises.forEachIndexed { index, exercise ->
            val share = animated(exercise.sets.count { it.done }.toDouble() / exercise.sets.size.coerceAtLeast(1))
            val wide by animateFloatAsState(if (index == page) 2.2f else 1f, settle(), label = "step")
            Box(Modifier.weight(wide.coerceAtLeast(0.1f)).height(8.dp).clip(CircleShape).background(ground.ink.copy(alpha = 0.18f)).drawBehind { drawRoundRect(ground.ink, size = Size(size.width * share, size.height), cornerRadius = CornerRadius(size.height / 2)) })
        }
    }
}

/** What to do now, always in the same place: slide to finish the set, rest, go on or stop. */
@Composable
private fun BottomPanel(workout: Workout, here: WorkoutExercise?, clock: WorkoutClock?, onSet: (SetEntry) -> Unit, onNext: (Int) -> Unit, onFinish: () -> Unit) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val rest = clock?.takeIf { it.running == Running.Rest }
    val open = here?.sets?.firstOrNull { !it.done }
    val index = workout.exercises.indexOf(here)
    val next = if (index >= 0) WorkoutSteps.goesTo(workout, index) else WorkoutSteps.firstOpen(workout).takeIf { WorkoutSteps.openSets(workout) > 0 }
    val counting = here?.let { entry -> WorkoutSteps.counting(remember(entry.exerciseId) { core.training.exercise(entry.exerciseId) }, entry, remember(entry.exerciseId) { core.training.lastSets(entry.exerciseId) }) }
    Painted(Place.Night) {
        val ground = LocalGround.current
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(ground.field).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp), Alignment.Center) {
            val kind = if (rest != null) 0 else if (open != null) 1 else 2
            AnimatedContent(kind, Modifier.widthIn(max = PageWidth).fillMaxWidth(), { (slideInVertically(settle()) { it } + fadeIn()) togetherWith (slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(120))) using SizeTransform(clip = false) { _, _ -> settle() } }, label = "panel") { shown ->
                if (shown == 0 && rest != null) Resting(rest)
                else if (shown == 1 && open != null) {
                    val mark = WorkoutSteps.marks(here.sets)[here.sets.indexOf(open)]
                    val ready = WorkoutSteps.canCheck(open, counting ?: Counting.Reps)
                    if (counting?.timed == true) {
                        val goal = core.training.clocks.planned(workout, here.id)
                        Go(goal?.let { t.with(T.HoldStart, t.held(it)) } ?: t[T.HoldTimer], { TrainingClock.set(core, core.training.clocks.begin(workout, here.id, core.store.now.ms())) }, icon = R.drawable.ic_timer)
                    } else SlideToFinish(t.with(if (ready) T.SlideToFinish else T.FillInFirst, mark), t.set(open).takeIf { ready }, open.id, ready) { onSet(open) }
                } else if (shown == 2) {
                    if (next != null) Go(t[T.NextExercise], { onNext(next) }) else Go(t[T.FinishWorkout], onFinish, icon = R.drawable.ic_check)
                }
            }
        }
    }
}

@Composable
private fun Resting(rest: WorkoutClock) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val ground = LocalGround.current
    val left = shown(rest)
    Column(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.clock(left), Modifier.semantics { contentDescription = t[T.Rest] }, color = Color.White, style = Figure.giant, maxLines = 1, softWrap = false)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(t.next(rest)?.let { t.with(T.RestNext, it) } ?: "", color = ground.quiet, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                if (rest.leadsOn) Text(t[T.StartsItself], color = ground.pop, style = MaterialTheme.typography.titleSmall)
            }
        }
        Meter(left.toDouble(), (rest.total ?: 0).toDouble(), t[T.Rest], color = ground.pop)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            SoftButton({ TrainingClock.longer(core, 30) }) { Text(t[T.AddThirtySeconds]) }
            Button({ TrainingClock.stop(core) }, Modifier.weight(1f)) { Text(t[T.SkipRest]) }
        }
    }
}

/** The seconds of a clock, as they go by. */
@Composable
private fun shown(clock: WorkoutClock): Int {
    val now = LocalCore.current.store.now
    var second by remember(clock) { mutableIntStateOf(clock.shown(now.ms())) }
    LaunchedEffect(clock) {
        while (true) {
            second = clock.shown(now.ms())
            delay(50)
        }
    }
    return second
}

/** A set in seconds takes the whole screen, because the phone lies on the floor next to somebody. */
@Composable
private fun Holding(clock: WorkoutClock, workout: Workout) = Painted(Place.Night) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val ground = LocalGround.current
    val view = LocalView.current
    val second = shown(clock)
    val goal = clock.total?.takeIf { clock.running == Running.Hold }
    val entry = workout.exercises.firstOrNull { it.id == clock.entryId }
    val focus = LocalFocusManager.current
    DisposableEffect(Unit) {
        // Somebody may still be typing when the pause ends.
        focus.clearFocus()
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { TrainingClock.stop(core) }
    Column(
        Modifier.fillMaxSize().background(ground.field).pointerInput(Unit) { }.safeDrawingPadding().padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
    ) {
        Row(Modifier.widthIn(max = PageWidth).fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(clock.next.orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
                entry?.sets?.indexOfFirst { !it.done }?.takeIf { it >= 0 }?.let { n -> Quiet(t.with(T.SetLabel, WorkoutSteps.marks(entry.sets)[n])) }
            }
            SoundButton()
        }
        Column(Modifier.widthIn(max = PageWidth).weight(1f), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(if (clock.running == Running.Ready) t[T.HoldReady] else goal?.let { t.with(T.HoldGoal, t.held(it)) }.orEmpty(), color = ground.quiet, style = MaterialTheme.typography.titleLarge)
            // Has to be readable from the floor.
            Text(if (second < 120) "$second" else t.clock(second), color = if (clock.running == Running.Ready) ground.pop else Color.White, style = Figure.giant.copy(fontSize = 140.sp), maxLines = 1, softWrap = false)
            if (goal != null) Meter((goal - second).toDouble(), goal.toDouble(), t[T.Seconds], color = ground.pop)
        }
        Row(Modifier.widthIn(max = PageWidth).fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (goal != null) SoftButton({ TrainingClock.longer(core, 10) }) { Text(t[T.AddTenSeconds]) }
            Button({ TrainingClock.stop(core) }, Modifier.weight(1f)) { Text(t[T.HoldStop]) }
        }
    }
}

/** A handle that has to go all the way. A screen reader and a keyboard can simply press it. */
@Composable
private fun SlideToFinish(label: String, detail: String?, key: String, enabled: Boolean, onDone: () -> Unit) {
    val ground = LocalGround.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val far = remember(key) { Animatable(0f) }
    var width by remember { mutableIntStateOf(1) }
    val done by rememberUpdatedState(onDone)
    val handle = 64.dp
    val room = with(LocalDensity.current) { (width - (handle + 16.dp).toPx()).coerceAtLeast(1f) }

    fun finish() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch { far.animateTo(1f, settle()) }
        done()
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = handle + 16.dp).clip(CircleShape).background(ground.panel).onSizeChanged { width = it.width }.drawBehind {
            drawRoundRect(ground.pop, alpha = 0.32f, size = Size((handle + 16.dp).toPx() + room * far.value, size.height), cornerRadius = CornerRadius(size.height / 2))
        }.semantics(mergeDescendants = true) {
            role = Role.Button
            if (enabled) onClick { finish(); true } else disabled()
        }.then(
            if (!enabled) Modifier else Modifier.draggable(
                rememberDraggableState { by -> scope.launch { far.snapTo((far.value + by / room).coerceIn(0f, 1f)) } }, Orientation.Horizontal,
                onDragStopped = { speed -> if (far.value > 0.72f || (speed > 2400 && far.value > 0.3f)) finish() else scope.launch { far.animateTo(0f, bounce()) } },
            ),
        ).padding(8.dp),
        Alignment.CenterStart,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = handle + 12.dp, end = 20.dp).graphicsLayer { alpha = 1f - far.value }) {
            if (detail != null) Text(detail, color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(label, color = ground.quiet, style = MaterialTheme.typography.titleSmall)
        }
        Box(Modifier.offset { IntOffset((room * far.value).roundToInt(), 0) }.size(handle).background(if (enabled) ground.pop else ground.panel, CircleShape), Alignment.Center) {
            Icon(painterResource(if (far.value > 0.72f) R.drawable.ic_check else R.drawable.ic_arrow_forward), null, Modifier.size(28.dp), if (enabled) ground.onPop else ground.outline)
        }
    }
}

@Composable
private fun ExercisePage(entry: WorkoutExercise, index: Int, count: Int, go: Navigator, onChange: (WorkoutExercise?) -> Unit, onCheck: (SetEntry) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val exercise = remember(entry.exerciseId) { core.training.exercise(entry.exerciseId) }
    val before = remember(entry.exerciseId) { core.training.lastSets(entry.exerciseId) }
    val counting = WorkoutSteps.counting(exercise, entry, before)
    var menu by remember { mutableStateOf(false) }
    var swapping by remember { mutableStateOf(false) }
    var watching by remember { mutableStateOf(false) }
    val move = if (!counting.timed && hasCamera()) CountedMove.of(exercise) else null
    val open = entry.sets.firstOrNull { !it.done }
    var editing by remember { mutableStateOf<SetEntry?>(null) }
    var removing by remember { mutableStateOf(false) }
    if (removing) Confirm("${t[T.RemoveExercise]}: ${entry.name}", t[T.DeleteDoneBody], t[T.RemoveExercise], { removing = false }) { onChange(null) }

    fun change(set: SetEntry) = onChange(entry.copy(sets = entry.sets.map { if (it.id == set.id) set else it }))

    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(listOfNotNull(t.with(T.ExerciseOf, index + 1, count), t[T.Superset].takeIf { entry.group != null }).joinToString(" · "), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Box {
            Round(R.drawable.ic_more_vert, "${t[T.More]}: ${entry.name}", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                if (move != null && open != null) DropdownMenuItem({ Text(t[T.CountWithCamera]) }, { menu = false; watching = true })
                if (WorkoutSteps.canSwitch(entry)) DropdownMenuItem({ Text(t[if (counting.timed) T.CountInReps else T.CountInSeconds]) }, { menu = false; onChange(core.training.counted(entry, !counting.timed)) })
                DropdownMenuItem({ Text(t[T.SwapExercise]) }, { menu = false; swapping = true })
                if (WorkoutSteps.warmupTarget(entry) != null) DropdownMenuItem({ Text(t[T.AddWarmup]) }, { menu = false; onChange(core.training.withWarmup(entry)) })
                DropdownMenuItem({ Text(t[T.RemoveExercise]) }, { menu = false; if (entry.sets.any { it.done }) removing = true else onChange(null) })
            }
        }
    }
    val drawing = remember(entry.exerciseId) { exercise?.let(core.training::drawing) }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { go.open(Route.ExerciseDetail(entry.exerciseId)) }.padding(bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) { Headline(entry.name) }
        // With very large letters the name needs all the room.
        if (drawing != null && LocalDensity.current.fontScale < 1.5f) ExerciseTile(drawing, Modifier.padding(top = 8.dp))
    }
    WorkoutSteps.barLoad(exercise, entry)?.let { kg ->
        val (plates, rest) = Strength.plates(kg)
        Row(Modifier.padding(bottom = 8.dp).heightIn(min = 72.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Barbell(plates, Modifier.width(148.dp))
            Text(t.plates(plates, rest), color = LocalGround.current.quiet, style = MaterialTheme.typography.titleSmall)
        }
    }
    val marks = WorkoutSteps.marks(entry.sets)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entry.sets.forEachIndexed { n, set -> SetRow(set, marks[n], before.getOrNull(n), counting, onChange = ::change, onOpen = { editing = set }) { onCheck(set) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton({ onChange(entry.copy(sets = entry.sets + core.training.newSet(entry.sets.lastOrNull()))) }) { Text(t[T.AddSet]) }
            SoftButton({ go.open(Route.ExerciseDetail(entry.exerciseId)) }) { Text(t[T.HowTo]) }
        }
    }
    if (watching && move != null && open != null) CountDialog(entry.name, move, { watching = false }, { reps -> watching = false; change(open.copy(reps = reps)) })
    if (swapping) SwapSheet(entry, { swapping = false }) { new ->
        swapping = false
        onChange(core.training.swapped(entry, new))
    }
    editing?.let { set ->
        SetSheet(set, { editing = null }, { change(it); editing = it }) { onChange(entry.copy(sets = entry.sets.filter { it.id != set.id })); editing = null }
    }
}

@Composable
private fun SetRow(set: SetEntry, mark: String, before: SetEntry?, counting: Counting, onChange: (SetEntry) -> Unit, onOpen: () -> Unit, onCheck: () -> Unit) {
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val away = remember { FocusRequester() }
    var leaving by remember { mutableStateOf(false) }
    val ground = LocalGround.current
    val label = t.with(T.SetLabel, mark)
    val back by animateFloatAsState(if (set.done) 0.2f else 0.1f, label = "done")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(34.dp)).background(ground.ink.copy(alpha = back)).heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(52.dp).heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onOpen).semantics { contentDescription = "${t[T.SetKindLabel]}: ${t.of(set.kind)}, $label" }, Alignment.Center) {
            val sign = when (set.kind) { SetKind.Drop -> "↓"; SetKind.Failure -> "!"; else -> "" }
            Text("$mark$sign", style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (counting.weighed) {
                    Cell("${t[T.WeightKg]}, $label", set.weightKg?.let { t.number(it, 2) } ?: "", set.id, Modifier.weight(1.45f), "kg", decimals = true) { onChange(set.copy(weightKg = t.parse(it))) }
                    Text("×", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleLarge)
                }
                if (counting.timed) Cell("${t[T.Seconds]}, $label", set.seconds?.toString() ?: "", set.id, Modifier.weight(1f), "s") { onChange(set.copy(seconds = it.toIntOrNull())) }
                else Cell("${t[T.Reps]}, $label", set.reps?.toString() ?: "", set.id, Modifier.weight(1f), end = false) { onChange(set.copy(reps = it.toIntOrNull())) }
            }
            if (before != null) Text("${t[T.Previous]}: ${t.set(before)}", Modifier.fillMaxWidth(), color = ground.quiet, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
        val ready = WorkoutSteps.canCheck(set, counting)
        Box(
            Modifier.width(68.dp).heightIn(min = 60.dp).toggleable(set.done, enabled = ready, role = Role.Checkbox) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                // The rest starts now: the keyboard would leave no room for it. Only clearing the focus is not enough,
                // because Android 8 then gives it to the first number, and the keyboard is back.
                leaving = true
                away.requestFocus()
                onCheck()
            }.semantics { contentDescription = t.with(T.MarkDone, mark) },
            Alignment.Center,
        ) { Tick(set.done, size = 44.dp, enabled = ready) }
        Spacer(Modifier.focusRequester(away).onFocusChanged { if (!it.isFocused) leaving = false }.focusProperties { canFocus = leaving }.focusTarget())
    }
}

/** A number in the table. Tapping it selects everything, so typing replaces the old value. */
@Composable
private fun Cell(label: String, value: String, key: String, modifier: Modifier, unit: String? = null, end: Boolean = true, decimals: Boolean = false, onChange: (String) -> Unit) {
    val state = remember(key) { TextFieldState(value) }
    LaunchedEffect(value) {
        // Follow changes from outside, such as another set type, without fighting the person who is typing "82,".
        val typed = state.text.toString().replace(',', '.').toDoubleOrNull()
        if (typed != value.replace(',', '.').toDoubleOrNull()) state.edit { replace(0, length, value) }
    }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) state.edit { selection = TextRange(0, length) } }
    BasicTextField(
        state,
        modifier.padding(horizontal = 4.dp, vertical = 4.dp).semantics { contentDescription = label },
        inputTransformation = {
            if (length > 6 || asCharSequence().any { !it.isDigit() && !(decimals && it in ",.") }) revertAllChanges() else onChange(asCharSequence().toString())
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = LocalGround.current.ink, textAlign = if (end) TextAlign.End else TextAlign.Start),
        cursorBrush = SolidColor(LocalGround.current.ink),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        interactionSource = source,
        decorator = { inner ->
            Row(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(18.dp)).background(LocalGround.current.ink.copy(alpha = if (focused) 0.18f else 0f)).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), if (end) Alignment.CenterEnd else Alignment.CenterStart) { inner() }
                if (unit != null) Text(unit, Modifier.padding(start = 4.dp), color = LocalGround.current.quiet, style = MaterialTheme.typography.titleSmall)
            }
        },
    )
}

@Composable
private fun SetSheet(set: SetEntry, onDismiss: () -> Unit, onChange: (SetEntry) -> Unit, onRemove: () -> Unit) {
    val t = LocalTexts.current
    var removing by remember { mutableStateOf(false) }
    if (removing) Confirm(t[T.RemoveSet], t[T.DeleteDoneBody], t[T.RemoveSet], { removing = false }, onRemove)
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t[T.SetKindLabel], style = MaterialTheme.typography.titleMedium)
            Choices(SetKind.entries, { it == set.kind }, t::of) { onChange(set.copy(kind = it)) }
            Text(t[T.RirLabel], style = MaterialTheme.typography.titleMedium)
            Choices((0..5).toList(), { it == set.rir }, { if (it == 5) "5+" else "$it" }) { onChange(set.copy(rir = if (set.rir == it) null else it)) }
            Flush({ if (set.done) removing = true else onRemove() }) { Text(t[T.RemoveSet], color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun SwapSheet(entry: WorkoutExercise, onDismiss: () -> Unit, onPick: (Exercise) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val options = remember { core.training.alternatives(entry.exerciseId).take(6) }
    var searching by remember { mutableStateOf(options.isEmpty()) }
    if (searching) return ExercisePicker(t[T.SwapExercise], onDismiss, onPick)
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 24.dp)) {
            Text(t[T.Alternatives], Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
            options.forEach { Entry(it.name, it.equipment?.let(t::of), trailing = { }) { onPick(it) } }
            TextButton({ searching = true }, Modifier.padding(horizontal = 8.dp)) { Text(t[T.Search]) }
        }
    }
}

@Composable
private fun FinishSheet(workout: Workout, onDismiss: () -> Unit, onFinish: (Int?, String) -> Unit) {
    val t = LocalTexts.current
    var effort by remember { mutableStateOf(workout.effort) }
    var note by remember { mutableStateOf(workout.note) }
    val open = WorkoutSteps.openSets(workout)
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Headline(t[T.HowHard], style = MaterialTheme.typography.headlineMedium)
            Effort(effort) { effort = it }
            Field(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NoteLabel]) })
            if (open > 0) Quiet(t.with(T.FinishOpenSets, open))
            Go(t[T.FinishWorkout], { onFinish(effort, note) }, icon = R.drawable.ic_check)
        }
    }
}
