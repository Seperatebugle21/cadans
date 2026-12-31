package app.cadans.android.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.cadans.android.R
import app.cadans.android.platform.DeviceState
import app.cadans.android.platform.News
import app.cadans.android.platform.Reminders
import app.cadans.android.platform.Shortcuts
import app.cadans.android.platform.Stops
import app.cadans.android.ui.coach.CoachScreen
import app.cadans.android.ui.food.AddFoodScreen
import app.cadans.android.ui.food.AvoidScreen
import app.cadans.android.ui.food.FoodDayScreen
import app.cadans.android.ui.food.NutrientsScreen
import app.cadans.android.ui.food.ProductScreen
import app.cadans.android.ui.food.RecipeEditorScreen
import app.cadans.android.ui.food.RecipesScreen
import app.cadans.android.ui.food.ScannerDialog
import app.cadans.android.ui.food.ShoppingScreen
import app.cadans.android.ui.food.TargetsScreen
import app.cadans.android.ui.health.ActivitiesScreen
import app.cadans.android.ui.health.ActivityScreen
import app.cadans.android.ui.health.CheckInScreen
import app.cadans.android.ui.health.HealthScreen
import app.cadans.android.ui.health.LinksScreen
import app.cadans.android.ui.health.MetricScreen
import app.cadans.android.ui.health.MilestonesScreen
import app.cadans.android.ui.health.NightScreen
import app.cadans.android.ui.health.RecoveryScreen
import app.cadans.android.ui.health.ReportScreen
import app.cadans.android.ui.health.SleepScreen
import app.cadans.android.ui.health.WeekScreen
import app.cadans.android.ui.onboarding.OnboardingFlow
import app.cadans.android.ui.parts.LocalBarRoom
import app.cadans.android.ui.parts.LocalScreenScope
import app.cadans.android.ui.parts.LocalStage
import app.cadans.android.ui.parts.flood
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.settle
import app.cadans.android.ui.settings.AboutScreen
import app.cadans.android.ui.settings.AccountScreen
import app.cadans.android.ui.settings.AdminFeedbackScreen
import app.cadans.android.ui.settings.AdminLetInScreen
import app.cadans.android.ui.settings.AdminPeopleScreen
import app.cadans.android.ui.settings.AdminPersonScreen
import app.cadans.android.ui.settings.AdminProductsScreen
import app.cadans.android.ui.settings.AdminReportsScreen
import app.cadans.android.ui.settings.AdminServerScreen
import app.cadans.android.ui.settings.BackupScreen
import app.cadans.android.ui.settings.DeveloperScreen
import app.cadans.android.ui.settings.FeedbackScreen
import app.cadans.android.ui.settings.HealthDataScreen
import app.cadans.android.ui.settings.LocalLock
import app.cadans.android.ui.settings.Lock
import app.cadans.android.ui.settings.LockScreen
import app.cadans.android.ui.settings.PermissionsScreen
import app.cadans.android.ui.settings.ProfileScreen
import app.cadans.android.ui.settings.RemindersScreen
import app.cadans.android.ui.settings.SettingsScreen
import app.cadans.android.ui.settings.TrashScreen
import app.cadans.android.ui.settings.UpdatesScreen
import app.cadans.android.ui.social.AddFriendScreen
import app.cadans.android.ui.social.ChallengeScreen
import app.cadans.android.ui.social.FriendsScreen
import app.cadans.android.ui.social.GroupPeopleScreen
import app.cadans.android.ui.social.GroupScreen
import app.cadans.android.ui.social.NewChallengeScreen
import app.cadans.android.ui.social.NewGroupScreen
import app.cadans.android.ui.social.NewPostScreen
import app.cadans.android.ui.social.NewsScreen
import app.cadans.android.ui.social.PostScreen
import app.cadans.android.ui.social.PostsScreen
import app.cadans.android.ui.social.ReportContentScreen
import app.cadans.android.ui.social.ReportPersonScreen
import app.cadans.android.ui.social.SendRoutineScreen
import app.cadans.android.ui.social.SentRoutineScreen
import app.cadans.android.ui.social.SocialSettingsScreen
import app.cadans.android.ui.today.ArrangeScreen
import app.cadans.android.ui.today.TodayScreen
import app.cadans.android.ui.training.DayScreen
import app.cadans.android.ui.training.ExerciseScreen
import app.cadans.android.ui.training.ExercisesScreen
import app.cadans.android.ui.training.GirthsScreen
import app.cadans.android.ui.training.LogScreen
import app.cadans.android.ui.training.MuscleView
import app.cadans.android.ui.training.MusclesScreen
import app.cadans.android.ui.training.PlanScreen
import app.cadans.android.ui.training.ProgrammeScreen
import app.cadans.android.ui.training.ProgressScreen
import app.cadans.android.ui.training.ProposalScreen
import app.cadans.android.ui.training.RecordScreen
import app.cadans.android.ui.training.RoutineEditorScreen
import app.cadans.android.ui.training.SessionRunScreen
import app.cadans.android.ui.training.SessionScreen
import app.cadans.android.ui.training.TrainingScreen
import app.cadans.android.ui.training.WorkoutDetailScreen
import app.cadans.android.ui.training.WorkoutScreen
import app.cadans.app.AppCore
import app.cadans.app.Report
import app.cadans.coach.Coach
import app.cadans.health.Links
import app.cadans.health.Recovery
import app.cadans.home.Home
import app.cadans.home.Place
import app.cadans.model.CheckIn
import app.cadans.model.Food
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Nutrients
import app.cadans.nutrition.Targets
import app.cadans.session.SessionKind
import app.cadans.social.Challenge
import app.cadans.social.Group
import app.cadans.social.Post
import app.cadans.sync.Backup
import app.cadans.text.T
import app.cadans.training.PlanWish
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.math.floor

