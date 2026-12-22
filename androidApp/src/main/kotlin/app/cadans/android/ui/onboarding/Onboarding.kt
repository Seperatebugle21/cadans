package app.cadans.android.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.DayPicker
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.settings.AccountContent
import app.cadans.android.ui.settings.HealthConnectButton
import app.cadans.android.ui.settings.RestoreButton
import app.cadans.android.ui.training.PlanPreview
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.onboarding.OnboardingStep
import app.cadans.text.T

/** [onSaved] runs when the profile is stored, [onDone] when the user leaves the last step. */
@Composable
fun OnboardingFlow(onSaved: () -> Unit, onDone: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val rules = remember { core.onboarding() }
    var answers by remember { mutableStateOf(OnboardingAnswers()) }
    var step by remember { mutableStateOf(OnboardingStep.Welcome) }
    var existing by remember { mutableStateOf(false) }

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

    if (existing) return Page(null, ::back, { }) { AccountContent(signInOnly = true) }
    when (step) {
        OnboardingStep.Welcome -> Welcome(::next) { existing = true }
        OnboardingStep.Ready -> Ready(onDone)
        else -> Page(rules.progress(step).toFloat(), ::back, bottom = {
            if (step != OnboardingStep.TooYoung) {
                Button(::next, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = rules.canContinue(step, answers)) { Text(t[T.Continue]) }
            }
        }) {
            when (step) {
                OnboardingStep.Birthday -> Birthday(answers) { answers = it }
                OnboardingStep.TooYoung -> Title(T.TooYoungTitle, T.TooYoungBody)
                OnboardingStep.Goals -> {
                    Title(T.GoalsTitle, T.GoalsBody)
                    val goals = rules.goalChoices(answers)
                    goals.forEachIndexed { index, goal ->
                        if (index > 0) Rule()
                        val rank = answers.goals.indexOf(goal)
                        Pick(t.of(goal), rank >= 0, mark = if (rank >= 0) "${rank + 1}" else null) {
                            answers = answers.copy(goals = if (rank >= 0) answers.goals - goal else answers.goals + goal)
                        }
                    }
                }
                OnboardingStep.Activities -> {
                    Title(T.ActivitiesTitle)
                    ActivityType.entries.filter { it != ActivityType.Other }.forEachIndexed { index, type ->
                        if (index > 0) Rule()
                        val on = type in answers.activities
                        Pick(t.of(type), on) { answers = answers.copy(activities = if (on) answers.activities - type else answers.activities + type) }
                    }
                }
                OnboardingStep.Experience -> {
                    Title(T.ExperienceTitle)
                    Column(Modifier.selectableGroup()) {
                        Experience.entries.forEach { value -> Radio(t.of(value), answers.experience == value) { answers = answers.copy(experience = value) } }
                    }
                }
                OnboardingStep.Schedule -> {
                    Title(T.ScheduleTitle)
                    Stepper(t[T.DaysPerWeek], answers.trainingDays, 1..6) { answers = answers.copy(trainingDays = it) }
                    Stepper(t[T.MinutesPerSession], answers.sessionMinutes, 20..120, 10) { answers = answers.copy(sessionMinutes = it) }
                }
                OnboardingStep.Equipment -> EquipmentStep(answers) { answers = it }
                OnboardingStep.Body -> Body(answers) { answers = it }
                OnboardingStep.Import -> {
                    Title(T.ImportTitle, T.ImportBody)
                    HealthConnectButton()
                }
                OnboardingStep.Coach -> {
                    Title(T.CoachTitle, T.CoachBody)
                    CoachPermission.entries.forEach { permission ->
                        val on = permission in answers.permissions
                        Toggle(t.of(permission), t.about(permission), on) {
                            answers = answers.copy(permissions = if (on) answers.permissions - permission else answers.permissions + permission)
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun Page(progress: Float?, onBack: () -> Unit, bottom: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = PageWidth).fillMaxWidth().padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(R.drawable.ic_arrow_back, t[T.Back], onBack)
            if (progress != null) LinearProgressIndicator({ progress }, Modifier.weight(1f).padding(start = 8.dp).clearAndSetSemantics { }, drawStopIndicator = { })
        }
        Column(Modifier.widthIn(max = PageWidth).weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), content = content)
        Box(Modifier.widthIn(max = PageWidth).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
    }
}

@Composable
private fun Title(title: T, body: T? = null) {
    val t = LocalTexts.current
    Text(t[title], Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    if (body != null) Text(t[body], Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.size(20.dp))
}

@Composable
private fun Welcome(onStart: () -> Unit, onExisting: () -> Unit) {
    val t = LocalTexts.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(painterResource(R.drawable.ic_logo_splash), null, Modifier.padding(top = 32.dp).size(168.dp))
            Text(t[T.WelcomeTitle], Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
            Text(t[T.WelcomeBody], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onStart, Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 52.dp)) { Text(t[T.GetStarted]) }
            if (LocalCore.current.account != null) OutlinedButton(onExisting, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(t[T.HaveAccount]) }
            RestoreButton(t[T.RestoreInstead])
        }
    }
}

@Composable
private fun Birthday(answers: OnboardingAnswers, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    val today = LocalCore.current.store.now.today()
    var open by remember { mutableStateOf(false) }
    Title(T.BirthdayTitle, T.BirthdayBody)
    OutlinedButton({ open = true }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(answers.birthDate?.let(t::dateLong) ?: t[T.DateLabel], style = MaterialTheme.typography.titleMedium)
    }
    if (open) DayPicker(answers.birthDate, today, { open = false }, typed = true) { onChange(answers.copy(birthDate = it)) }
}

@Composable
private fun EquipmentStep(answers: OnboardingAnswers, onChange: (OnboardingAnswers) -> Unit) {
    val t = LocalTexts.current
    val full = answers.equipment.containsAll(Equipment.entries)
    Title(T.EquipmentTitle)
    Toggle(t[T.FullGym], null, full) { onChange(answers.copy(equipment = if (full) emptySet() else Equipment.entries.toSet())) }
    Rule()
    Equipment.entries.forEachIndexed { index, item ->
        if (index > 0) Rule()
        val on = item in answers.equipment
        Pick(t.of(item), on) { onChange(answers.copy(equipment = if (on) answers.equipment - item else answers.equipment + item)) }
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
    val plan = remember { core.starterPlan() }
    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = PageWidth).weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
            Title(T.ReadyTitle, if (plan != null) T.ReadyPlanBody else T.ReadyNoPlanBody)
            if (plan != null) PlanPreview(plan)
        }
        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().navigationBarsPadding().padding(20.dp, 12.dp)) {
            Button({
                if (plan != null) core.training.acceptPlan(plan, replace = false)
                onDone()
            }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(t[if (plan != null) T.UsePlan else T.GetStarted]) }
            if (plan != null) TextButton(onDone, Modifier.fillMaxWidth()) { Text(t[T.WithoutPlan]) }
        }
    }
}

/** A row with a check mark, or with its rank when the order matters. */
@Composable
fun Pick(label: String, on: Boolean, mark: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(on, role = Role.Checkbox) { onClick() }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (mark != null) Text(mark, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Checkbox(on, null)
    }
}

@Composable
fun Radio(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(on, null)
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun Toggle(label: String, note: String?, on: Boolean, enabled: Boolean = true, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(on, enabled = enabled, role = Role.Switch) { onClick() }.heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 16.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Quiet(note)
        }
        Switch(on, null, enabled = enabled)
    }
}
