package app.cadans.android.ui.today

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.StatusBarOn
import app.cadans.android.ui.groundOf
import app.cadans.android.ui.health.MilestoneBlock
import app.cadans.android.ui.health.iconOf
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Bars
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Face
import app.cadans.android.ui.parts.FoodPlate
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LeadPanel
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.LocalArrival
import app.cadans.android.ui.parts.LocalBarRoom
import app.cadans.android.ui.parts.Moon
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Ring
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Spark
import app.cadans.android.ui.parts.Together
import app.cadans.android.ui.parts.WeekRhythm
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.rememberArrival
import app.cadans.android.ui.parts.rising
import app.cadans.android.ui.settings.UpdateCard
import app.cadans.android.ui.social.Problem
import app.cadans.android.ui.social.rememberRequests
import app.cadans.android.ui.training.MuscleView
import app.cadans.android.ui.training.PlanChoice
import app.cadans.android.ui.training.Trained
import app.cadans.app.AppCore
import app.cadans.app.DayValue
import app.cadans.app.MilestoneProgress
import app.cadans.app.Movement
import app.cadans.app.MuscleVolume
import app.cadans.app.PlanState
import app.cadans.app.PlanToday
import app.cadans.app.Version
import app.cadans.app.Week
import app.cadans.app.movements
import app.cadans.coach.Coach
import app.cadans.coach.Insight
import app.cadans.health.Recovery
import app.cadans.health.RecoveryEstimate
import app.cadans.home.HomeCard
import app.cadans.home.Place
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.CheckIn
import app.cadans.model.CoachPermission
import app.cadans.model.ExtraWork
import app.cadans.model.Food
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.model.Routine
import app.cadans.model.SleepNight
import app.cadans.model.Workout
import app.cadans.nutrition.DayNutrition
import app.cadans.social.Asks
import app.cadans.social.ChallengeBoard
import app.cadans.social.SocialState
import app.cadans.text.T
import app.cadans.training.CatchUp
import app.cadans.training.VolumeVerdict
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private data class TodayData(
    val day: LocalDate,
    val cards: List<HomeCard>,
    val active: Workout?,
    val next: Routine?,
    val plan: PlanToday,
    /** A training of this week that was missed, with a day on which it still fits. */
    val catchUp: CatchUp?,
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
    val steps: List<DayValue>,
    val movement: Movement?,
    /** What was done today without a training. */
    val extras: List<ExtraWork>,
    val weights: List<DayValue>,
    val weight: Measurement?,
    val weightChange: Double?,
    val muscles: List<MuscleVolume>,
    val insight: Insight?,
    val social: SocialState?,
    /** What runs now, with what still asks something first. */
    val challenges: List<ChallengeBoard>,
    val milestones: List<MilestoneProgress>,
    /** On Sunday and Monday: how many weeks ago the week is that is worth a look, with its numbers. */
    val week: Pair<Int, Week>?,
    /** A newer version of the app than this one. */
    val newer: Version?,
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
        plan = core.training.planToday(),
        catchUp = core.training.catchUp(),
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
        steps = core.health.daily(Metric.Steps, day.minus(6, DateTimeUnit.DAY), day),
        movement = core.movements(day, 7).firstOrNull(),
        extras = core.training.extras.between(day, day),
        weights = core.health.daily(Metric.Weight, day.minus(90, DateTimeUnit.DAY), day),
        weight = core.health.latest(Metric.Weight),
        weightChange = core.health.weightChangePerWeek(),
        muscles = core.training.muscleVolume(day),
        insight = insight,
        social = core.social?.state?.value,
        challenges = core.social?.running().orEmpty(),
        milestones = core.milestones.all().take(3),
        week = core.reports.weekToLookAt()?.let { it to core.reports.week(it) },
        newer = core.updates.newer(),
    )
}

