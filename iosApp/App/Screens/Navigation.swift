import CadansCore
import SwiftUI

/// Every place that a tab can open on top of its first screen.
enum Route: Hashable {
    case settings, profile, permissions, reminders, healthData, account, backup, trash, about, updates, arrange
    case plan, programme, proposal(PlanWish), routine(String?), workout(String, justFinished: Bool), exercises, exercise(String), day(Day), session(SessionKind)
    case log(day: Day?), fillIn(LogDraft, adding: Bool), progress, record(String), girths, muscles(MuscleView)
    case report, week(Int), recipes, shopping, recipe(String?), recipeLink, targets, nutrients(Day), product(String), avoid
    case recovery, sleep, night(Day), metric(Metric), activities, activity(String), links, checkIn(Day), milestones
    case friends, addFriend(String?), sendRoutine(String), sentRoutine(Int64), socialSettings, news, feedback
    case developer, adminReports, adminFeedback, adminProducts, adminPeople, adminPerson(String), adminLetIn, adminServer
    case group(String), groupPeople(String), newGroup
    case post(String), posts(challenge: String), newPost(group: String?, challenge: String?, card: PostCard? = nil)
    case challenge(String), newChallenge(group: String?), challengeForm(ChallengePreset?, group: String?), challengeRead(ReadChallenge, group: String?)

    var hue: Hue {
        switch self {
        case .settings, .profile, .permissions, .reminders, .healthData, .account, .backup, .trash, .about, .updates, .arrange, .feedback, .developer, .adminReports, .adminFeedback, .adminProducts, .adminPeople, .adminPerson, .adminLetIn, .adminServer: .home
        case .plan, .programme, .proposal, .routine, .workout, .exercises, .exercise, .day, .log, .fillIn, .progress, .record: .training
        case .recipes, .shopping, .recipe, .recipeLink, .targets, .nutrients, .product, .avoid: .food
        case .recovery, .metric, .links, .report, .week: .health
        case .muscles, .girths, .checkIn: .blush
        case let .session(kind): kind.place.hue
        case .sleep, .night, .milestones: .sky
        case .activities, .activity, .friends, .addFriend, .sendRoutine, .sentRoutine, .socialSettings, .news, .group, .groupPeople, .newGroup, .post, .posts, .newPost, .challenge, .newChallenge, .challengeForm, .challengeRead: .friends
        }
    }
}

extension Place {
    var hue: Hue {
        switch self {
        case .training: .training
        case .food: .food
        case .health: .health
        case .friends: .friends
        case .sky: .sky
        case .blush: .blush
        case .night: .night
        default: .home
        }
    }
}

extension AppModel.Tab {
    var hue: Hue {
        switch self {
        case .today: .home
        case .training: .training
        case .coach: .night
        case .food: .food
        case .health: .health
        }
    }

    fileprivate var symbol: String {
        switch self {
        case .today: "calendar"
        case .training: "dumbbell.fill"
        case .coach: "bubble.left.fill"
        case .food: "fork.knife"
        case .health: "heart.fill"
        }
    }

    fileprivate func name(_ t: Texts) -> String {
        switch self {
        case .today: t[.tabToday]
        case .training: t[.tabTraining]
        case .coach: t[.tabCoach]
        case .food: t[.tabFood]
        case .health: t[.tabHealth]
        }
    }
}

/// The path of one tab, so that a screen can also open the next one from code.
@MainActor
@Observable
final class Router {
    var path: [Route] = []
    func open(_ route: Route) { path.append(route) }
    /// Takes the place of the screen on top, or of several.
    func replace(_ route: Route, last: Int = 1) { path = path.dropLast(last) + [route] }
    func back() { if !path.isEmpty { path.removeLast() } }
}

/// The parts of the app: where each of them is, and the colour that carries somebody from one to another.
@MainActor
@Observable
final class AppParts {
    let curtain = Curtain()
    @ObservationIgnored private let routers = Dictionary(uniqueKeysWithValues: AppModel.Tab.allCases.map { ($0, Router()) })
    @ObservationIgnored private let arrivals = Dictionary(uniqueKeysWithValues: AppModel.Tab.allCases.map { ($0, Arrival()) })

