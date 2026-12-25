import ActivityKit
import CadansCore
import SwiftUI
import UserNotifications

/// The clock of the training that runs: pauses, and sets in seconds that start by themselves. It keeps counting on the lock
/// screen, and notifications make the sounds while the app is in the background.
@MainActor
@Observable
final class TrainingClock {
    static let shared = TrainingClock()

    /// The clock went on by itself, and this is what the training looks like now.
    struct Turn {
        let number: Int
        let step: ClockStep
    }

    private(set) var clock: WorkoutClock?
    private(set) var turn: Turn?

    @ObservationIgnored private weak var app: AppModel?
    @ObservationIgnored private var going: Task<Void, Never>?
    /// The exercise on the screen. What somebody looks at is what starts after a pause.
    @ObservationIgnored private var viewing: String?
    @ObservationIgnored private var ticked: Int32 = 0
    static let alerts = "rest-over"
    private static let planned = 12

    private var now: Int64 { Date.now.ms }

    /// Called once when the app starts. Picks up a training that was still running when the app was closed.
    func attach(_ app: AppModel) {
        self.app = app
        RestCommands.skip = { TrainingClock.shared.stop() }
        RestCommands.more = { TrainingClock.shared.longer(30) }
        clock = app.core.training.activeWorkout() == nil ? nil : app.core.training.clock
        plan()
        refresh()
    }

    func set(_ new: WorkoutClock?) {
        guard new != clock else { return }
        clock = new
        ticked = 0
        app?.core.training.clock = new
        plan()
        refresh()
    }

    /// Follows the exercise on the screen, and changes that somebody makes during a pause.
    func aim(_ workout: Workout, viewing: String?) {
        self.viewing = viewing
        guard let app, let clock else { return }
        set(app.core.training.clocks.aimed(workout: workout, clock: clock, viewing: viewing))
    }

    func begin(_ workout: Workout, _ entry: WorkoutExercise) { set(app?.core.training.clocks.begin(workout: workout, entryId: entry.id, nowMs: now)) }

    func longer(_ seconds: Int) { set(clock?.longer(by: Int32(seconds))) }

    /// Skips the pause, or ends a set with the seconds that were held.
    func stop() {
        guard let app, let clock else { return }
        guard let workout = app.core.training.activeWorkout() else { return set(nil) }
        go(workout, app.core.training.clocks.stop(workout: workout, clock: clock, nowMs: now))
    }

    private func go(_ workout: Workout, _ step: ClockStep) {
        guard let app else { return }
        if step.workout != workout { app.core.training.saveWorkout(workout: step.workout) }
        set(step.clock.map { viewing == nil ? $0 : app.core.training.clocks.aimed(workout: step.workout, clock: $0, viewing: step.page ?? viewing) })
        turn = Turn(number: (turn?.number ?? 0) + 1, step: step)
    }

    /// Makes the sounds of the last seconds, and goes on when the time is over. Returns how long it can sleep, or nil when it has gone on.
    private func tick() -> Duration? {
        guard let app, let clock, let ends = clock.endsMs?.int64Value else { return nil }
        let now = now
        let left = clock.shown(nowMs: now)
        if now >= ends {
            guard let workout = app.core.training.activeWorkout() else {
                set(nil)
                return nil
            }
            // In the background the notification makes the sound. Whoever comes back later does not have to hear it again.
            if UIApplication.shared.applicationState != .background, now - ends < 2000 {
                Sounds.shared.play(clock.running == .hold ? .done : .go)
                UINotificationFeedbackGenerator().notificationOccurred(.success)
            }
            go(workout, app.core.training.clocks.caughtUp(workout: workout, clock: clock, nowMs: now))
            return nil
        }
        if left != ticked {
            ticked = left
            if (1...3).contains(left), clock.running == .ready || clock.leadsOn { Sounds.shared.play(.tick) }
        }
        return .milliseconds((ends - now) % 1000 + 1)
    }

    /// Keeps it going, and makes sure that somebody also hears it when the app is not on the screen.
    func plan() {
        going?.cancel()
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: (0..<Self.planned).map { "\(Self.alerts)-\($0)" })
        guard let app, let clock, let workout = app.core.training.activeWorkout() else { return }
        // A phone that is locked lets the app sleep. So everything that starts by itself is planned already.
        for (index, moment) in app.core.training.clocks.ahead(workout: workout, clock: clock, limit: Int32(Self.planned)).enumerated() {
            let content = UNMutableNotificationContent()
            content.title = app.t.title(moment: moment)
            content.body = app.t.about(moment: moment)
            content.sound = Sounds.shared.alert
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: max(0.5, Date(ms: moment.atMs).timeIntervalSinceNow), repeats: false)
            center.add(UNNotificationRequest(identifier: "\(Self.alerts)-\(index)", content: content, trigger: trigger))
        }
        going = Task { [weak self] in
            while !Task.isCancelled, let wait = self?.tick() { try? await Task.sleep(for: wait) }
        }
    }

    // MARK: Lock screen and Dynamic Island

    /// Makes the live activity match the workout: starts, updates or ends it.
    func refresh() {
        guard let app else { return }
        guard let workout = app.core.training.activeWorkout() else {
            let ended = Activity<WorkoutAttributes>.activities
            if clock != nil { set(nil) }
            Task { for activity in ended { await activity.end(nil, dismissalPolicy: .immediate) } }
            return
        }
        let t = app.t
        let sets = workout.exercises.flatMap(\.sets)
        let done = sets.filter(\.done).count
        let ends = clock?.endsMs.map { Date(ms: $0.int64Value) }
        let resting = clock?.running == .rest
        let state = WorkoutAttributes.ContentState(
            done: done, all: sets.count, progress: t.with(key: .loggedSetsOf, first: done, second: sets.count),
            restStarts: clock.map { Date(ms: $0.startedMs) }, restEnds: ends, next: resting ? clock.flatMap { t.next(clock: $0) } : nil,
            held: resting ? nil : clock?.next,
            follows: resting && clock?.entryId != nil ? clock?.next : nil,
            followsUntil: resting ? ends.flatMap { end in clock?.seconds.map { end.addingTimeInterval($0.doubleValue) } } : nil
        )
        let content = ActivityContent(state: state, staleDate: ends)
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