class Navigator(private val nav: NavHostController) {
    /** The card that was touched, from which the next screen grows. */
    private var touched: String? = null
    private val origins = mutableMapOf<String, String>()

    fun open(route: Route, from: String? = null) {
        touched = from
        if (tabs.any { it.route::class == route::class }) switch(route, keep = route == tabs.first { it.route::class == route::class }.route)
        else nav.navigate(route) { launchSingleTop = true }
    }

    fun back() {
        nav.popBackStack()
    }

    /** Back to the friends page, past everything opened from there. */
    fun toFriends() {
        if (!nav.popBackStack<Route.Friends>(false)) back()
    }

    /** Past the page with the wishes, to where somebody asked for a plan. */
    fun pastPlan() {
        if (!nav.popBackStack<Route.Plan>(true)) back()
    }

    /** Switching tabs keeps the place in each tab. Touching the one that is open goes back to its first screen. */
    fun tab(route: Route, isOpen: Boolean) {
        touched = null
        origins.clear()
        if (!isOpen || !nav.popBackStack(nav.graph.first { it.hasRoute(route::class) }.id, false)) switch(route)
    }

    /** Also for a card that leads to a tab. Without the saved state, touching the first tab after that would lead nowhere. */
    private fun switch(route: Route, keep: Boolean = true) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = keep
    }

    /** Leaves the current screen for another one, so that Back does not return to it. */
    fun replace(route: Route) {
        touched = null
        nav.popBackStack()
        nav.navigate(route) { launchSingleTop = true }
    }

    /** The card from which this screen grew, so that it can shrink back into it. */
    fun origin(entry: NavBackStackEntry): String? = origins[entry.id] ?: touched?.also {
        origins[entry.id] = it
        touched = null
    }
}

private class Tab(val route: Route, val icon: Int, val label: T)

private val tabs = listOf(
    Tab(Route.Today, R.drawable.ic_today, T.TabToday),
    Tab(Route.Training, R.drawable.ic_exercise, T.TabTraining),
    Tab(Route.Coach, R.drawable.ic_chat_bubble, T.TabCoach),
    Tab(Route.Food(), R.drawable.ic_restaurant, T.TabFood),
    Tab(Route.Health, R.drawable.ic_monitor_heart, T.TabHealth),
)

@Composable
fun CadansRoot(core: AppCore, device: DeviceState, start: Route = Route.Today, lock: Lock? = null) {
    val configuration = LocalConfiguration.current
    val texts = remember(device.language, configuration) { core.texts() }
    val context = LocalContext.current
    LaunchedEffect(texts) { Shortcuts.put(context, texts) }
    CompositionLocalProvider(LocalCore provides core, LocalTexts provides texts, LocalDevice provides device, LocalLock provides lock) {
        CadansTheme(device.theme) {
            Box(Modifier.fillMaxSize().background(LocalGround.current.field)) {
                // Nothing stays on screen behind the lock, not even an open dialog. What was typed is kept.
                val kept = rememberSaveableStateHolder()
                if (lock?.state?.locked == true) Painted(Place.Training) { LockScreen(lock) } else kept.SaveableStateProvider("app") { Forgiving("Start") { Contents(start) } }
            }
        }
    }
}

