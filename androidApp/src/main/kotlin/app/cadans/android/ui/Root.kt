package app.cadans.android.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.cadans.android.R
import app.cadans.android.platform.DeviceState
import app.cadans.android.ui.coach.CoachScreen
import app.cadans.android.ui.food.AddFoodScreen
import app.cadans.android.ui.food.FoodDayScreen
import app.cadans.android.ui.food.NutrientsScreen
import app.cadans.android.ui.food.RecipeEditorScreen
import app.cadans.android.ui.food.RecipesScreen
import app.cadans.android.ui.food.ShoppingScreen
import app.cadans.android.ui.food.TargetsScreen
import app.cadans.android.ui.health.ActivitiesScreen
import app.cadans.android.ui.health.CheckInScreen
import app.cadans.android.ui.health.HealthScreen
import app.cadans.android.ui.health.LinksScreen
import app.cadans.android.ui.health.MetricScreen
import app.cadans.android.ui.health.MilestonesScreen
import app.cadans.android.ui.health.RecoveryScreen
import app.cadans.android.ui.health.ReportScreen
import app.cadans.android.ui.health.SleepScreen
import app.cadans.android.ui.onboarding.OnboardingFlow
import app.cadans.android.ui.settings.AboutScreen
import app.cadans.android.ui.settings.AccountScreen
import app.cadans.android.ui.settings.BackupScreen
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
import app.cadans.android.ui.social.AddFriendScreen
import app.cadans.android.ui.social.ChallengeScreen
import app.cadans.android.ui.social.FriendsScreen
import app.cadans.android.ui.social.NewChallengeScreen
import app.cadans.android.ui.social.ReportPersonScreen
import app.cadans.android.ui.social.SocialSettingsScreen
import app.cadans.android.ui.today.ArrangeScreen
import app.cadans.android.ui.today.TodayScreen
import app.cadans.android.ui.training.ExerciseScreen
import app.cadans.android.ui.training.ExercisesScreen
import app.cadans.android.ui.training.MusclesScreen
import app.cadans.android.ui.training.PlanScreen
import app.cadans.android.ui.training.RoutineEditorScreen
import app.cadans.android.ui.training.TrainingScreen
import app.cadans.android.ui.training.WorkoutDetailScreen
import app.cadans.android.ui.training.WorkoutScreen
import app.cadans.app.AppCore
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.text.T
import kotlinx.datetime.LocalDate

class Navigator(private val nav: NavHostController) {
    fun open(route: Route) = nav.navigate(route) { launchSingleTop = true }

    fun back() {
        nav.popBackStack()
    }

    /** Switching tabs keeps the place in each tab. */
    fun tab(route: Route) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** Leaves the current screen for another one, so that Back does not return to it. */
    fun replace(route: Route) {
        nav.popBackStack()
        nav.navigate(route) { launchSingleTop = true }
    }
}

private class Tab(val route: Route, val icon: Int, val label: T)

private val tabs = listOf(
    Tab(Route.Today, R.drawable.ic_today, T.TabToday),
    Tab(Route.Training, R.drawable.ic_exercise, T.TabTraining),
    Tab(Route.Food(), R.drawable.ic_restaurant, T.TabFood),
    Tab(Route.Health, R.drawable.ic_monitor_heart, T.TabHealth),
)