    func router(_ tab: AppModel.Tab) -> Router { routers[tab]! }
    func arrival(_ tab: AppModel.Tab) -> Arrival { arrivals[tab]! }

    /// Opens a part from the place that was touched. Choosing the part that is open already leads back to its first screen.
    func show(_ tab: AppModel.Tab, from: CGRect, corner: CGFloat? = nil, evening: Bool, _ app: AppModel) {
        guard tab != app.tab else { return router(tab).path = [] }
        curtain.draw(from: from, corner: corner, tab.hue.ground(evening: evening).field) {
            self.arrival(tab).again()
            app.tab = tab
        }
    }
}

struct MainTabs: View {
    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var parts = AppParts()

    var body: some View {
        @Bindable var app = app
        GeometryReader { room in
            let wide = room.size.width >= 720
            let shown = wide || parts.router(app.tab).path.isEmpty
            ZStack {
                TabView(selection: $app.tab) {
                    ForEach(AppModel.Tab.allCases, id: \.self) { tab in
                        Stack(router: parts.router(tab), arrival: parts.arrival(tab), place: tab.rawValue, hue: tab.hue, barRoom: wide ? 40 : 104) { first(tab) }.tag(tab)
                    }
                }
                .padding(.leading, wide ? 96 : 0)
                CurtainView(curtain: parts.curtain)
                PartsBar(parts: parts, upright: wide)
                    .offset(y: shown ? 0 : 180)
                    .animation(still ? nil : .settle, value: shown)
                    .accessibilityHidden(!shown)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: wide ? .leading : .bottom)
                    .ignoresSafeArea(.keyboard)
            }
        }
        .background(app.tab.hue.ground(evening: evening).field.ignoresSafeArea())
        .environment(parts)
        .fullScreenCover(isPresented: $app.workoutOpen) { WorkoutScreen().forgiving("workout") }
        .sheet(isPresented: $app.scanning) {
            ScannerSheet { code in
                app.scanning = false
                // The page can only open once the camera has gone.
                Task {
                    try? await Task.sleep(for: .milliseconds(450))
                    parts.router(.coach).open(.product(code))
                }
            }
            .environment(\.ground, AppModel.Tab.coach.hue.ground(evening: evening))
        }
        .modifier(MailCodeQuestion())
        .modifier(FirstWords())
        .onChange(of: app.wanted, initial: true) {
            guard !app.wanted.isEmpty else { return }
            let wanted = app.wanted
            app.wanted = []
            app.tab = .today
            parts.router(.today).path = wanted
        }
    }

    @ViewBuilder
    private func first(_ tab: AppModel.Tab) -> some View {
        switch tab {
        case .today: TodayScreen()
        case .training: TrainingScreen()
        case .coach: CoachScreen()
        case .food: FoodDayScreen()
        case .health: HealthScreen()
        }
    }
}

/// Asks who made an account when only the recovery code opened the data. After an answer it does not come back.
private struct MailCodeQuestion: ViewModifier {
    @Environment(AppModel.self) private var app
    @State private var shown = false

    func body(content: Content) -> some View {
        let t = app.t
        content
            .task(id: app.lock.locked) {
                guard !app.lock.locked, let account = app.core.account, let asks = try? await account.asksAboutMail() else { return }
                shown = asks.boolValue
            }
            .alert(t[.codeByMailAsk], isPresented: $shown) {
                Button(t[.codeByMailYes]) { choose(true) }
                Button(t[.codeByMailNo], role: .cancel) { choose(false) }
            } message: { Text(t[.codeByMailAskBody]) }
    }

    /// Without a connection nothing is chosen, and the question comes again another time.
    private func choose(_ byMail: Bool) { Task { try? await app.core.account?.setCodeByMail(on: byMail) } }
}

