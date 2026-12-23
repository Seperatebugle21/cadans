package app.cadans.android.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadans.android.R
import app.cadans.android.camera.Body
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Night
import app.cadans.android.ui.Painted
import app.cadans.android.ui.StatusBarOn
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayPicker
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LocalArrival
import app.cadans.android.ui.parts.LocalScreenScope
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.bounce
import app.cadans.android.ui.parts.rememberArrival
import app.cadans.android.ui.parts.rememberDrift
import app.cadans.android.ui.parts.rememberGrowth
import app.cadans.android.ui.parts.settle
import app.cadans.android.ui.settings.AccountContent
import app.cadans.android.ui.settings.HealthConnectButton
import app.cadans.android.ui.settings.RestoreButton
import app.cadans.android.ui.training.PlanPreview
import app.cadans.coach.Coach
import app.cadans.home.Home
import app.cadans.home.Place
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.Food
import app.cadans.onboarding.Onboarding
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.onboarding.OnboardingStep
import app.cadans.text.T
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/** [onSaved] runs when the profile is stored, [onDone] when the user leaves the last step. */
@Composable
fun OnboardingFlow(onSaved: () -> Unit, onDone: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val rules = remember { core.onboarding() }
    var answers by remember { mutableStateOf(OnboardingAnswers()) }
    var step by remember { mutableStateOf(OnboardingStep.Welcome) }
    var existing by rememberSaveable { mutableStateOf(false) }

    fun back() {
        if (existing) existing = false else rules.previous(step, answers)?.let { step = it }
    }

    fun next() {
        val target = rules.next(step, answers) ?: return
        if (target == OnboardingStep.Ready) {
            onSaved()
            core.profiles.finishOnboarding(answers)
        }
        step = target
    }
    BackHandler((step != OnboardingStep.Welcome || existing) && step != OnboardingStep.Ready, ::back)

    // Each step has its own colour, which floods the screen from below, or runs back when somebody returns.
    val still = LocalReducedMotion.current
    val shown = if (existing) null else step
    AnimatedContent(
        shown, Modifier.fillMaxSize(),
        {
            val forward = initialState != null && (targetState == null || targetState!! > initialState!!)
            if (still) EnterTransition.None togetherWith ExitTransition.None
            else (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished).apply { targetContentZIndex = if (forward) 1f else 0f } using SizeTransform(clip = false)
        },
        label = "step",
    ) { now ->
        CompositionLocalProvider(LocalScreenScope provides this, LocalArrival provides rememberArrival()) {
            Painted(placeOf(now)) {
                StatusBarOn(LocalGround.current)
                Box(Modifier.fillMaxSize().pours().background(LocalGround.current.field)) {
                    when (now) {
                        null -> Page(null, ::back, { }) { AccountContent(signInOnly = true) }
                        OnboardingStep.Welcome -> Welcome(::next) { existing = true }
                        OnboardingStep.Ready -> Ready(onDone)
                        else -> Step(now, answers, rules, ::back, ::next) { answers = it }
                    }
                }
            }
        }
    }
}

private fun placeOf(step: OnboardingStep?): Place = when (step) {
    null -> Place.Home
    OnboardingStep.Welcome, OnboardingStep.Equipment, OnboardingStep.Ready -> Place.Training
    OnboardingStep.Birthday, OnboardingStep.TooYoung -> Place.Blush
    OnboardingStep.Goals, OnboardingStep.Body -> Place.Food
    OnboardingStep.Activities -> Place.Friends
    OnboardingStep.Experience, OnboardingStep.Import -> Place.Sky
    OnboardingStep.Schedule -> Place.Health
    OnboardingStep.Coach -> Place.Night
}

/** Comes up from the button at the bottom as a growing circle, and goes back into it. */
@Composable
private fun Modifier.pours(): Modifier {
    val screen = LocalScreenScope.current ?: return this
    if (LocalReducedMotion.current) return this
    val share by screen.transition.animateFloat({ tween(620, easing = FastOutSlowInEasing) }, "pour") { if (it == EnterExitState.Visible) 1f else 0f }
    val circle = remember { Path() }
    return drawWithContent {
        if (share >= 1f) return@drawWithContent drawContent()
        val from = Offset(size.width / 2, size.height)
        circle.reset()
        circle.addOval(Rect(from, hypot(size.width / 2, size.height) * share))
        clipPath(circle) { this@drawWithContent.drawContent() }
    }
}

