package app.cadans.android.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.health.MilestoneBlock
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.social.progressText
import app.cadans.app.AppCore
import app.cadans.app.DayValue
import app.cadans.app.MilestoneProgress
import app.cadans.app.MuscleVolume
import app.cadans.coach.Insight
import app.cadans.health.RecoveryEstimate
import app.cadans.home.HomeCard
import app.cadans.model.Activity
import app.cadans.model.CheckIn
import app.cadans.model.CoachPermission
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.model.Routine
import app.cadans.model.SleepNight
import app.cadans.model.Workout
import app.cadans.nutrition.DayNutrition
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengePhase
import app.cadans.social.SocialState
import app.cadans.text.T
import app.cadans.training.VolumeVerdict
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private data class TodayData(
    val day: LocalDate,
    val cards: List<HomeCard>,
    val active: Workout?,
    val next: Routine?,
    val rhythm: List<DayValue>,
    val planned: Int,
    val done: Int,
    val food: DayNutrition,
    val target: NutritionTarget,
    val water: Int,
    val recovery: RecoveryEstimate?,
    val night: SleepNight?,
    val sleepGoal: Int,
    val checkIn: CheckIn?,
    val steps: Double?,
    val activity: Activity?,
    val weight: Measurement?,
    val weightChange: Double?,
    val muscles: List<MuscleVolume>,
    val insight: Insight?,
    val social: SocialState?,
    val challenge: ChallengeBoard?,
    val milestones: List<MilestoneProgress>,
)

private fun read(core: AppCore): TodayData {
    val day = core.store.now.today()
    val active = core.training.activeWorkout()
    val insight = if (core.profiles.allows(CoachPermission.Proactive)) core.coach.insights().firstOrNull() else null
    val week = day.minus(day.dayOfWeek.ordinal, DateTimeUnit.DAY)
    return TodayData(
        day = day,
        cards = core.homeCards(active != null, insight != null),
        active = active,
        next = core.training.nextRoutine(),
        rhythm = core.weekRhythm(),
        planned = core.profiles.profile()?.trainingDaysPerWeek ?: 0,
        done = core.training.trainedDays(week, day).size,
        food = core.nutrition.summary(day),
        target = core.profiles.target(),
        water = core.nutrition.water(day),
        recovery = core.health.recovery(day),
        night = core.health.night(day),
        sleepGoal = core.health.sleepGoalMinutes(),
        checkIn = core.health.checkIn(day),
        steps = core.health.daily(Metric.Steps, day, day).firstOrNull()?.value,
        activity = core.health.activities(day.minus(6, DateTimeUnit.DAY), day).firstOrNull(),
        weight = core.health.latest(Metric.Weight),
        weightChange = core.health.weightChangePerWeek(),
        muscles = core.training.muscleVolume(day),
        insight = insight,
        social = core.social?.state?.value,
        challenge = core.social?.boards()?.firstOrNull { it.phase == ChallengePhase.Running && it.challenge.joined },
        milestones = core.milestones.all().take(3),
    )
}