/** A deck of cards that fills the screen. Each has the colour of the part of the app that it grows into. */
@Composable
fun TodayScreen(go: Navigator) {
    val social = LocalCore.current.social?.state?.collectAsStateWithLifecycle()?.value
    val data = live(social?.me?.id, also = social) { read(it) }
    val arrival = rememberArrival(data != null)
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalGround.current.field)) {
        if (data == null) return@BoxWithConstraints
        val narrow = maxWidth < 720.dp
        val top by remember(narrow, data.cards) { derivedStateOf { if (narrow) data.cards.getOrNull(list.underTheClock()) else data.cards.firstOrNull() } }
        StatusBarOn(groundOf(top?.place ?: Place.Training))
        CompositionLocalProvider(LocalArrival provides arrival) {
            if (narrow) {
                LazyColumn(Modifier.fillMaxSize(), list) { deck(data, data.cards, list, go, first = true) }
                ClockStrip(data.cards, list)
            } else {
                // On a wide window the first card stands still at the side of the others.
                Row {
                    LazyColumn(Modifier.weight(1f).fillMaxHeight()) { deck(data, data.cards.take(1), null, go, first = true) }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        LazyColumn(Modifier.fillMaxSize(), list) { deck(data, data.cards.drop(1), list, go, first = false) }
                        ClockStrip(data.cards.drop(1), list)
                    }
                }
            }
        }
    }
}

/** The card that reaches the clock of the phone, about 30 pixels of a normal screen from the top. */
private fun LazyListState.underTheClock(): Int = layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= layoutInfo.viewportSize.width / 13 }?.index ?: 0

/** Keeps the clock readable while text slides underneath it. It has the colour of the card that is there. */
@Composable
private fun ClockStrip(cards: List<HomeCard>, list: LazyListState) {
    val index by remember(list) { derivedStateOf { list.underTheClock() } }
    val moved by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 40 } }
    val place = cards.getOrNull(index)?.place ?: return
    val ground = groundOf(place)
    val color by animateColorAsState(if (cards.getOrNull(index - 1)?.place == place) ground.panel else ground.field, tween(180), label = "strip")
    val shown by animateFloatAsState(if (moved) 1f else 0f, tween(180), label = "strip shown")
    Spacer(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = 6.dp)))
            .drawBehind { drawRect(Brush.verticalGradient(0.75f to color, 1f to color.copy(alpha = 0f)), alpha = shown) },
    )
}

private fun LazyListScope.deck(data: TodayData, cards: List<HomeCard>, list: LazyListState?, go: Navigator, first: Boolean) {
    if (cards.isEmpty() && first) item { Column(Modifier.statusBarsPadding().padding(horizontal = 24.dp)) { Header(data.day, go) } }
    itemsIndexed(cards, key = { _, card -> card }) { index, card ->
        Painted(card.place) { DeckCard(card, index, cards, data, list, go, header = first && index == 0) }
    }
}

@Composable
private fun LazyItemScope.DeckCard(card: HomeCard, index: Int, cards: List<HomeCard>, data: TodayData, list: LazyListState?, go: Navigator, header: Boolean) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val last = index == cards.lastIndex
    // Two neighbours of the same colour still have to look like two cards.
    val field = if (cards.getOrNull(index - 1)?.place == card.place) ground.panel else ground.field
    val route = target(card, data)
    val key = "today-$card"
    val open = if (route == null) Modifier else Modifier.clickable(role = Role.Button) { go.open(route, key) }
    val fill = if (last) Modifier.heightIn(min = 240.dp) else Modifier
    Box(
        Modifier.animateItem().graphicsLayer {
            // The card that leaves stays a little behind, so that the next one slides over it.
            if (list != null && list.firstVisibleItemIndex == index) translationY = list.firstVisibleItemScrollOffset * 0.38f
        }.arrive(index, 420.dp, fades = false).grows(key).drawBehind {
            val corner = if (index == 0) 0f else 38.dp.toPx()
            // It goes on underneath the next one.
            val below = if (card == HomeCard.Water && data.water > 0) ground.water else field
            drawRect(below, Offset(0f, size.height - 1f), Size(size.width, (if (last) 2000.dp else 60.dp).toPx()))
            drawRoundRect(field, size = size, cornerRadius = CornerRadius(corner))
            drawRect(field, Offset(0f, size.height / 2), Size(size.width, size.height / 2))
        }.then(if (card == HomeCard.Water) Modifier.clip(RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)).rising(data.water.toDouble() / data.target.waterMl.coerceAtLeast(1), ground.water) else Modifier)
            .then(if (header) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier)
            .then(open).then(fill).fillMaxWidth(),
    ) {
        Column(Modifier.widthIn(max = PageWidth).padding(start = 24.dp, end = 24.dp, top = if (header) 6.dp else 26.dp, bottom = if (last) LocalBarRoom.current + 56.dp else 30.dp)) {
            if (header) {
                Header(data.day, go)
                data.newer?.let { version -> UpdateCard(version, Modifier.padding(bottom = 22.dp)) { go.open(Route.Updates) } }
                data.catchUp?.let { late -> LeadPanel(t.missed(late), t.fits(late), Modifier.padding(bottom = 22.dp)) { go.open(Route.Day(late.missed.day.toString())) } }
                // Leads to the page about the week, on the days that it is about to end or just did.
                data.week?.let { (back, week) ->
                    // From now on, leaving the app counts.
                    val card = LocalCore.current.reports.card
                    LaunchedEffect(week.from) { card.seen(week) }
                    LeadPanel(t[T.WeekTitle], t.summary(week), Modifier.padding(bottom = 22.dp)) { go.open(Route.Week(back)) }
                }
            }
            CompositionLocalProvider(LocalGround provides if (field == ground.panel || card == HomeCard.Water) ground.onCard else ground) {
                Contents(card, data, go, lead = index == 0 && header)
            }
        }
    }
}