@Composable
private fun Contents(start: Route) {
    val known = live { it.profiles.profile() != null } ?: return
    var finishing by rememberSaveable { mutableStateOf(false) }
    // The last step of the introduction comes after the profile is saved, so it keeps the screen until it is done.
    if (!known || finishing) OnboardingFlow(onSaved = { finishing = true }, onDone = { finishing = false }) else MainScreens(start)
}

@Composable
private fun MainScreens(start: Route) {
    val controller = rememberNavController()
    val navigator = remember(controller) { Navigator(controller) }
    val news by News.asked.collectAsStateWithLifecycle()
    var scanning by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(news) {
        when ((news ?: return@LaunchedEffect).what) {
            News.Goal.Friends -> {
                navigator.open(Route.Friends)
                navigator.open(Route.News)
            }
            News.Goal.Code -> {
                navigator.open(Route.Friends)
                navigator.open(Route.AddFriend(News.code))
            }
            News.Goal.Ask -> navigator.open(Route.Coach)
            News.Goal.Desk -> navigator.open(Route.Developer)
            News.Goal.Week -> navigator.open(Route.Week())
            News.Goal.Scan -> {
                navigator.open(Route.Coach)
                scanning = true
            }
        }
        News.asked.value = null
    }
    if (scanning) Painted(Place.Night) {
        ScannerDialog({ scanning = false }) { code ->
            scanning = false
            navigator.open(Route.Product(code))
        }
    }
    MailCodeQuestion()
    FirstWords()
    val destination = controller.currentBackStackEntryAsState().value?.destination
    LaunchedEffect(destination) { Stops.place = destination?.route?.substringAfterLast("Route.")?.takeWhile { it.isLetter() } }
    val current = tabs.indexOfFirst { tab -> destination?.hasRoute(tab.route::class) == true }
    var touched by remember { mutableStateOf<Offset?>(null) }
    var last by remember { mutableIntStateOf(0) }
    if (current >= 0) last = current
    // On a wide window the bar stands on the colour of the part next to it.
    val side by animateColorAsState(groundOf(places[last]).field, settle(), label = "side")
    BoxWithConstraints(Modifier.fillMaxSize().background(side)) {
        val wide = maxWidth >= 720.dp
        CompositionLocalProvider(LocalBarRoom provides if (!wide && current >= 0) BAR + 28.dp else 0.dp) {
            // On a wide window the bar stands at the side and stays, on a phone it belongs to the main screens.
            Box(Modifier.fillMaxSize().padding(start = if (wide) BAR + 40.dp else 0.dp)) { Screens(controller, navigator, start, touched) }
        }
        val shown by animateFloatAsState(if (wide || current >= 0) 1f else 0f, if (LocalReducedMotion.current) snap() else settle(), label = "bar")
        if (shown > 0.01f) TabBar(
            current, wide, onNight = places[last] == Place.Night,
            Modifier.align(if (wide) Alignment.CenterStart else Alignment.BottomCenter).graphicsLayer { translationY = (1 - shown) * 160.dp.toPx() },
        ) { index, at ->
            touched = at
            navigator.tab(tabs[index].route, isOpen = index == last)
        }
    }
}

/** Asks who made an account when only the recovery code opened the data. After an answer it does not come back. */
@Composable
private fun MailCodeQuestion() {
    val account = LocalCore.current.account ?: return
    val t = LocalTexts.current
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(account) { shown = account.asksAboutMail() }
    if (!shown) return
    // Without a connection nothing is chosen, and the question comes again another time.
    fun choose(byMail: Boolean) {
        shown = false
        scope.launch { runCatching { account.setCodeByMail(byMail) }.onFailure { if (it is CancellationException) throw it } }
    }
    AlertDialog(
        onDismissRequest = { shown = false },
        title = { Text(t[T.CodeByMailAsk]) },
        text = { Text(t[T.CodeByMailAskBody]) },
        confirmButton = { TextButton({ choose(true) }) { Text(t[T.CodeByMailYes]) } },
        dismissButton = { TextButton({ choose(false) }) { Text(t[T.CodeByMailNo]) } },
    )
}

private val BAR = 68.dp
private val places = listOf(Place.Training, Place.Training, Place.Night, Place.Food, Place.Health)

