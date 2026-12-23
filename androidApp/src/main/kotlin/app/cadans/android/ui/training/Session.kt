package app.cadans.android.ui.training

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.StatusBarOn
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.ExerciseFigure
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.rows
import app.cadans.android.workout.Sounds
import app.cadans.model.Exercise
import app.cadans.session.CueKind
import app.cadans.session.Session
import app.cadans.session.SessionKind
import app.cadans.session.SessionMoment
import app.cadans.session.SessionPlayer
import app.cadans.session.Side
import app.cadans.text.T
import kotlinx.coroutines.delay

/** Everything that somebody can be led through, each on a card in its own colour. */
@Composable
fun SessionCards(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    Section(t[T.Sessions_Title]) {
        Shelf {
            SessionKind.entries.forEachIndexed { index, kind ->
                val key = "session-${kind.name}"
                val drawing = remember(kind) { core.sessions.cover(kind) }
                Painted(kind.place) {
                    Column(
                        Modifier.arrive(index + 3, 90.dp).width(172.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)).fillMaxHeight().heightIn(min = 204.dp)
                            .clickable(role = Role.Button) { go.open(Route.Session(kind.name), key) }.grows(key).clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(18.dp),
                    ) {
                        if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxWidth().height(92.dp).clearAndSetSemantics { }, pose = true)
                        Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
                        Text(t.of(kind), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** What is in a session, and how long it takes. */
@Composable
fun SessionScreen(go: Navigator, kind: SessionKind) = Painted(kind.place) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var minutes by rememberSaveable { mutableIntStateOf(core.sessions.usualMinutes(kind)) }
    var turn by rememberSaveable { mutableIntStateOf(core.sessions.make(kind).turn) }
    val session = remember(minutes, turn) { core.sessions.make(kind, minutes, turn) }
    Screen(t.of(kind), go::back) {
        item {
            Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(10.dp)) {
                Quiet(t[T.Sessions_Body])
                Segments(kind.minutes, minutes, { t.duration(it) }) { minutes = core.sessions.ofLength(session, it).minutes }
                Go(t[T.Session_Start], { go.open(Route.SessionRun(kind.name, minutes, turn)) }, icon = R.drawable.ic_play_arrow)
                SoftButton({ turn = core.sessions.other(session).turn }) {
                    Icon(painterResource(R.drawable.ic_autorenew), null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text(t[T.Session_Other])
                }
            }
        }
        rows(session.exercises) { step ->
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { go.open(Route.ExerciseDetail(step.exercise.id)) }.padding(vertical = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Pose(step.exercise, 76.dp)
                Column(Modifier.weight(1f)) {
                    Text(step.exercise.name, style = MaterialTheme.typography.titleMedium)
                    Quiet(t.about(step))
                }
            }
        }
    }
}

/** The pose of an exercise on a small tile. */
@Composable
private fun Pose(exercise: Exercise, size: Dp) {
    val training = LocalCore.current.training
    val drawing = remember(exercise.id) { training.drawing(exercise) }
    Box(Modifier.size(size).clip(RoundedCornerShape(24.dp)).background(LocalGround.current.panel).padding(9.dp).clearAndSetSemantics { }) {
        if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxSize(), pose = true)
    }
}

/** Leads somebody through a session. It only goes on while the screen is there, and what was done is kept. */
@Composable
fun SessionRunScreen(go: Navigator, kind: SessionKind, minutes: Int, turn: Int) = Painted(kind.place) {
    val core = LocalCore.current
    val session = remember { core.sessions.make(kind, minutes, turn) }
    val ground = LocalGround.current
    val began = rememberSaveable { core.store.now.ms() }
    val player = rememberSaveable(saver = playerSaver(session)) { SessionPlayer(session).apply { resume(SystemClock.elapsedRealtime()) } }
    // Only what changed is drawn again.
    var moment by remember { mutableStateOf(player.moment(SystemClock.elapsedRealtime())) }
    var running by remember { mutableStateOf(player.running) }
    var kept by rememberSaveable { mutableStateOf<Int?>(null) }
    var stopping by remember { mutableStateOf(false) }
    val speaker = rememberSpeaker()
    val play = rememberSounds()
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val activity = LocalActivity.current

    fun show(now: Long) {
        moment = player.moment(now)
        running = player.running
    }

    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(player) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            for (cue in player.hear(now)) {
                when (cue.kind) {
                    CueKind.Go -> {
                        play(Sounds.Cue.Go)
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    CueKind.Tick -> play(Sounds.Cue.Tick)
                    CueKind.Done -> {
                        play(Sounds.Cue.Done)
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        kept = core.sessions.finish(session, player.at(now), began)?.minutes
                    }
                    CueKind.Announce -> Unit
                }
                core.sessions.spoken(session, cue)?.let { speaker.say(core.training, it) }
            }
            show(now)
            delay(50)
        }
    }

    fun change(what: (Long) -> Unit) = SystemClock.elapsedRealtime().let {
        what(it)
        show(it)
    }

    fun pause() {
        change(player::pause)
        speaker.hush()
    }

    fun leave() = if (moment.done) go.back() else {
        pause()
        stopping = true
    }
    // Turning the phone does not have to stop it, going to something else does.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true) pause() }
    BackHandler(!moment.done, ::leave)
    StatusBarOn(ground)
    Column(Modifier.fillMaxSize().background(ground.field).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Round(R.drawable.ic_close, LocalTexts.current[T.Close], ::leave)
            Meter(session.passed(moment).toDouble(), session.seconds.toDouble(), LocalTexts.current.of(kind), Modifier.weight(1f).padding(horizontal = 14.dp))
            SoundButton()
        }
        if (moment.done) Finished(session, kept, go::back)
        else Doing(session, moment, running, { if (running) pause() else change(player::resume) }, { change(player::previous) }, { change(player::next) })
    }
    val t = LocalTexts.current
    if (stopping) Confirm(t[T.Session_Stop], t[T.Session_StopBody], t[T.HoldStop], { stopping = false }) {
        core.sessions.finish(session, player.at(SystemClock.elapsedRealtime()), began)
        go.back()
    }
}

private fun playerSaver(session: Session) = Saver<SessionPlayer, LongArray>(
    { longArrayOf(it.at(SystemClock.elapsedRealtime()), if (it.running) 1 else 0) },
    { (at, running) -> SessionPlayer(session, at).apply { if (running == 1L) resume(SystemClock.elapsedRealtime()) } },
)

@Composable
private fun Doing(session: Session, moment: SessionMoment, running: Boolean, onPause: () -> Unit, onBack: () -> Unit, onNext: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val training = LocalCore.current.training
    val picture = @Composable { modifier: Modifier ->
        AnimatedContent(session.steps[moment.index].exercise, modifier, { fadeIn() togetherWith fadeOut() }, label = "exercise") { exercise ->
            val drawing = remember(exercise.id) { training.drawing(exercise) }
            if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxSize().padding(8.dp).clearAndSetSemantics { })
        }
    }
    val words = @Composable { modifier: Modifier -> Words(session, moment, running, onPause, onBack, onNext, modifier) }
    // On its side or on a tablet the drawing stands next to the time.
    if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
        picture(Modifier.weight(1f).fillMaxHeight())
        words(Modifier.weight(1f))
    } else Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        picture(Modifier.weight(1f).fillMaxWidth())
        words(Modifier.fillMaxWidth())
    }
}

