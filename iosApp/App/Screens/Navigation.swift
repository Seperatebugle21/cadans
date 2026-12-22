import CadansCore
import SwiftUI

/// Every place that a tab can open on top of its first screen.
enum Route: Hashable {
    case settings, profile, permissions, reminders, healthData, account, backup, trash, about, arrange
    case plan, routine(String?), workout(String, justFinished: Bool), exercises, exercise(String), muscles
    case report, recipes, shopping, recipe(String?), targets, nutrients(Day)
    case recovery, sleep, metric(Metric), activities, links, checkIn(Day), coach, milestones
    case friends, addFriend, socialSettings, challenge(String), newChallenge, feedback
}

/// The path of one tab, so that a screen can also open the next one from code.
@MainActor
@Observable
final class Router {
    var path: [Route] = []
    func open(_ route: Route) { path.append(route) }
    func replace(_ route: Route) { path = path.dropLast() + [route] }
    func back() { if !path.isEmpty { path.removeLast() } }
}

struct Stack<Root: View>: View {
    @State private var router = Router()
    @ViewBuilder let root: Root

    var body: some View {
        NavigationStack(path: $router.path) {
            root.navigationDestination(for: Route.self) { Destination(route: $0) }
        }
        .environment(router)
    }
}

struct Destination: View {
    let route: Route

    var body: some View {
        switch route {
        case .settings: SettingsScreen()
        case .profile: ProfileScreen()
        case .permissions: PermissionsScreen()
        case .reminders: RemindersScreen()
        case .healthData: HealthDataScreen()
        case .account: AccountScreen()
        case .backup: BackupScreen()
        case .trash: TrashScreen()
        case .about: AboutScreen()
        case .arrange: ArrangeScreen()
        case .plan: PlanScreen()
        case let .routine(id): RoutineEditor(id: id)
        case let .workout(id, justFinished): WorkoutDetail(id: id, justFinished: justFinished)
        case .exercises: ExerciseLibrary()
        case let .exercise(id): ExerciseScreen(id: id)
        case .muscles: MusclesScreen()
        case .report: ReportScreen()
        case .recipes: RecipesScreen()
        case .shopping: ShoppingScreen()
        case let .recipe(id): RecipeEditor(id: id)
        case .targets: TargetsScreen()
        case let .nutrients(day): NutrientsScreen(day: day)
        case .friends: FriendsScreen()
        case .addFriend: AddFriendScreen()
        case .socialSettings: SocialSettingsScreen()
        case let .challenge(id): ChallengeScreen(id: id)
        case .newChallenge: NewChallengeScreen()
        case .feedback: FeedbackScreen()
        case .recovery: RecoveryScreen()
        case .sleep: SleepScreen()
        case let .metric(metric): MetricScreen(metric: metric)
        case .activities: ActivitiesScreen()
        case .links: LinksScreen()
        case let .checkIn(day): CheckInScreen(day: day)
        case .coach: CoachScreen()
        case .milestones: MilestonesScreen()
        }
    }
}