/** The five parts of the app. The bright pill jumps to the chosen one and shows its name. */
@Composable
private fun TabBar(current: Int, upright: Boolean, onNight: Boolean, modifier: Modifier, onPick: (Int, Offset) -> Unit) {
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val still = LocalReducedMotion.current
    val ground = LocalGround.current
    // On a dark screen the bar is lighter, or nobody would see where it ends.
    val back by animateColorAsState(if (ground.dark || onNight) Color(0xFF3A2A24) else Night, settle(), label = "bar colour")
    val pill by animateColorAsState(if (current == 0) Color.White else groundOf(places[current.coerceAtLeast(0)]).let { if (ground.dark || places[current.coerceAtLeast(0)] == Place.Night) it.pop else it.field }, label = "pill")
    val weights = tabs.indices.map { i -> animateFloatAsState(if (i == current && !upright) 2.6f else 1f, if (still) snap() else spring(0.7f, 380f), label = "weight").value }
    val place by animateFloatAsState(current.coerceAtLeast(0).toFloat(), if (still) snap() else spring(0.66f, 360f), label = "place")
    val middles = remember { mutableStateListOf(*Array(tabs.size) { Offset.Zero }) }
    val shape = Modifier.background(back, CircleShape).padding(6.dp).drawBehind {
        if (current < 0) return@drawBehind
        // Between two parts the pill has a size between theirs.
        val low = floor(place.coerceIn(0f, tabs.lastIndex.toFloat())).toInt()
        val high = (low + 1).coerceAtMost(tabs.lastIndex)
        val part = place - low
        val whole = weights.sum()
        fun start(i: Int) = weights.take(i).sum() / whole
        val from = start(low) + (start(high) - start(low)) * part
        val long = (weights[low] + (weights[high] - weights[low]) * part) / whole
        val round = CornerRadius(minOf(size.width, size.height) / 2)
        if (upright) drawRoundRect(pill, Offset(0f, from * size.height), Size(size.width, long * size.height), round)
        else drawRoundRect(pill, Offset(from * size.width, 0f), Size(long * size.width, size.height), round)
    }
    val items = @Composable { size: (Float) -> Modifier ->
        tabs.forEachIndexed { index, tab ->
            val on = index == current
            val ink by animateColorAsState(if (on) (if (pill.luminance() < 0.2f) Color.White else Night) else Color.White, label = "ink")
            val name = t[tab.label]
            Row(
                size(weights[index]).onGloballyPositioned { middles[index] = it.boundsInRoot().center }.clip(CircleShape)
                    .selectable(on, role = Role.Tab) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onPick(index, middles[index])
                    }.semantics { contentDescription = name },
                Arrangement.Center, Alignment.CenterVertically,
            ) {
                Icon(painterResource(tab.icon), null, Modifier.size(26.dp), ink)
                AnimatedVisibility(on && !upright, enter = fadeIn(tween(200, 80)) + expandHorizontally(settle()), exit = fadeOut(tween(80)) + shrinkHorizontally(settle())) {
                    val style = MaterialTheme.typography.labelLarge
                    val largest = style.fontSize / LocalDensity.current.fontScale.coerceAtLeast(1f)
                    Text(name, Modifier.padding(start = 6.dp, end = 4.dp).clearAndSetSemantics { }, color = ink, maxLines = 1, softWrap = false, style = style, autoSize = TextAutoSize.StepBased(largest * 0.7f, largest, 0.5.sp))
                }
            }
        }
    }
    val outside = modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = if (upright) 14.dp else 10.dp, vertical = 14.dp)
    if (upright) Column(outside.width(BAR).height(BAR * tabs.size).then(shape)) { items { Modifier.fillMaxWidth().weight(it) } }
    else Row(outside.widthIn(max = 460.dp).fillMaxWidth().height(BAR).then(shape)) { items { Modifier.fillMaxHeight().weight(it) } }
}

private fun isTab(entry: NavBackStackEntry) = tabs.any { entry.destination.hasRoute(it.route::class) }

