import CadansCore
import SwiftUI
import UserNotifications

@main
struct CadansApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @State private var app: AppModel?
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            Group {
                if let app {
                    RootView().environment(app).environment(\.locale, app.locale).preferredColorScheme(app.colorScheme)
                } else {
                    Opening()
                }
            }
            .tint(Palette.accent)
            .task { await start() }
        }
        .onChange(of: phase) { _, now in
            guard let app else { return }
            app.lock.follow(now, app)
            guard now == .active else { return }
            RestTimer.shared.refresh()
            Task { await app.comeBack() }
        }
    }

    private func start() async {
        guard app == nil else { return }
        let opened = await AppModel.open()
        opened.lock.follow(phase, opened)
        app = opened
        if phase == .active { Task { await opened.comeBack() } }
        if opened.lock.locked { await opened.lock.ask(opened) }
    }
}

/// Looks the same as the launch screen, so opening the data does not flash.
private struct Opening: View {
    var body: some View {
        Palette.paper.ignoresSafeArea().overlay { Image("LaunchLogo").accessibilityHidden(true) }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    /// With the app open the workout screen already shows that the pause is over, so only the sound remains.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        notification.request.identifier.hasPrefix("reminder-") ? [.banner, .sound] : [.sound]
    }
}

struct RootView: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        if app.hasProfile && !app.introducing { MainTabs() } else { OnboardingFlow() }
    }
}

struct MainTabs: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        @Bindable var app = app
        let t = app.t
        TabView(selection: $app.tab) {
            Stack { TodayScreen() }.tabItem { Label(t[.tabToday], systemImage: "calendar") }.tag(AppModel.Tab.today)
            Stack { TrainingScreen() }.tabItem { Label(t[.tabTraining], systemImage: "dumbbell") }.tag(AppModel.Tab.training)
            Stack { FoodDayScreen() }.tabItem { Label(t[.tabFood], systemImage: "fork.knife") }.tag(AppModel.Tab.food)
            Stack { HealthScreen() }.tabItem { Label(t[.tabHealth], systemImage: "heart") }.tag(AppModel.Tab.health)
        }
        .fullScreenCover(isPresented: $app.workoutOpen) { WorkoutScreen() }
        .onOpenURL { app.open($0) }
    }
}

extension AppModel {
    /// What happens each time the app opens or returns.
    func comeBack() async {
        await syncQuietly()
        await backUpWhenDue()
    }

    /// Being offline is normal, so a failure here is only shown on the account screen.
    func syncQuietly() async {
        guard let account = core.account, account.signedIn else { return }
        try? await account.sync()
        try? await core.social?.keepUp()
    }
}
