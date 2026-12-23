import ActivityKit
import CadansCore
import SwiftUI
import UserNotifications

/// The pause between sets. It keeps counting on the lock screen and rings when the app is in the background.
@MainActor
@Observable
final class RestTimer {
    static let shared = RestTimer()

    struct Rest: Equatable {
        var started: Date
        var ends: Date
        var next: String?
    }

    private(set) var rest: Rest?

    @ObservationIgnored private weak var app: AppModel?
    @ObservationIgnored private var finishing: Task<Void, Never>?
    static let alertId = "rest-over"

    /// Called once when the app starts. Picks up a workout that was still running when the app was closed.
    func attach(_ app: AppModel) {
        self.app = app
        RestCommands.skip = { RestTimer.shared.stop() }
        RestCommands.more = { RestTimer.shared.extend(30) }
        if let state = Activity<WorkoutAttributes>.activities.first?.content.state, let ends = state.restEnds, ends > .now {
            set(Rest(started: state.restStarts ?? .now, ends: ends, next: state.next))
        }
        refresh()
    }

    func start(seconds: Int, next: String?) {
        set(seconds > 0 ? Rest(started: .now, ends: .now.addingTimeInterval(Double(seconds)), next: next) : nil)
    }

    func extend(_ seconds: Int) {
        guard var changed = rest else { return }
        changed.ends += Double(seconds)
        set(changed)
    }

    func stop() { set(nil) }

    private func set(_ new: Rest?) {
        rest = new
        plan()
        refresh()
    }

    /// Makes sure that somebody hears that the pause is over, also when the app is not on the screen.
    func plan() {
        finishing?.cancel()
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [Self.alertId])
        if let rest, let t = app?.t {
            let content = UNMutableNotificationContent()
            content.title = t[.restOver]
            content.body = rest.next.map { t.with(key: .restNext, first: $0) } ?? ""
            content.sound = Sounds.shared.alert
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: max(1, rest.ends.timeIntervalSinceNow), repeats: false)
            center.add(UNNotificationRequest(identifier: Self.alertId, content: content, trigger: trigger))
            finishing = Task { [weak self] in
                try? await Task.sleep(for: .seconds(max(0, rest.ends.timeIntervalSinceNow)))
                guard !Task.isCancelled else { return }
                self?.rest = nil
                self?.refresh()
                // In the background the notification makes the sound. Whoever comes back later does not have to hear it again.
                guard UIApplication.shared.applicationState != .background, rest.ends.timeIntervalSinceNow > -2 else { return }
                Sounds.shared.play(.go)
                UINotificationFeedbackGenerator().notificationOccurred(.success)
            }
        }
    }

    // MARK: Lock screen and Dynamic Island

    /// Makes the live activity match the workout: starts, updates or ends it.
    func refresh() {
        guard let app else { return }
        guard let workout = app.core.training.activeWorkout() else {
            let ended = Activity<WorkoutAttributes>.activities
            if rest != nil { set(nil) }
            Task { for activity in ended { await activity.end(nil, dismissalPolicy: .immediate) } }
            return
        }
        let t = app.t
        let sets = workout.exercises.flatMap(\.sets)
        let done = sets.filter(\.done).count
        let state = WorkoutAttributes.ContentState(
            done: done, all: sets.count, progress: t.with(key: .loggedSetsOf, first: done, second: sets.count),
            restStarts: rest?.started, restEnds: rest?.ends, next: rest?.next
        )
        let content = ActivityContent(state: state, staleDate: rest?.ends)
        if let running = Activity<WorkoutAttributes>.activities.first {
            if running.content.state != state { Task { await running.update(content) } }
        } else if ActivityAuthorizationInfo().areActivitiesEnabled {
            let attributes = WorkoutAttributes(
                name: workout.name, started: Date(ms: workout.startedAtMs), restLabel: t[.rest],
                skipLabel: t[.skipRest], moreLabel: t[.addThirtySeconds], restOverLabel: t[.restOver]
            )
            // Refused in the background or when the user switched live activities off. The workout itself goes on.
            _ = try? Activity.request(attributes: attributes, content: content)
        }
    }
}