@Composable
private fun Screens(controller: NavHostController, go: Navigator, start: Route, touched: Offset?) {
    val still = LocalReducedMotion.current
    val rise = spring(0.88f, 330f, IntOffset.VisibilityThreshold)
    SharedTransitionLayout {
        CompositionLocalProvider(LocalStage provides this) {
            // The old screen waits underneath until the new one covers it: as a flood of colour, a card that grows or a sheet that rises.
            NavHost(
                controller, start,
                enterTransition = { if (still || (isTab(initialState) && isTab(targetState)) || go.origin(targetState) != null) EnterTransition.None else slideInVertically(rise) { it } },
                exitTransition = { if (still) ExitTransition.None else ExitTransition.KeepUntilTransitionsFinished },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { if (still || (isTab(initialState) && isTab(targetState)) || go.origin(initialState) != null) ExitTransition.None else slideOutVertically(tween(260)) { it } },
            ) { screens(go, touched) }
        }
    }
}

/** A screen with the colours of its place, that grows out of the card that opened it. */
private inline fun <reified R : Route> NavGraphBuilder.at(place: Place, go: Navigator, touched: Offset? = null, crossinline content: @Composable (R) -> Unit) = composable<R> { entry ->
    val origin = remember(entry) { go.origin(entry) }
    CompositionLocalProvider(LocalScreenScope provides this) {
        Painted(place) { Box(Modifier.fillMaxSize().grows(origin).flood(touched.takeIf { origin == null })) { Forgiving(R::class.simpleName.orEmpty()) { content(remember(entry) { entry.toRoute<R>() }) } } }
    }
}