/// A dark bar that floats over every colour. A bright pill slides to the part that is open.
private struct PartsBar: View {
    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    @Environment(\.accessibilityReduceMotion) private var still
    /// Ahead of the app itself: the pill moves at once, the screen follows when the colour has covered it.
    @State private var chosen: AppModel.Tab?
    @State private var spots = AppModel.Tab.allCases.map { _ in Spot() }
    let parts: AppParts
    /// On a wide window it stands at the side.
    let upright: Bool

    var body: some View {
        let t = app.t
        let now = chosen ?? app.tab
        let ground = now.hue.ground(evening: evening)
        let tabs = AppModel.Tab.allCases
        // On a dark screen the bar is lighter, or nobody would see where it ends.
        let bright = evening || now == .coach
        Shares(active: tabs.firstIndex(of: now) ?? 0, upright: upright) {
            Capsule().fill(now == .today ? .white : bright ? ground.pop : ground.field).accessibilityHidden(true)
            ForEach(Array(tabs.enumerated()), id: \.element) { index, tab in
                let on = tab == now
                let name = tab.name(t)
                Button {
                    Feel.tick()
                    withAnimation(slide) { chosen = tab }
                    let middle = CGPoint(x: spots[index].frame.midX, y: spots[index].frame.midY)
                    parts.show(tab, from: CGRect(x: middle.x - 12, y: middle.y - 12, width: 24, height: 24), evening: evening, app)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: tab.symbol).font(.system(size: 20, weight: .bold)).frame(width: 28)
                        if on && !upright { Text(name).look(.label).lineLimit(1).minimumScaleFactor(0.6).transition(.opacity) }
                    }
                    .padding(.horizontal, 6)
                    .foregroundStyle(on && (now == .today || bright || !ground.dark) ? Ground.night : .white)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .remembers(spots[index])
                .accessibilityLabel(name)
                .accessibilityIdentifier("tab-\(tab.rawValue)")
                .accessibilityAddTraits(on ? .isSelected : [])
                .accessibilityShowsLargeContentViewer { Label(name, systemImage: tab.symbol) }
            }
        }
        .padding(6)
        .frame(width: upright ? 68 : nil, height: upright ? 340 : 68)
        .frame(maxWidth: upright ? 68 : 460)
        .background(bright ? Color(hex: 0x3A2A24) : Ground.night, in: RoundedRectangle(cornerRadius: 34, style: .continuous))
        .dynamicTypeSize(...DynamicTypeSize.large)
        .padding(.horizontal, upright ? 14 : 10)
        .padding(.bottom, upright ? 0 : 6)
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isTabBar)
        .onChange(of: app.tab) { withAnimation(slide) { chosen = nil } }
    }

    private var slide: Animation? { still ? nil : .spring(response: 0.33, dampingFraction: 0.68) }
}

/// Places the parts of the bar. The open one gets more room, and the first view, the pill, lies under it.
private struct Shares: Layout {
    let active: Int
    let upright: Bool

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize { proposal.replacingUnspecifiedDimensions() }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let weights = (0..<subviews.count - 1).map { index -> CGFloat in !upright && index == active ? 2.6 : 1 }
        let whole = weights.reduce(0, +)
        var start: CGFloat = 0
        for (index, weight) in weights.enumerated() {
            let (from, long) = (start / whole, weight / whole)
            let frame = upright
                ? CGRect(x: bounds.minX, y: bounds.minY + bounds.height * from, width: bounds.width, height: bounds.height * long)
                : CGRect(x: bounds.minX + bounds.width * from, y: bounds.minY, width: bounds.width * long, height: bounds.height)
            subviews[index + 1].place(at: frame.origin, proposal: ProposedViewSize(frame.size))
            if index == active { subviews[0].place(at: frame.origin, proposal: ProposedViewSize(frame.size)) }
            start += weight
        }
    }
}

struct Stack<Root: View>: View {
    @Environment(\.evening) private var evening
    @Bindable var router: Router
    let arrival: Arrival
    let place: String
    let hue: Hue
    let barRoom: CGFloat
    @ViewBuilder let root: Root