@Composable
private fun Step(step: OnboardingStep, answers: OnboardingAnswers, rules: Onboarding, onBack: () -> Unit, onNext: () -> Unit, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    Page(rules.progress(step), onBack, bottom = {
        if (step != OnboardingStep.TooYoung) Go(t[T.Continue], onNext, enabled = rules.canContinue(step, answers))
    }) {
        when (step) {
            OnboardingStep.Birthday -> Birthday(answers, onChange)
            OnboardingStep.TooYoung -> Title(T.TooYoungTitle, T.TooYoungBody)
            OnboardingStep.Goals -> {
                Title(T.GoalsTitle, T.GoalsBody)
                rules.goalChoices(answers).forEachIndexed { index, goal ->
                    val rank = answers.goals.indexOf(goal)
                    Pick(t.of(goal), rank >= 0, Modifier.arrive(index + 2), mark = if (rank >= 0) "${rank + 1}" else null) {
                        onChange(answers.copy(goals = if (rank >= 0) answers.goals - goal else answers.goals + goal))
                    }
                }
            }
            OnboardingStep.Activities -> {
                Title(T.ActivitiesTitle)
                Choices(ActivityType.entries.filter { it != ActivityType.Other }, { it in answers.activities }, t::of) { type ->
                    onChange(answers.copy(activities = if (type in answers.activities) answers.activities - type else answers.activities + type))
                }
            }
            OnboardingStep.Experience -> {
                Title(T.ExperienceTitle)
                Column(Modifier.selectableGroup()) {
                    Experience.entries.forEachIndexed { index, value -> Radio(t.of(value), answers.experience == value, Modifier.arrive(index + 1)) { onChange(answers.copy(experience = value)) } }
                }
            }
            OnboardingStep.Schedule -> {
                Title(T.ScheduleTitle)
                Dial(t[T.DaysPerWeek], answers.trainingDays, 1..6) { onChange(answers.copy(trainingDays = it)) }
                Dial(t[T.MinutesPerSession], answers.sessionMinutes, 20..120, 10) { onChange(answers.copy(sessionMinutes = it)) }
            }
            OnboardingStep.Equipment -> EquipmentStep(answers, onChange)
            OnboardingStep.Body -> Body(answers, onChange)
            OnboardingStep.Import -> {
                Title(T.ImportTitle, T.ImportBody)
                HealthConnectButton()
            }
            OnboardingStep.Coach -> {
                Title(T.CoachTitle, T.CoachBody)
                val all = answers.permissions.size == CoachPermission.entries.size
                SoftButton({ onChange(answers.copy(permissions = if (all) emptySet() else CoachPermission.entries.toSet())) }, Modifier.padding(bottom = 8.dp)) { Text(t[if (all) T.AllOff else T.AllOn]) }
                CoachPermission.entries.forEach { permission ->
                    val on = permission in answers.permissions
                    Toggle(t.of(permission), t.about(permission), on) {
                        onChange(answers.copy(permissions = if (on) answers.permissions - permission else answers.permissions + permission))
                    }
                }
            }
            else -> Unit
        }
    }
}

/** A number that takes a third of the screen, with its two buttons underneath. */
@Composable
private fun Dial(label: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Rolling("$value", Figure.giant)
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
        Round(R.drawable.ic_remove, "$label −$step", { onChange((value - step).coerceIn(range)) }, Modifier.size(64.dp), enabled = value > range.first)
        Spacer(Modifier.width(10.dp))
        Round(R.drawable.ic_add, "$label +$step", { onChange((value + step).coerceIn(range)) }, Modifier.size(64.dp), strong = true, enabled = value < range.last)
    }
}