private fun NavGraphBuilder.screens(go: Navigator, touched: Offset?) {
    at<Route.Today>(Place.Training, go, touched) { TodayScreen(go) }
    at<Route.Training>(Place.Training, go, touched) { TrainingScreen(go) }
    at<Route.Food>(Place.Food, go, touched) { FoodDayScreen(go, it.day?.let(LocalDate::parse)) }
    at<Route.Health>(Place.Health, go, touched) { HealthScreen(go) }
    at<Route.Coach>(Place.Night, go, touched) { CoachScreen(go) }

    at<Route.Arrange>(Place.Home, go) { ArrangeScreen(go) }

    at<Route.ActiveWorkout>(Place.Training, go) { WorkoutScreen(go) }
    at<Route.WorkoutDetail>(Place.Training, go) { WorkoutDetailScreen(go, it.id, it.justFinished) }
    at<Route.RoutineEditor>(Place.Training, go) { if (LocalCore.current.training.goals.leads(it.id)) ProgrammeScreen(go) else RoutineEditorScreen(go, it.id) }
    at<Route.Plan>(Place.Training, go) { PlanScreen(go) }
    at<Route.Proposal>(Place.Training, go) { ProposalScreen(go, PlanWish.of(it.wish)) }
    at<Route.Exercises>(Place.Training, go) { ExercisesScreen(go) }
    at<Route.ExerciseDetail>(Place.Training, go) { ExerciseScreen(go, it.id) }
    at<Route.Day>(Place.Training, go) { DayScreen(go, LocalDate.parse(it.day)) }
    at<Route.Programme>(Place.Training, go) { ProgrammeScreen(go) }
    at<Route.Log>(Place.Training, go) { LogScreen(go, it.day?.let(LocalDate::parse), it.workoutId) }
    at<Route.Progress>(Place.Training, go) { ProgressScreen(go) }
    at<Route.Record>(Place.Training, go) { RecordScreen(go, it.exerciseId) }
    at<Route.Girths>(Place.Blush, go) { GirthsScreen(go) }
    at<Route.Muscles>(Place.Blush, go) { MusclesScreen(go, MuscleView.valueOf(it.view)) }
    at<Route.Session>(Place.Training, go) { SessionScreen(go, SessionKind.valueOf(it.kind)) }
    at<Route.SessionRun>(Place.Training, go) { SessionRunScreen(go, SessionKind.valueOf(it.kind), it.minutes, it.turn) }

    at<Route.AddFood>(Place.Food, go) { AddFoodScreen(go, LocalDate.parse(it.day), Meal.valueOf(it.meal)) }
    at<Route.Nutrients>(Place.Food, go) { NutrientsScreen(go, LocalDate.parse(it.day)) }
    at<Route.Targets>(Place.Food, go) { TargetsScreen(go) }
    at<Route.Product>(Place.Food, go) { ProductScreen(go, it.code) }
    at<Route.Avoid>(Place.Food, go) { AvoidScreen(go) }
    at<Route.Recipes>(Place.Food, go) { RecipesScreen(go) }
    at<Route.Shopping>(Place.Food, go) { ShoppingScreen(go) }
    at<Route.RecipeEditor>(Place.Food, go) { RecipeEditorScreen(go, it.id, it.link) }

    at<Route.Recovery>(Place.Health, go) { RecoveryScreen(go) }
    at<Route.Sleep>(Place.Sky, go) { SleepScreen(go) }
    at<Route.Night>(Place.Sky, go) { NightScreen(go, LocalDate.parse(it.day)) }
    at<Route.MetricDetail>(Place.Health, go) { MetricScreen(go, Metric.valueOf(it.metric)) }
    at<Route.Activities>(Place.Friends, go) { ActivitiesScreen(go) }
    at<Route.Activity>(Place.Friends, go) { ActivityScreen(go, it.id) }
    at<Route.CheckIn>(Place.Blush, go) { CheckInScreen(go, LocalDate.parse(it.day)) }
    at<Route.Links>(Place.Health, go) { LinksScreen(go) }
    at<Route.Milestones>(Place.Sky, go) { MilestonesScreen(go) }
    at<Route.Report>(Place.Health, go) { ReportScreen(go) }
    at<Route.Week>(Place.Health, go) { WeekScreen(go, it.back) }

    at<Route.Settings>(Place.Home, go) { SettingsScreen(go) }
    at<Route.ProfileSettings>(Place.Home, go) { ProfileScreen(go) }
    at<Route.Permissions>(Place.Home, go) { PermissionsScreen(go) }
    at<Route.Reminders>(Place.Home, go) { RemindersScreen(go) }
    at<Route.HealthData>(Place.Home, go) { HealthDataScreen(go) }
    at<Route.Backup>(Place.Home, go) { BackupScreen(go) }
    at<Route.Trash>(Place.Home, go) { TrashScreen(go) }
    at<Route.Account>(Place.Home, go) { AccountScreen(go) }
    at<Route.About>(Place.Home, go) { AboutScreen(go) }
    at<Route.Updates>(Place.Home, go) { UpdatesScreen(go) }
    at<Route.Feedback>(Place.Home, go) { FeedbackScreen(go) }
    at<Route.Developer>(Place.Home, go) { DeveloperScreen(go) }
    at<Route.AdminReports>(Place.Home, go) { AdminReportsScreen(go) }
    at<Route.AdminFeedback>(Place.Home, go) { AdminFeedbackScreen(go) }
    at<Route.AdminProducts>(Place.Home, go) { AdminProductsScreen(go) }
    at<Route.AdminPeople>(Place.Home, go) { AdminPeopleScreen(go) }
    at<Route.AdminPerson>(Place.Home, go) { AdminPersonScreen(go, it.id) }
    at<Route.AdminLetIn>(Place.Home, go) { AdminLetInScreen(go) }
    at<Route.AdminServer>(Place.Home, go) { AdminServerScreen(go) }

    at<Route.Friends>(Place.Friends, go) { FriendsScreen(go) }
    at<Route.AddFriend>(Place.Friends, go) { AddFriendScreen(go, it.code) }
    at<Route.SendRoutine>(Place.Friends, go) { SendRoutineScreen(go, it.id) }
    at<Route.SentRoutine>(Place.Friends, go) { SentRoutineScreen(go, it.id) }
    at<Route.SocialSettings>(Place.Friends, go) { SocialSettingsScreen(go) }
    at<Route.ReportPerson>(Place.Friends, go) { ReportPersonScreen(go, it.id, it.name) }
    at<Route.Challenge>(Place.Friends, go) { ChallengeScreen(go, it.id) }
    at<Route.NewChallenge>(Place.Friends, go) { NewChallengeScreen(go, it.group) }
    at<Route.Group>(Place.Friends, go) { GroupScreen(go, it.id) }
    at<Route.GroupPeople>(Place.Friends, go) { GroupPeopleScreen(go, it.id) }
    at<Route.NewGroup>(Place.Friends, go) { NewGroupScreen(go) }
    at<Route.News>(Place.Friends, go) { NewsScreen(go) }
    at<Route.Post>(Place.Friends, go) { PostScreen(go, it.id) }
    at<Route.Posts>(Place.Friends, go) { PostsScreen(go, it.challenge) }
    at<Route.NewPost>(Place.Friends, go) { NewPostScreen(go, it.group, it.challenge, it.week, it.parts) }
    at<Route.ReportContent>(Place.Friends, go) { ReportContentScreen(go, it.post, it.comment) }
}
