import CadansCore
import UserNotifications

/// Daily reminders that the user switched on.
///
/// iOS cannot check at the moment itself whether a reminder is still useful. So the coming days
/// are planned one by one, and today's is dropped as soon as it is no longer needed.
enum Reminders {
    private static let prefix = "reminder-"
    /// iOS keeps 64 notifications at most: six daily reminders, the weekly one, the news and the rest timer have to fit.
    static let daysAhead = 9

    static func id(_ kind: Reminder) -> String { "\(prefix)\(kind.name)-" }

    static func schedule(_ core: AppCore) async {
        let center = UNUserNotificationCenter.current()
        let old = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(prefix) }
        guard let wanted = try? plan(core, now: Date(ms: core.nowMs)) else { return }
        center.removePendingNotificationRequests(withIdentifiers: old.filter { id in !wanted.contains { $0.identifier == id } })
        guard !wanted.isEmpty, await center.notificationSettings().authorizationStatus == .authorized else { return }
        for request in wanted { try? await center.add(request) }
    }

    static func plan(_ core: AppCore, now: Date) throws -> [UNNotificationRequest] {
        let t = core.texts()
        return try Reminder.entries.flatMap { kind -> [UNNotificationRequest] in
            guard let minute = core.reminders.time(kind: kind)?.intValue else { return [] }
            let dueToday = try core.reminders.due(kind: kind)
            return try (0..<daysAhead).compactMap { ahead in
                guard let day = Calendar.gregorian.date(byAdding: .day, value: ahead, to: now) else { return nil }
                let moment = Date.at(minuteOfDay: minute, on: day)
                let date = Day.from(moment)
                if try !core.reminders.falls(kind: kind, day: date) { return nil }
                if moment <= now || (ahead == 0 && !dueToday) { return nil }
                let content = UNMutableNotificationContent()
                content.title = t.name(value: kind)
                content.body = try core.reminders.message(kind: kind, day: date, texts: t)
                content.sound = .default
                let parts = Calendar.gregorian.dateComponents([.year, .month, .day, .hour, .minute], from: moment)
                return UNNotificationRequest(
                    identifier: id(kind) + "\(ahead)", content: content,
                    trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
                )
            }
        }
    }

    /// Switches one on or off. The phone asks for permission when that is still needed.
    static func set(_ kind: Reminder, _ minute: Int?, _ core: AppCore) async {
        core.reminders.set(kind: kind, minuteOfDay: minute?.boxed)
        if minute != nil { _ = await ask() }
        await schedule(core)
    }

    /// Who joins a challenge gets its reminder, unless they switched that off. The phone still has to allow notifications.
    static func joined(_ core: AppCore) async {
        guard core.reminders.time(kind: .challenge) != nil else { return }
        _ = await ask()
        await schedule(core)
    }

    static func allowed() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus != .denied
    }

    static func ask() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }
}