@Composable
private fun Page(progress: Double?, onBack: () -> Unit, bottom: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val done by animateFloatAsState((progress ?: 0.0).toFloat(), settle(), label = "progress")
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = PageWidth).fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically) {
            Round(R.drawable.ic_arrow_back, t[T.Back], onBack)
            if (progress != null) Box(
                Modifier.weight(1f).padding(start = 16.dp).height(10.dp).clip(CircleShape).background(ground.panel).drawBehind {
                    drawRoundRect(ground.mark, size = Size(size.width * done, size.height), cornerRadius = CornerRadius(size.height / 2))
                },
            )
        }
        Column(Modifier.widthIn(max = PageWidth).weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 12.dp), content = content)
        Box(Modifier.widthIn(max = PageWidth).fillMaxWidth().navigationBarsPadding().padding(horizontal = Edge, vertical = 12.dp)) { bottom() }
    }
}

@Composable
private fun Title(title: T, body: T? = null) {
    val t = LocalTexts.current
    Headline(t[title], Modifier.arrive(0))
    if (body != null) Text(t[body], Modifier.arrive(1).padding(top = 14.dp), color = LocalGround.current.quiet)
    Spacer(Modifier.size(22.dp))
}

/** The strokes of the logo as large as the screen, moving like somebody at work. */
@Composable
private fun Welcome(onStart: () -> Unit, onExisting: () -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(16.dp)) {
            Beat(Modifier.fillMaxWidth().height(232.dp).padding(vertical = 12.dp))
            Headline(t[T.WelcomeTitle], Modifier.arrive(1), MaterialTheme.typography.displaySmall.copy(fontSize = 58.sp))
            Text(t[T.WelcomeBody], Modifier.arrive(2), color = LocalGround.current.quiet)
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Go(t[T.GetStarted], onStart)
            if (LocalCore.current.account != null) SoftButton(onExisting, Modifier.fillMaxWidth()) { Text(t[T.HaveAccount]) }
            RestoreButton(t[T.RestoreInstead])
        }
    }
}

@Composable
private fun Beat(modifier: Modifier) {
    val ground = LocalGround.current
    val drift = rememberDrift(2600)
    val grown = List(4) { rememberGrowth(order = it * 3) }
    Canvas(modifier) {
        val step = size.width / 4
        listOf(0.36f, 0.67f, 1f, 0.5f).forEachIndexed { i, share ->
            val wave = 0.9f + 0.1f * sin((drift() + i * 0.16f) * 2 * PI.toFloat())
            val tall = size.height * share * wave * grown[i]()
            val color = if (i == 2) ground.pop else ground.mark
            drawRoundRect(color, Offset(i * step + step * 0.13f, (size.height - tall) / 2), Size(step * 0.74f, tall.coerceAtLeast(0f)), CornerRadius(step * 0.37f))
        }
    }
}

@Composable
private fun Birthday(answers: OnboardingAnswers, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    val today = LocalCore.current.store.now.today()
    var open by remember { mutableStateOf(false) }
    Title(T.BirthdayTitle, T.BirthdayBody)
    Panel(Modifier.arrive(2), onClick = { open = true }) {
        Text(answers.birthDate?.let(t::dateLong) ?: t[T.DateLabel], Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.headlineMedium)
    }
    if (open) DayPicker(answers.birthDate, today, { open = false }, typed = true) { onChange(answers.copy(birthDate = it)) }
}

@Composable
private fun EquipmentStep(answers: OnboardingAnswers, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    val full = answers.equipment.containsAll(Equipment.entries)
    Title(T.EquipmentTitle)
    Toggle(t[T.FullGym], null, full) { onChange(answers.copy(equipment = if (full) emptySet() else Equipment.entries.toSet())) }
    Equipment.entries.forEachIndexed { index, item ->
        val on = item in answers.equipment
        Pick(t.of(item), on, Modifier.arrive(index + 1)) { onChange(answers.copy(equipment = if (on) answers.equipment - item else answers.equipment + item)) }
    }
}