@Composable
fun CadansRoot(core: AppCore, device: DeviceState, start: Route = Route.Today, lock: Lock? = null) {
    val configuration = LocalConfiguration.current
    val texts = remember(device.language, configuration) { core.texts() }
    CompositionLocalProvider(LocalCore provides core, LocalTexts provides texts, LocalDevice provides device, LocalLock provides lock) {
        CadansTheme(device.theme) {
            Surface(Modifier.fillMaxSize()) {
                // Nothing stays on screen behind the lock, not even an open dialog. What was typed is kept.
                val kept = rememberSaveableStateHolder()
                if (lock?.state?.locked == true) LockScreen(lock) else kept.SaveableStateProvider("app") { Contents(start) }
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
    val t = LocalTexts.current
    val destination = controller.currentBackStackEntryAsState().value?.destination
    val current = tabs.firstOrNull { tab -> destination?.hasRoute(tab.route::class) == true }
    val suite = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
    // On a phone the bar belongs to the four main screens. A rail costs no height, so it stays.
    val layout = if (current == null && suite == NavigationSuiteType.ShortNavigationBarCompact) NavigationSuiteType.None else suite
    NavigationSuiteScaffold(
        layoutType = layout,
        navigationSuiteItems = {
            tabs.forEach { tab ->
                item(selected = tab === current, onClick = { navigator.tab(tab.route) }, icon = { Icon(painterResource(tab.icon), null) }, label = { Text(t[tab.label], Modifier.padding(horizontal = 2.dp), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize)) })
            }
        },
    ) { Box(Modifier.fillMaxSize()) { Screens(controller, navigator, start) } }
}

@Composable
private fun Screens(controller: NavHostController, go: Navigator, start: Route) {
    val still = LocalReducedMotion.current
    val enter = if (still) EnterTransition.None else fadeIn(tween(200)) + slideInHorizontally(tween(250)) { it / 12 }
    val exit = if (still) ExitTransition.None else fadeOut(tween(120))
    val back = if (still) ExitTransition.None else fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { it / 12 }
    NavHost(
        controller, start,
        enterTransition = { enter }, exitTransition = { exit },
        popEnterTransition = { if (still) EnterTransition.None else fadeIn(tween(150)) }, popExitTransition = { back },
    ) {
        composable<Route.Today> { TodayScreen(go) }
        composable<Route.Training> { TrainingScreen(go) }
        composable<Route.Food> { FoodDayScreen(go, it.toRoute<Route.Food>().day?.let(LocalDate::parse)) }
        composable<Route.Health> { HealthScreen(go) }

        composable<Route.Arrange> { ArrangeScreen(go) }
        composable<Route.Coach> { CoachScreen(go) }

        composable<Route.ActiveWorkout> { WorkoutScreen(go) }
        composable<Route.WorkoutDetail> { entry -> entry.toRoute<Route.WorkoutDetail>().let { WorkoutDetailScreen(go, it.id, it.justFinished) } }
        composable<Route.RoutineEditor> { RoutineEditorScreen(go, it.toRoute<Route.RoutineEditor>().id) }
        composable<Route.Plan> { PlanScreen(go) }
        composable<Route.Exercises> { ExercisesScreen(go) }
        composable<Route.ExerciseDetail> { ExerciseScreen(go, it.toRoute<Route.ExerciseDetail>().id) }
        composable<Route.Muscles> { MusclesScreen(go) }

        composable<Route.AddFood> { entry -> entry.toRoute<Route.AddFood>().let { AddFoodScreen(go, LocalDate.parse(it.day), Meal.valueOf(it.meal)) } }
        composable<Route.Nutrients> { NutrientsScreen(go, LocalDate.parse(it.toRoute<Route.Nutrients>().day)) }
        composable<Route.Targets> { TargetsScreen(go) }
        composable<Route.Recipes> { RecipesScreen(go) }
        composable<Route.Shopping> { ShoppingScreen(go) }
        composable<Route.RecipeEditor> { RecipeEditorScreen(go, it.toRoute<Route.RecipeEditor>().id) }

        composable<Route.Recovery> { RecoveryScreen(go) }
        composable<Route.Sleep> { SleepScreen(go) }
        composable<Route.MetricDetail> { MetricScreen(go, Metric.valueOf(it.toRoute<Route.MetricDetail>().metric)) }
        composable<Route.Activities> { ActivitiesScreen(go) }
        composable<Route.CheckIn> { CheckInScreen(go, LocalDate.parse(it.toRoute<Route.CheckIn>().day)) }
        composable<Route.Links> { LinksScreen(go) }
        composable<Route.Milestones> { MilestonesScreen(go) }
        composable<Route.Report> { ReportScreen(go) }

        composable<Route.Settings> { SettingsScreen(go) }
        composable<Route.ProfileSettings> { ProfileScreen(go) }
        composable<Route.Permissions> { PermissionsScreen(go) }
        composable<Route.Reminders> { RemindersScreen(go) }
        composable<Route.HealthData> { HealthDataScreen(go) }
        composable<Route.Backup> { BackupScreen(go) }
        composable<Route.Trash> { TrashScreen(go) }
        composable<Route.Account> { AccountScreen(go) }
        composable<Route.About> { AboutScreen(go) }
        composable<Route.Feedback> { FeedbackScreen(go) }

        composable<Route.Friends> { FriendsScreen(go) }
        composable<Route.AddFriend> { AddFriendScreen(go) }
        composable<Route.SocialSettings> { SocialSettingsScreen(go) }
        composable<Route.ReportPerson> { entry -> entry.toRoute<Route.ReportPerson>().let { ReportPersonScreen(go, it.id, it.name) } }
        composable<Route.Challenge> { ChallengeScreen(go, it.toRoute<Route.Challenge>().id) }
        composable<Route.NewChallenge> { NewChallengeScreen(go) }
    }
}