    var body: some View {
        NavigationStack(path: $router.path) {
            root
                .forgiving(place)
                .environment(\.rootArrival, arrival)
                .environment(\.barRoom, barRoom)
                .toolbar(.hidden, for: .tabBar)
                .painted(hue)
                .navigationDestination(for: Route.self) { Destination(route: $0) }
        }
        .tint((router.path.last?.hue ?? hue).ground(evening: evening).ink)
        .environment(router)
    }
}

struct Destination: View {
    @Environment(AppModel.self) private var app
    let route: Route

    var body: some View {
        screen
            .forgiving(route.place)
            .environment(\.rootArrival, nil)
            .environment(\.barRoom, 40)
            .toolbar(.hidden, for: .tabBar)
            .painted(route.hue)
    }

    @ViewBuilder
    private var screen: some View {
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
        case .updates: UpdatesScreen()
        case .arrange: ArrangeScreen()
        case .plan: PlanScreen()
        case .proposal(let wish): ProposalScreen(wish: wish)
        case .programme: ProgrammeScreen()
        case let .routine(id): if app.core.training.goals.leads(routineId: id) { ProgrammeScreen() } else { RoutineEditor(id: id) }
        case let .workout(id, justFinished): WorkoutDetail(id: id, justFinished: justFinished)
        case .exercises: ExerciseLibrary()
        case let .exercise(id): ExerciseScreen(id: id)
        case let .log(day): LogScreen(start: day)
        case let .fillIn(draft, adding): FillInScreen(draft: draft, adding: adding)
        case .progress: ProgressScreen()
        case let .record(id): RecordScreen(id: id)
        case .girths: GirthsScreen()
        case let .muscles(view): MusclesScreen(start: view)
        case let .session(kind): SessionScreen(kind: kind)
        case .report: ReportScreen()
        case let .week(back): WeekScreen(back: back)
        case .recipes: RecipesScreen()
        case .shopping: ShoppingScreen()
        case let .recipe(id): RecipeEditor(id: id)
        case .recipeLink: RecipeEditor(id: nil, fromLink: true)
        case .targets: TargetsScreen()
        case let .product(code): ProductScreen(code: code)
        case .avoid: AvoidScreen()
        case let .nutrients(day): NutrientsScreen(day: day)
        case .friends: FriendsScreen()
        case let .addFriend(code): AddFriendScreen(given: code)
        case let .sendRoutine(id): SendRoutineScreen(id: id)
        case let .sentRoutine(id): SentRoutineScreen(id: id)
        case .socialSettings: SocialSettingsScreen()
        case let .challenge(id): ChallengeScreen(id: id)
        case let .newChallenge(group): NewChallengeScreen(group: group)
        case let .challengeForm(preset, group): ChallengeForm(preset: preset, group: group)
        case let .challengeRead(read, group): ChallengeForm(preset: nil, group: group, read: read)
        case .news: NewsScreen()
        case let .group(id): GroupScreen(id: id)
        case let .groupPeople(id): GroupPeopleScreen(id: id)
        case .newGroup: NewGroupScreen()
        case let .post(id): PostScreen(id: id)
        case let .posts(challenge): PostsScreen(challenge: challenge)
        case let .newPost(group, challenge, card): NewPostScreen(group: group, challenge: challenge, card: card)
        case .feedback: FeedbackScreen()
        case .developer: DeveloperScreen()
        case .adminReports: AdminReportsScreen()
        case .adminFeedback: AdminFeedbackScreen()
        case .adminProducts: AdminProductsScreen()
        case .adminPeople: AdminPeopleScreen()
        case let .adminPerson(id): AdminPersonScreen(id: id)
        case .adminLetIn: AdminLetInScreen()
        case .adminServer: AdminServerScreen()
        case .recovery: RecoveryScreen()
        case .sleep: SleepScreen()
        case let .night(day): NightScreen(day: day)
        case let .day(day): DayScreen(day: day)
        case let .metric(metric): MetricScreen(metric: metric)
        case .activities: ActivitiesScreen()
        case let .activity(id): ActivityScreen(id: id)
        case .links: LinksScreen()
        case let .checkIn(day): CheckInScreen(day: day)
        case .milestones: MilestonesScreen()
        }
    }
}