@Composable
private fun Body(answers: OnboardingAnswers, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    var height by remember { mutableStateOf(answers.heightCm?.let { t.number(it, 1) } ?: "") }
    var weight by remember { mutableStateOf(answers.weightKg?.let { t.number(it, 1) } ?: "") }
    fun wrong(value: Double?, range: ClosedRange<Double>) = t[T.CheckNumber].takeIf { value != null && value !in range }
    Title(T.BodyTitle, T.BodyBody)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField(t[T.Height], height, { height = it; onChange(answers.copy(heightCm = t.parse(it))) }, Modifier.weight(1f), "cm", error = wrong(answers.heightCm, 100.0..250.0))
        NumberField(t[T.Metric_Weight], weight, { weight = it; onChange(answers.copy(weightKg = t.parse(it))) }, Modifier.weight(1f), "kg", error = wrong(answers.weightKg, 30.0..350.0), last = true)
    }
    Label(T.EnergySexLabel)
    Choices(EnergySex.entries, { it == answers.energySex }, t::of) { onChange(answers.copy(energySex = it)) }
    Label(T.ActivityLevelLabel)
    Column(Modifier.selectableGroup()) {
        ActivityLevel.entries.forEach { value -> Radio(t.of(value), answers.activityLevel == value) { onChange(answers.copy(activityLevel = value)) } }
    }
    if (answers.energySex != EnergySex.Male) Toggle(t[T.PregnantLabel], null, answers.pregnantOrNursing) { onChange(answers.copy(pregnantOrNursing = !answers.pregnantOrNursing)) }
}

@Composable
fun Label(text: T) = Text(LocalTexts.current[text], Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)

@Composable
private fun Ready(onDone: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val plan = remember { core.starterPlan() }
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = PageWidth).weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 24.dp)) {
            Title(T.ReadyTitle, if (plan != null) T.ReadyPlanBody else T.ReadyNoPlanBody)
            if (plan != null) Column(Modifier.arrive(3)) { PlanPreview(plan) }
        }
        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().navigationBarsPadding().padding(Edge, 12.dp)) {
            Go(t[if (plan != null) T.UsePlan else T.GetStarted], {
                if (plan != null) core.training.acceptPlan(plan, replace = false)
                onDone()
            })
            if (plan != null) TextButton(onDone, Modifier.fillMaxWidth()) { Text(t[T.WithoutPlan]) }
        }
    }
}

/** A pill that fills with colour when it is chosen, with its rank when the order matters. */
@Composable
fun Pick(label: String, on: Boolean, modifier: Modifier = Modifier, mark: String? = null, onClick: () -> Unit) =
    Pill(label, on, modifier.toggleable(on, role = Role.Checkbox) { onClick() }, mark)

@Composable
fun Radio(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Pill(label, on, modifier.selectable(on, role = Role.RadioButton, onClick = onClick), null)

@Composable
private fun Pill(label: String, on: Boolean, modifier: Modifier, mark: String?) {
    val ground = LocalGround.current
    val back by animateColorAsState(if (on) ground.action else ground.panel, label = "pill")
    val ink by animateColorAsState(if (on) ground.onAction else ground.ink, label = "pill ink")
    val grown by animateFloatAsState(if (on) 1f else 0f, if (LocalReducedMotion.current) snap() else bounce(), label = "mark")
    Row(
        Modifier.padding(vertical = 4.dp).fillMaxWidth().then(modifier).clip(RoundedCornerShape(30.dp)).background(back).heightIn(min = 60.dp).padding(start = 22.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleMedium)
        Box(Modifier.padding(start = 10.dp).size(36.dp).graphicsLayer { scaleX = grown; scaleY = grown }.background(ground.onAction, CircleShape), Alignment.Center) {
            if (mark != null) Text(mark, color = ground.action, style = MaterialTheme.typography.titleSmall) else Glyph(R.drawable.ic_check, ground.action)
        }
    }
}

@Composable
fun Toggle(label: String, note: String?, on: Boolean, enabled: Boolean = true, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Switch) { onClick() }.heightIn(min = 64.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, modifier = Modifier.padding(end = 14.dp))
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (note != null) Quiet(note)
        }
        Switch(on, null, enabled = enabled)
    }
}
