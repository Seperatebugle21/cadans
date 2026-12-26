import BackgroundTasks
import CadansCore
import UserNotifications

/// Looks for news now and then, because Cadans has no service of its own that could push it. New health data comes along.
/// iOS decides when: often for somebody who opens the app a lot, and less with a low battery.
/// While the app is open it looks more often.
@MainActor
enum News {
    nonisolated static let task = "app.cadans.news"
    nonisolated static let prefix = "news-"
    nonisolated static let latest = prefix + "latest"
    /// What waits for who runs the app.
    nonisolated static let desk = prefix + "desk"

    /// Only somebody who takes part or runs the app, and wants it, or who connected Apple Health, has work in the background.
    static func schedule(_ app: AppModel) {
        guard app.healthConnected || wanted(app.core) else { return BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: task) }
        let request = BGAppRefreshTaskRequest(identifier: task)
        request.earliestBeginDate = .now.addingTimeInterval(15 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    static func wanted(_ core: AppCore) -> Bool {
        guard let book = core.social, book.signedIn else { return false }
        if book.notifies, (book.state.value as? SocialState)?.me != nil { return true }
        return core.admin.map { $0.allowed && $0.notifies } ?? false
    }

    static func look(_ app: AppModel) async {
        schedule(app)
        guard wanted(app.core) else { return }
        try? await app.core.social?.keepUp()
        await tell(app.core)
    }

    /// As long as the app is open. Nearly always the answer is that nothing changed, which costs a few bytes.
    static func follow(_ core: AppCore) async {
        while !Task.isCancelled {
            try? await Task.sleep(for: .seconds(45))
            if Task.isCancelled { return }
            try? await core.social?.peek()
            await tell(core)
        }
    }

    /// Shows what this phone did not tell yet.
    static func tell(_ core: AppCore) async {
        let center = UNUserNotificationCenter.current()
        if let book = core.social, book.notifies, let request = message(latest, book.freshNews()) { try? await center.add(request) }
        guard let admin = core.admin else { return }
        // As long as nobody looked this gives nothing, so the notification that is there already just stays.
        if let waiting = admin.alert() {
            let t = core.texts()
            if let request = message(desk, [t.title(waiting: waiting)] + t.lines(waiting: waiting)) { try? await center.add(request) }
        }
        if admin.waiting()?.nothing == true { clear(desk) }
    }

    /// Once somebody looked, the notification about it is old.
    static func clear(_ id: String = latest) { UNUserNotificationCenter.current().removeDeliveredNotifications(withIdentifiers: [id]) }

    /// One notification for everything that is new, with the first line as its title.
    static func message(_ id: String, _ lines: [String]) -> UNNotificationRequest? {
        guard let first = lines.first else { return nil }
        let content = UNMutableNotificationContent()
        content.title = first
        content.body = lines.dropFirst().prefix(4).joined(separator: "\n")
        content.sound = .default
        content.threadIdentifier = id
        return UNNotificationRequest(identifier: id, content: content, trigger: nil)
    }
}