@Composable
fun TodayScreen(go: Navigator) {
    val t = LocalTexts.current
    val social = LocalCore.current.social?.state?.collectAsStateWithLifecycle()?.value
    val data = live(social?.me?.id) { read(it) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    val day = LocalCore.current.store.now.today()
                    Text(t.with(T.DateWithWeekday, t.weekday(day).replaceFirstChar { it.uppercase() }, t.date(day)), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                },
                actions = {
                    Action(R.drawable.ic_tune, t[T.CustomizeHome]) { go.open(Route.Arrange) }
                    Action(R.drawable.ic_settings, t[T.Settings]) { go.open(Route.Settings) }
                },
                scrollBehavior = scroll,
            )
        },
    ) { inner ->
        if (data == null) return@Scaffold
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = if (maxWidth >= 720.dp) 2 else 1
            LazyVerticalStaggeredGrid(
                StaggeredGridCells.Fixed(columns),
                Modifier.widthIn(max = 1120.dp).fillMaxSize(),
                contentPadding = PaddingValues(Edge, inner.calculateTopPadding() + 4.dp, Edge, inner.calculateBottomPadding() + 32.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                data.cards.forEachIndexed { index, card ->
                    item(card, span = if (index == 0) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane) {
                        Column {
                            if (index == 0) Hero { Card(card, data, go, hero = true) } else {
                                if (index > columns) Rule()
                                Card(card, data, go, hero = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The first item gets the surface. Everything below it is open, so the page has one clear start. */
@Composable
private fun Hero(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) { content() }
    }
}

@Composable
private fun Card(card: HomeCard, data: TodayData, go: Navigator, hero: Boolean) {
    val t = LocalTexts.current
    val domains = LocalDomains.current
    val ink = if (hero) MaterialTheme.colorScheme.onPrimaryContainer else null
    when (card) {
        HomeCard.Training -> Section(t.of(card), R.drawable.ic_exercise, ink ?: domains.train, { go.tab(Route.Training) }) { TrainingCard(data, go, hero) }
        HomeCard.Nutrition -> Section(t.of(card), R.drawable.ic_restaurant, ink ?: domains.fuel, { go.tab(Route.Food()) }) { FoodCard(data, go) }
        HomeCard.Recovery -> Section(t.of(card), R.drawable.ic_ecg_heart, ink ?: domains.recover, { go.open(Route.Recovery) }) {
            val estimate = data.recovery
            if (estimate == null) Quiet(t[T.RecoveryNone]) else {
                Text(t.of(estimate.band), style = MaterialTheme.typography.headlineSmall)
                Quiet("${estimate.score} ${t.outOfHundred(estimate.confidence)}")
            }
        }
        HomeCard.Sleep -> Section(t.of(card), R.drawable.ic_bedtime, ink ?: domains.recover, { go.open(Route.Sleep) }) {
            if (data.night == null) Quiet(t[T.SleepEmpty]) else Big(t.duration(data.night.asleepMinutes), t.with(T.GoalValue, t.duration(data.sleepGoal)))
        }
        HomeCard.CheckIn -> Section(t.of(card), R.drawable.ic_mood, ink ?: domains.recover, { go.open(Route.CheckIn(data.day.toString())) }) {
            if (data.checkIn == null) {
                Text(t[T.HowAreYou], style = MaterialTheme.typography.bodyLarge)
                FilledTonalButton({ go.open(Route.CheckIn(data.day.toString())) }, Modifier.padding(top = 8.dp)) { Text(t.of(HomeCard.CheckIn)) }
            } else {
                Quiet(t[T.CheckInDone])
            }
        }
        HomeCard.Activity -> Section(t.of(card), R.drawable.ic_directions_walk, ink ?: domains.move, { go.open(Route.Activities) }) {
            if (data.steps != null) Big(t.number(data.steps), t.within(t.of(Metric.Steps)))
            data.activity?.let { Line(t.of(it.type), t.duration(it.minutes), t.relative(it.day)) }
            if (data.steps == null && data.activity == null) Quiet(t[T.ActivitiesEmpty])
        }
        HomeCard.Water -> Section(t.of(card), R.drawable.ic_water_drop, ink ?: domains.recover) { WaterBlock(data.day, data.water, data.target.waterMl) }
        HomeCard.Weight -> Section(t.of(card), R.drawable.ic_scale, ink ?: domains.move, { go.open(Route.MetricDetail(Metric.Weight.name)) }) {
            if (data.weight == null) Quiet(t[T.NothingLoggedYet]) else {
                Big(t.kg(data.weight.value), t.relative(data.weight.day))
                data.weightChange?.let { Quiet(t.with(T.PerWeek, (if (it > 0) "+" else "") + t.number(it, 1) + " kg")) }
            }
        }
        HomeCard.Muscles -> Section(t.of(card), R.drawable.ic_sports_gymnastics, ink ?: domains.train, { go.open(Route.Muscles) }) {
            val low = data.muscles.filter { it.verdict == VolumeVerdict.Low }.sortedBy { it.sets }
            if (data.muscles.all { it.sets == 0.0 }) Quiet(t[T.NothingLoggedYet])
            else low.take(3).forEach { Line(t.of(it.muscle), t.with(T.SetCount, t.number(it.sets, 1)), t.of(it.verdict)) }
        }
        HomeCard.Friends -> Section(t.of(card), R.drawable.ic_group, ink ?: domains.move, { go.open(Route.Friends) }) {
            val social = data.social ?: return@Section
            val board = data.challenge
            if (social.asking.isNotEmpty()) Line(t[T.FriendAsks], t.number(social.asking.size.toDouble()))
            social.invitations.firstOrNull()?.let { Quiet(t.with(T.ChallengeInvite, it.by ?: t[T.SomebodyElse])) }
            if (board != null) {
                Text(t.title(board.challenge), style = MaterialTheme.typography.titleMedium)
                Quiet(if (board.challenge.target == null) t.period(board) else progressText(board), Modifier.padding(bottom = 8.dp))
                if (board.challenge.target != null) Meter(board.progress ?: 0.0, 1.0, ink ?: domains.move, progressText(board))
            }
            val moment = social.moments.firstOrNull { it.person != social.me?.id }
            if (moment != null) Line(moment.name, "", t.text(moment)) else if (board == null) Quiet(t[T.MomentsNone])
        }
        HomeCard.Milestones -> Section(t.of(card), R.drawable.ic_flag, ink ?: domains.move, { go.open(Route.Milestones) }) { data.milestones.forEach { MilestoneBlock(it, ink ?: domains.move) } }
        HomeCard.Coach -> Section(t.of(card), R.drawable.ic_lightbulb, ink ?: MaterialTheme.colorScheme.primary, { go.open(Route.Coach) }) {
            val insight = data.insight
            if (insight == null) Quiet(t[if (LocalCore.current.profiles.consents().granted.isEmpty()) T.CoachOffBody else T.CoachQuietTitle]) else {
                Text(t.title(insight), style = MaterialTheme.typography.titleMedium)
                Quiet(t.body(insight), Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun Big(value: String, note: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = Figure.medium)
        Quiet(note, Modifier.padding(start = 8.dp, bottom = 5.dp))
    }
}

@Composable
private fun TrainingCard(data: TodayData, go: Navigator, hero: Boolean) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val start = @Composable {
        val title = data.active?.name ?: data.next?.name ?: t[T.NoRoutinesTitle]
        Column {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            val exercises = data.active?.exercises?.map { it.name } ?: data.next?.exercises?.map { it.name }
            Quiet(exercises?.take(4)?.joinToString()?.ifEmpty { null } ?: t[T.NoRoutinesBody])
        }
        when {
            data.active != null -> Button({ go.open(Route.ActiveWorkout) }, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(LocalDomains.current.live, LocalDomains.current.onLive)) { Text(t[T.ResumeWorkout]) }
            data.next != null -> Button({ core.training.start(data.next, data.next.name); go.open(Route.ActiveWorkout) }, Modifier.heightIn(min = 48.dp)) { Text(t[T.StartWorkout]) }
            else -> Button({ go.open(Route.Plan) }, Modifier.heightIn(min = 48.dp)) { Text(t[T.MakePlan]) }
        }
    }
    val week = @Composable {
        WeekRhythm(data.rhythm, data.day, onTint = hero)
        if (data.planned > 0) Quiet(t.with(T.WorkoutsThisWeek, data.done, data.planned))
    }
    val gap = Arrangement.spacedBy(14.dp)
    BoxWithConstraints(Modifier.padding(bottom = 8.dp)) {
        if (maxWidth < 620.dp) Column(verticalArrangement = gap) { start(); week() }
        else Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), gap) { start() }
            Column(Modifier.weight(1f), gap) { week() }
        }
    }
}

/** The week as a rhythm: one stroke a day, as tall as the time spent moving. */
@Composable
fun WeekRhythm(days: List<DayValue>, today: LocalDate, modifier: Modifier = Modifier, onTint: Boolean = false) {
    val t = LocalTexts.current
    val color = LocalDomains.current.train
    val rest = if (onTint) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant
    val top = days.maxOf { it.value }.coerceAtLeast(45.0)
    val spoken = days.filter { it.value > 0 }.joinToString { "${t.weekday(it.day)} ${t.duration(it.value.toInt())}" }.ifEmpty { t[T.NothingLoggedYet] }
    Row(modifier.widthIn(max = 420.dp).fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEachIndexed { index, day ->
            Column(Modifier.width(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(56.dp), contentAlignment = Alignment.BottomCenter) {
                    val height = if (day.value > 0) (10 + 46 * (day.value / top)).dp else 4.dp
                    Box(Modifier.width(12.dp).height(height).clip(RoundedCornerShape(3.dp)).background(if (day.value > 0) color else rest))
                }
                val isToday = day.day == today
                Text(
                    t.weekdayLetters()[index], Modifier.padding(top = 6.dp).clip(MaterialTheme.shapes.extraSmall).background(if (isToday) MaterialTheme.colorScheme.onSurface else Color.Transparent).padding(horizontal = 6.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = if (isToday) FontWeight.Bold else null,
                    color = if (isToday) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FoodCard(data: TodayData, go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val fuel = LocalDomains.current.fuel
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        EnergyLine(data.food, data.target)
        val protein = data.food.totals[Nutrient.Protein]?.amount ?: 0.0
        data.target.proteinG?.let { goal ->
            Column {
                Line(t.of(Nutrient.Protein), "${t.number(protein)} / ${t.number(goal.toDouble())} g")
                Meter(protein, goal.toDouble(), fuel, "${t.of(Nutrient.Protein)} ${t.number(protein)} / $goal g")
            }
        }
        FilledTonalButton({ go.open(Route.AddFood(data.day.toString(), core.nutrition.mealNow().name)) }) { Text(t[T.AddFood]) }
    }
}

/** Energy so far, with what is left when there is a target. */
@Composable
fun EnergyLine(food: DayNutrition, target: NutritionTarget) {
    val t = LocalTexts.current
    val energy = food.totals[Nutrient.Energy]?.amount ?: 0.0
    val goal = target.energyKcal?.toDouble()
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(t.number(energy), style = Figure.large)
            Quiet(if (goal != null) "${t.with(T.OfTarget, t.number(goal))} kcal" else "kcal", Modifier.padding(start = 8.dp, bottom = 8.dp))
        }
        if (goal != null) {
            Meter(energy, goal, LocalDomains.current.fuel, "${t.number(energy)} ${t.with(T.OfTarget, t.kcal(goal))}", Modifier.padding(vertical = 6.dp))
            Quiet(if (energy <= goal) t.with(T.Remaining, t.kcal(goal - energy)) else t.with(T.OverBy, t.kcal(energy - goal)))
        }
    }
}

@Composable
fun WaterBlock(day: LocalDate, water: Int, goal: Int) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val text = "${t.number(water / 1000.0, 2)} / ${t.number(goal / 1000.0, 2)} l"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text, style = Figure.small)
        Meter(water.toDouble(), goal.toDouble(), LocalDomains.current.recover, text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            listOf(250, 500).forEach { amount -> OutlinedButton({ core.nutrition.addWater(amount, day) }) { Text(t.with(T.AddWater, amount)) } }
            if (water > 0) TextButton({ core.nutrition.undoWater(day) }) { Text(t[T.Undo]) }
        }
    }
}
