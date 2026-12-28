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
            .task { await start() }
            // Here and not on a screen, because the address of a widget can come before the first screen is there.
            .onOpenURL { url in Task { await AppModel.opened.value.open(url) } }
            .task(id: phase == .active && app != nil) { if phase == .active, let app { await News.follow(app.core) } }
            .task(id: phase == .active && app != nil) { if phase == .active, let app { await app.followHealth() } }
        }
        .onChange(of: phase) { _, now in
            guard let app else { return }
            app.lock.follow(now, app)
            if now == .background {
                app.core.reports.card.wentOut()
                News.schedule(app)
            }
            guard now == .active else { return }
            app.core.reports.card.cameIn()
            TrainingClock.shared.refresh()
            Task { await app.comeBack() }
        }
        .backgroundTask(.appRefresh(News.task)) {
            let app = await AppModel.opened.value
            async let health: Void = app.refreshInBackground()
            await News.look(app)
            await health
        }
    }

    private func start() async {
        guard app == nil else { return }
        let opened = await AppModel.opened.value
        opened.lock.follow(phase, opened)
        if phase == .active { opened.core.reports.card.cameIn() }
        app = opened
        if phase == .active { Task { await opened.comeBack() } }
        if opened.lock.locked { await opened.lock.ask(opened) }
    }
}

/// Looks the same as the launch screen, so opening the data does not flash.
struct Opening: View {
    var body: some View {
        Color("Paper").ignoresSafeArea().overlay { Image("LaunchLogo").accessibilityHidden(true) }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        Stops.start()
        UNUserNotificationCenter.current().delegate = self
        // Siri learns the questions that share a shortcut.
        CoachShortcuts.updateAppShortcutParameters()
        return true
    }

    /// With the app open the workout already shows that the pause is over, and it makes its own sound.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        notification.request.identifier.hasPrefix(TrainingClock.alerts) ? [] : notification.request.identifier.hasPrefix("reminder-") || notification.request.identifier.hasPrefix(News.prefix) ? [.banner, .list, .sound] : [.sound]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler done: @escaping () -> Void) {
        let id = response.notification.request.identifier
        if id.hasPrefix(News.prefix) {
            Task {
                let app = await AppModel.opened.value
                app.wanted = id == News.desk ? [.developer] : [.friends, .news]
            }
        }
        // The reminder on Sunday leads to the page it is about.
        if id.hasPrefix(Reminders.id(.week)) {
            Task {
                let app = await AppModel.opened.value
                app.wanted = [.week(0)]
            }
        }
        done()
    }
}

struct RootView: View {
    @Environment(AppModel.self) private var app
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Group { if app.hasProfile && !app.introducing { MainTabs() } else { OnboardingFlow() } }
            .painted(.home)
            .environment(\.evening, scheme == .dark)
    }
}

extension AppModel {
    /// What happens each time the app opens or returns.
    func comeBack() async {
        await WorkoutRecorder.shared.settle()
        await refreshHealth()
        await syncQuietly()
        await backUpWhenDue()
    }

    /// Being offline is normal, so a failure here is only shown on the account screen.
    func syncQuietly() async {
        // Also without an account, for who lets the app look up products on the internet.
        try? await core.updates.keepUp()
        try? await core.products.keepUp()
        guard let account = core.account, account.signedIn else { return }
        try? await account.sync()
        try? await core.social?.keepUp()
    }
}