@Composable
private fun Header(day: LocalDate, go: Navigator) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t.with(T.DateWithWeekday, t.weekday(day).replaceFirstChar { it.uppercase() }, t.date(day)), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Action(R.drawable.ic_tune, t[T.CustomizeHome]) { go.open(Route.Arrange) }
        Action(R.drawable.ic_settings, t[T.Settings]) { go.open(Route.Settings) }
    }
}

private fun target(card: HomeCard, data: TodayData): Route? = when (card) {
    HomeCard.Training -> Route.Training
    HomeCard.Nutrition -> Route.Food()
    HomeCard.Recovery -> Route.Recovery
    HomeCard.Sleep -> Route.Sleep
    HomeCard.CheckIn -> Route.CheckIn(data.day.toString())
    HomeCard.Activity -> Route.Activities
    HomeCard.Water -> null
    HomeCard.Weight -> Route.MetricDetail(Metric.Weight.name)
    HomeCard.Muscles -> Route.Muscles(MuscleView.Done.name)
    HomeCard.Friends -> Route.Friends
    HomeCard.Milestones -> Route.Milestones
    HomeCard.Coach -> Route.Coach
}

/** The name of the card, its one message in large type, and a picture next to it. */
@Composable
private fun Told(name: String, picture: @Composable (() -> Unit)? = null, message: @Composable ColumnScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            message()
        }
        if (picture != null) Box(Modifier.padding(start = 16.dp).width(116.dp)) { picture() }
    }
}