@Composable
private fun Words(session: Session, moment: SessionMoment, running: Boolean, onPause: () -> Unit, onBack: () -> Unit, onNext: () -> Unit, modifier: Modifier) {
    val t = LocalTexts.current
    val (index, lead, left) = moment
    val step = session.steps[index]
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Text(step.exercise.name, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
        val label = listOfNotNull(t.of(step.side).takeIf { step.side != Side.Both }, t[T.HoldReady].takeIf { lead > 0 }).joinToString(" · ")
        Quiet(label.ifEmpty { t.with(T.HoldGoal, t.held(step.hold)) }, align = TextAlign.Center)
        // Has to be readable from the floor.
        Fitted(if (lead > 0) "$lead" else if (left < 120) "$left" else t.clock(left), style = Figure.giant.copy(fontSize = 120.sp), color = LocalGround.current.let { if (lead > 0) it.quiet else it.ink })
        Quiet(session.steps.getOrNull(index + 1)?.let { t.with(T.Session_Next, it.exercise.name) }.orEmpty().ifEmpty { " " }, align = TextAlign.Center)
        Row(Modifier.padding(top = 10.dp, bottom = 8.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
            Round(R.drawable.ic_skip_previous, t[T.Session_BackOne], onBack)
            Big(if (running) R.drawable.ic_pause else R.drawable.ic_play_arrow, t[if (running) T.Session_Pause else T.Session_Resume], onPause)
            Round(R.drawable.ic_skip_next, t[T.Session_NextOne], onNext)
        }
    }
}

/** The one button that somebody has to find from the floor. */
@Composable
private fun Big(icon: Int, label: String, onClick: () -> Unit) {
    val ground = LocalGround.current
    Box(
        Modifier.size(84.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).background(ground.action).semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, Modifier.size(38.dp), ground.onAction) }
}

@Composable
private fun Finished(session: Session, kept: Int?, onDone: () -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 520.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Headline(t[T.Session_Done])
            Text("${t.of(session.kind)} · ${t.duration(kept ?: session.minutes)}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            if (kept != null) Quiet(t[T.Session_Saved], Modifier.padding(top = 6.dp), TextAlign.Center)
        }
        Go(t[T.Done], onDone, icon = R.drawable.ic_check)
    }
}
