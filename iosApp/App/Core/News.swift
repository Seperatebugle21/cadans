import BackgroundTasks
import CadansCore
import UserNotifications

/// Looks for news from friends now and then, because Cadans has no service of its own that could push it.
/// iOS decides when: often for somebody who opens the app a lot, and less with a low battery.
@MainActor
enum News {
    nonisolated static let task = "app.cadans.news"
    nonisolated static let prefix = "news-"
    nonisolated private static let latest = prefix + "latest"

    /// Only somebody who takes part and wants it has work in the background.
    static func schedule(_ core: AppCore) {
        guard let book = core.social, book.signedIn, book.notifies, (book.state.value as? SocialState)?.me != nil else { return BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: task) }
        let request = BGAppRefreshTaskRequest(identifier: task)
        request.earliestBeginDate = .now.addingTimeInterval(3600)
        try? BGTaskScheduler.shared.submit(request)
    }

    static func look(_ core: AppCore) async {
        schedule(core)
        guard let book = core.social else { return }
        try? await book.keepUp()
        guard book.notifies, let request = message(core, book.freshNews()) else { return }
        try? await UNUserNotificationCenter.current().add(request)
    }

    /// Once somebody read the news, the notification about it is old.
    static func clear() { UNUserNotificationCenter.current().removeDeliveredNotifications(withIdentifiers: [latest]) }

    /// One notification for everything that is new, the newest first.
    static func message(_ core: AppCore, _ news: [Notice]) -> UNNotificationRequest? {
        let t = core.texts()
        var lines: [String] = []
        for notice in news.sorted(by: { $0.id > $1.id }) {
            let line = t.text(notice: notice)
            if !lines.contains(line) { lines.append(line) }
        }
        guard let first = lines.first else { return nil }
        let content = UNMutableNotificationContent()
        content.title = first
        content.body = lines.dropFirst().prefix(4).joined(separator: "\n")
        content.sound = .default
        content.threadIdentifier = "news"
        return UNNotificationRequest(identifier: latest, content: content, trigger: nil)
    }
}