@Composable
private fun Contents(card: HomeCard, data: TodayData, go: Navigator, lead: Boolean) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val name = t.of(card)
    when (card) {
        HomeCard.Training -> TrainingCard(data, go, lead)
        HomeCard.Nutrition -> {
            val (left, words) = energyLeft(data.food, data.target)
            Told(name, { FoodPlate((data.food.totals[Nutrient.Energy]?.amount ?: 0.0) / (data.target.energyKcal ?: Int.MAX_VALUE)) }) {
                Rolling(left, Figure.large)
                Quiet(words)
            }
            Button({ go.open(Route.AddFood(data.day.toString(), core.nutrition.mealNow().name)) }, Modifier.padding(top = 18.dp)) { Text(t[T.AddFood]) }
        }
        HomeCard.Recovery -> {
            val estimate = data.recovery
            if (estimate == null) Told(name) { Quiet(t[T.RecoveryNone]) }
            else Told(name, { Ring(estimate.score / 100.0, "${estimate.score} / 100", line = 18.dp) { Glyph(R.drawable.ic_ecg_heart, modifier = Modifier.size(34.dp)) } }) {
                Rolling("${estimate.score}", Figure.large)
                Text(t.of(estimate.band), style = MaterialTheme.typography.titleMedium)
            }
        }
        HomeCard.Sleep -> {
            val night = data.night
            if (night == null) Told(name) { Quiet(t[T.SleepEmpty]) }
            else Told(name, { Moon(night.asleepMinutes.toDouble() / data.sleepGoal) }) {
                Headline(t.duration(night.asleepMinutes), style = MaterialTheme.typography.headlineLarge)
                Quiet(t.with(T.GoalValue, t.duration(data.sleepGoal)))
            }
        }
        HomeCard.CheckIn -> Told(name, { Face(data.checkIn?.mood ?: 3) }) {
            Headline(t[if (data.checkIn == null) T.HowAreYou else T.CheckInDone], style = MaterialTheme.typography.headlineMedium)
        }
        HomeCard.Activity -> {
            val steps = data.steps.lastOrNull { it.day == data.day }?.value
            Told(name, { Bars(data.steps.map { it.value }) }) {
                if (steps != null) Rolling(t.number(steps), Figure.medium)
                if (steps != null) Quiet(t.within(t.of(Metric.Steps)))
                if (steps == null && data.movement == null) Quiet(t[T.ActivitiesEmpty])
            }
            data.movement?.workout?.let { Entry(it.name, t.facts(it), iconOf(ActivityType.Gym)) { go.open(Route.WorkoutDetail(it.id)) } }
            data.movement?.activity?.let { a -> Entry(t.of(a.type), "${t.relative(a.day)} · ${t.duration(a.minutes)}", iconOf(a.type)) { go.open(Route.Activity(a.id)) } }
        }
        HomeCard.Water -> Told(name) { WaterBlock(data.day, data.water, data.target.waterMl) }
        HomeCard.Weight -> {
            Told(name) {
                if (data.weight == null) Quiet(t[T.NothingLoggedYet]) else {
                    Rolling(t.kg(data.weight.value), Figure.large)
                    Quiet(listOfNotNull(t.relative(data.weight.day), data.weightChange?.let { t.with(T.PerWeek, (if (it > 0) "+" else "") + t.number(it, 1) + " kg") }).joinToString(" · "))
                }
            }
            if (data.weights.size > 2) Spark(data.weights.map { it.value }, Modifier.padding(top = 16.dp).height(84.dp), LocalGround.current.pop)
        }
        HomeCard.Muscles -> Told(name) {
            val low = data.muscles.filter { it.verdict == VolumeVerdict.Low }.sortedBy { it.sets }
            if (data.muscles.all { it.sets == 0.0 }) Quiet(t[T.NothingLoggedYet])
            else low.take(3).forEach { Line(t.of(it.muscle), t.with(T.SetCount, t.number(it.sets, 1)), t.of(it.verdict)) }
        }
        HomeCard.Friends -> FriendsCard(name, data, go)
        HomeCard.Milestones -> {
            Text(name, style = MaterialTheme.typography.titleMedium)
            data.milestones.forEach { MilestoneBlock(it) }
        }
        HomeCard.Coach -> Told(name) {
            val insight = data.insight
            Headline(if (insight == null) t[T.CoachQuietTitle] else t.title(insight), style = MaterialTheme.typography.headlineMedium)
            Quiet(if (insight != null) t.body(insight) else t[if (core.profiles.consents().granted.isEmpty()) T.CoachOffBody else T.CoachQuietBody], Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun FriendsCard(name: String, data: TodayData, go: Navigator) {
    val t = LocalTexts.current
    val book = LocalCore.current.social ?: return
    val requests = rememberRequests()
    val social = data.social?.takeIf { it.me != null }
    val board = data.challenges.firstOrNull()
    Told(name, { Together(board?.share(board.mine) ?: 0.5, board?.share(board.standings.firstOrNull { !it.me }) ?: 0.5) }) {
        val moment = social?.moments?.firstOrNull { it.person != social.me?.id }
        when {
            board != null -> {
                Headline(t.title(board.challenge), style = MaterialTheme.typography.headlineMedium)
                val left = board.left
                if (board.asks == Asks.Something && left != null) {
                    if (!board.challenge.isHabit) Rolling(t.count(board.challenge.measure, left), Figure.large)
                    Quiet(t.left(board))
                } else {
                    Quiet(if (board.asks == Asks.Done) t.done(board) else t.progress(board))
                    t.next(board)?.let { Quiet(it) }
                }
            }
            moment != null -> {
                Headline(moment.name, style = MaterialTheme.typography.headlineMedium)
                Quiet(t.text(moment))
            }
            social?.friends?.isNotEmpty() == true -> Quiet(t[T.MomentsNone])
            else -> {
                Headline(t[T.FriendsStart], style = MaterialTheme.typography.headlineMedium)
                Quiet(t[T.FriendsStartBody])
            }
        }
    }
    if (board != null && board.asks == Asks.Something && board.challenge.measure.entered && social?.me?.suspended == false) {
        val all = board.finish
        Button(
            {
                // Everything of today in one tap.
                if (all == null) go.open(Route.Challenge(board.challenge.id)) else requests.run { book.enter(board.challenge.id, data.day, all, note = board.mineOn(data.day)?.note.orEmpty()) }
            },
            Modifier.padding(top = 18.dp, bottom = 10.dp), enabled = !requests.busy,
        ) { Text(if (all == null) t[T.EntryAdd] else t.finish(board)) }
        Problem(requests)
    }
    data.challenges.drop(1).take(2).forEach { Line(t.title(it.challenge), if (it.asks == Asks.Done) t.done(it) else t.progress(it)) }
    social?.asking?.size?.takeIf { it > 0 }?.let { Line(t[T.FriendAsks], t.number(it.toDouble())) }
    if (social != null) book.offers().firstOrNull()?.let { Line(t.with(T.RoutineFrom, it.name), "", it.routine.name) }
    social?.invitations?.firstOrNull()?.let { Line(t.with(T.ChallengeInvite, it.by ?: t[T.SomebodyElse]), "", t.title(it)) }
}

@Composable
private fun TrainingCard(data: TodayData, go: Navigator, lead: Boolean) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val exercises = data.active?.exercises?.map { it.name } ?: data.next?.exercises?.map { it.name }
    // On a day without an open training the card says so, and what comes after it.
    val calm = if (data.active != null) null else when (data.plan.state) {
        PlanState.None, PlanState.Open -> null
        PlanState.Done -> T.Day_Done
        PlanState.Skipped -> T.Day_Skipped
        PlanState.Rest -> T.Day_Rest
    }
    Text(if (data.planned > 0) t.with(T.WorkoutsThisWeek, data.done, data.planned) else t.of(HomeCard.Training), style = MaterialTheme.typography.titleMedium)
    Headline(data.active?.name ?: calm?.let { t[it] } ?: data.next?.name ?: t[T.NoRoutinesTitle], Modifier.padding(vertical = 6.dp), if (lead) MaterialTheme.typography.displaySmall.copy(fontSize = 58.sp) else MaterialTheme.typography.headlineLarge)
    Quiet(if (calm != null) data.plan.next?.let(t::next) ?: "" else exercises?.take(4)?.joinToString()?.ifEmpty { null } ?: t[T.NoRoutinesBody])
    WeekRhythm(data.rhythm, data.day, Modifier.padding(vertical = 24.dp), if (lead) 132.dp else 76.dp)
    if (data.extras.isNotEmpty()) Quiet(t.with(T.ExtraToday, data.extras.joinToString { t.done(it) }), Modifier.padding(bottom = 18.dp))
    when {
        data.active != null -> Go(t[T.ResumeWorkout], { go.open(Route.ActiveWorkout) })
        data.next != null && calm == null -> Go(t[T.StartWorkout], { core.training.start(data.next, data.next.name); go.open(Route.ActiveWorkout) })
        calm == null -> Go(t[T.MakePlan], { go.open(Route.Plan) })
    }
    // During a training there is something better to do.
    if (data.active == null) FlowRow(Modifier.padding(top = if (calm == null) 10.dp else 0.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        PlanChoice(data.plan)
        Trained(go)
    }
}

/** The number that matters now, and what it says: what is left, what was too much, or without a goal what was eaten. */
@Composable
fun energyLeft(food: DayNutrition, target: NutritionTarget): Pair<String, String> {
    val t = LocalTexts.current
    val energy = food.totals[Nutrient.Energy]?.amount ?: 0.0
    val goal = target.energyKcal?.toDouble() ?: return t.number(energy) to t[T.KcalEaten]
    return if (energy <= goal) t.number(goal - energy) to t[T.KcalLeft] else t.number(energy - goal) to t[T.KcalOver]
}

@Composable
fun WaterBlock(day: LocalDate, water: Int, goal: Int) {
    val core = LocalCore.current
    val t = LocalTexts.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Rolling(t.number(water / 1000.0, 2), Figure.large)
        Text("${t.with(T.OfTarget, t.number(goal / 1000.0, 2))} l", style = MaterialTheme.typography.titleMedium)
        FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            listOf(250, 500).forEach { amount -> Button({ core.nutrition.addWater(amount, day) }) { Text(t.with(T.AddWater, amount)) } }
            if (water > 0) SoftButton({ core.nutrition.undoWater(day) }) { Text(t[T.Undo]) }
        }
    }
}
