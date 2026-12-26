import CadansCore
import HealthKit
import os

/// Makes a training here one in Apple Health too, so that it shows in Fitness with its time and its energy.
///
/// From iOS 26 an iPhone runs such a workout itself: it starts together with the training and collects the heart rate from
/// earphones or a strap. An older iPhone cannot do that, so there the workout is written when the training is over.
/// Without a heart rate nothing measures the energy of lifting weights. Then the estimate of the app goes in.
@MainActor
@Observable
final class WorkoutRecorder {
    static let shared = WorkoutRecorder()

    enum Outcome { case kept, refused, waiting }

    struct Live: Equatable {
        var heartRate: Int
        var kcal: Double
    }

    /// What became of the trainings that ended since the app started.
    private(set) var outcomes: [String: Outcome] = [:]
    /// Only while something measures the heart rate.
    private(set) var live: Live?

    @ObservationIgnored private weak var app: AppModel?
    /// A `LiveWorkout`. Older versions of iOS do not know that kind.
    @ObservationIgnored private var run: AnyObject?
    @ObservationIgnored private var starting = false
    @ObservationIgnored private let store = HKHealthStore()
    /// What is being written right now.
    @ObservationIgnored private var busy: Set<String> = []
    private static let log = Logger(subsystem: "app.cadans", category: "health")

    /// Marks what this app wrote, with the id of the training.
    nonisolated static let mark = "CadansWorkout"
    private static let running = "runningInHealth"
    /// The trainings of which Apple Health did not say yet that it has them.
    private static let waiting = "waitingForHealth"
    /// Somebody who forgot to stop did not train all evening. The estimate of the energy has the same limit.
    private static let longest: TimeInterval = 3 * 3600
    private static let shortest: TimeInterval = 60

    #if DEBUG
    /// Off is how it goes on an older iPhone. For a test that does not depend on what a virtual iPhone makes up.
    private static let runsAlong = !ProcessInfo.processInfo.arguments.contains("-writesAfter")
    #else
    private static let runsAlong = true
    #endif

    private static var configuration: HKWorkoutConfiguration {
        let configuration = HKWorkoutConfiguration()
        configuration.activityType = .traditionalStrengthTraining
        configuration.locationType = .indoor
        return configuration
    }

    /// Called once when the app starts. Goes on with a workout that was running when the app was closed.
    func attach(_ app: AppModel) {
        self.app = app
        if UserDefaults.standard.string(forKey: Self.running) != nil { Task { await start() } }
    }

    /// Called when a training starts or is opened again. Does nothing when the workout runs already.
    func start() async {
        guard let app, app.keepsWorkouts, HealthReader.available, run == nil, !starting else { return }
        starting = true
        defer { starting = false }
        guard let workout = app.core.training.activeWorkout() else {
            UserDefaults.standard.removeObject(forKey: Self.running)
            if #available(iOS 26.0, *), let left = await left() { left.drop() }
            return
        }
        // The system asks somebody only once.
        try? await HealthReader().ask()
        guard may(HKWorkoutType.workoutType()), app.core.training.activeWorkout()?.id == workout.id else { return }
        guard #available(iOS 26.0, *), Self.runsAlong else { return }
        if let left = await left() {
            // One of an earlier training would bring its time along.
            if UserDefaults.standard.string(forKey: Self.running) == workout.id { run = left } else { left.drop() }
        }
        if run == nil {
            do {
                let new = try await LiveWorkout.start(store, Self.configuration, at: Date(ms: workout.startedAtMs), metadata: Self.metadata(workout), onChange: changed)
                // Somebody can be done with the training before Apple Health is ready to start.
                guard app.core.training.activeWorkout()?.id == workout.id else { return new.drop() }
                run = new
                Self.log.notice("A workout runs along")
            } catch {
                Self.log.error("No workout runs along: \(String(describing: error), privacy: .public)")
            }
        }
        if run != nil { UserDefaults.standard.set(workout.id, forKey: Self.running) }
    }

    /// A workout of this app that still runs, for example after a crash.
    @available(iOS 26.0, *)
    private func left() async -> LiveWorkout? {
        guard let session = try? await store.recoverActiveWorkoutSession() else { return nil }
        return LiveWorkout(session, store, onChange: changed)
    }

    @available(iOS 26.0, *)
    private var changed: @Sendable (Double?, Double?) -> Void {
        { heart, kcal in
            Task { @MainActor in
                guard WorkoutRecorder.shared.run != nil else { return }
                WorkoutRecorder.shared.live = heart.map { Live(heartRate: Int($0.rounded()), kcal: kcal ?? 0) }
            }
        }
    }

    func finish(_ workout: Workout) async {
        let running = stopped()
        guard let app, app.keepsWorkouts, HealthReader.available, let (from, to) = Self.times(workout) else { return drop(running) }
        guard may(HKWorkoutType.workoutType()) else {
            if store.authorizationStatus(for: HKWorkoutType.workoutType()) == .sharingDenied { outcomes[workout.id] = .refused }
            return drop(running)
        }
        // Written down first, so that a training does not get lost when the app stops halfway.
        wait(workout.id)
        busy.insert(workout.id)
        defer { busy.remove(workout.id) }
        var known: Measured?
        var unsure = false
        if #available(iOS 26.0, *), let running = running as? LiveWorkout {
            do {
                let (measured, kept) = try await running.finish(at: to) { missing(workout, $0, from, to) }
                known = measured
                Self.log.notice("The running workout finished, kept: \(kept, privacy: .public)")
                if kept { return done(workout, measured) }
            } catch {
                Self.log.error("The running workout did not finish: \(String(describing: error), privacy: .public)")
                running.drop()
                unsure = error is NoAnswer
            }
        }
        await settle(workout, known, from, to, unsure: unsure)
    }

    /// Called every time the app comes back. Whatever did not get into Apple Health gets there now.
    func settle() async {
        guard let app, HealthReader.available else { return }
        for id in Self.waitingIds where !busy.contains(id) {
            guard app.keepsWorkouts, may(HKWorkoutType.workoutType()), let workout = try? app.core.training.workout(id: id), let (from, to) = Self.times(workout) else {
                forget(id)
                continue
            }
            busy.insert(id)
            await settle(workout, nil, from, to)
            busy.remove(id)
        }
    }

    /// Apple Health does not always say whether it kept a workout, certainly not on a locked phone. Writing it again would
    /// then count everything twice. So this looks first, and only writes what is not there.
    private func settle(_ workout: Workout, _ known: Measured?, _ from: Date, _ to: Date, unsure: Bool = false) async {
        var unsure = unsure
        do {
            if try await stands(workout.id) { return done(workout, known, unsure: unsure) }
            do {
                await clean(workout.id)
                let written = try await write(from: from, to: to, metadata: Self.metadata(workout), energy: missing(workout, known, from, to))
                Self.log.notice("Written after the training, kept: \(written != nil, privacy: .public)")
                if let written { return done(workout, known?.heartRate == nil ? written : known, unsure: unsure) }
            } catch {
                Self.log.error("The builder did not keep it: \(String(describing: error), privacy: .public)")
                unsure = unsure || error is NoAnswer
            }
            if try await stands(workout.id) { return done(workout, known, unsure: unsure) }
            await clean(workout.id)
            try await save(from: from, to: to, metadata: Self.metadata(workout), energy: missing(workout, known, from, to))
            Self.log.notice("Saved without the builder")
            return done(workout, known, unsure: unsure)
        } catch {
            Self.log.error("The workout is not in Apple Health: \(String(describing: error), privacy: .public)")
        }
        outcomes[workout.id] = .waiting
    }

    /// Throws when nobody can look, such as on a locked phone. An answer that came too late can have made a second one.
    private func stands(_ id: String) async throws -> Bool {
        let store = store
        return try await inTime("looking") {
            let ours = Self.ours(id)
            let found = try await HKSampleQueryDescriptor(predicates: [.workout(ours)], sortDescriptors: []).result(for: store)
            if found.count > 1 {
                try await store.delete(Array(found.dropFirst()))
                let energy = try await HKSampleQueryDescriptor(predicates: [.quantitySample(type: HKQuantityType(.activeEnergyBurned), predicate: ours)], sortDescriptors: []).result(for: store)
                if energy.count > 1 { try await store.delete(Array(energy.dropFirst())) }
            }
            return !found.isEmpty
        }
    }

    /// The energy can be there without its workout, and would count twice then.
    private func clean(_ id: String) async {
        let energy = HKQuantityType(.activeEnergyBurned)
        guard may(energy) else { return }
        let store = store
        _ = try? await inTime("cleaning") { try await store.deleteObjects(of: energy, predicate: Self.ours(id)) }
    }

    /// `unsure` means that something never answered. Then the next time that the app comes back looks once more.
    private func done(_ workout: Workout, _ measured: Measured?, unsure: Bool = false) {
        if !unsure { forget(workout.id) }
        outcomes[workout.id] = .kept
        guard let app, let heart = measured?.heartRate else { return }
        app.core.training.measured(id: workout.id, energyKcal: measured?.kcal?.boxed, averageHeartRate: Int(heart.rounded()).boxed)
    }

    /// An iPhone that got energy out of a heart rate knows better than the app. Otherwise what it does not know yet goes in.
    private func missing(_ workout: Workout, _ known: Measured?, _ from: Date, _ to: Date) -> HKSample? {
        guard workout.energyEstimated, may(HKQuantityType(.activeEnergyBurned)), let estimate = workout.energyKcal?.doubleValue else { return nil }
        let measured = known?.kcal ?? 0
        if known?.heartRate != nil, measured >= 1 { return nil }
        let kcal = estimate - measured
        guard kcal >= 1 else { return nil }
        return HKQuantitySample(
            type: HKQuantityType(.activeEnergyBurned), quantity: HKQuantity(unit: .kilocalorie(), doubleValue: kcal), start: from, end: to, metadata: [Self.mark: workout.id]
        )
    }

    /// Nil when it was too short to keep.
    private static func times(_ workout: Workout) -> (Date, Date)? {
        guard let ended = workout.endedAtMs?.int64Value else { return nil }
        let from = Date(ms: workout.startedAtMs)
        let to = min(Date(ms: ended), from.addingTimeInterval(longest))
        return to.timeIntervalSince(from) >= shortest ? (from, to) : nil
    }

    nonisolated private static func ours(_ id: String) -> NSPredicate { HKQuery.predicateForObjects(withMetadataKey: mark, operatorType: .equalTo, value: id) }

    private static var waitingIds: [String] { UserDefaults.standard.stringArray(forKey: waiting) ?? [] }
    private func wait(_ id: String) { UserDefaults.standard.set(Self.waitingIds.filter { $0 != id } + [id], forKey: Self.waiting) }
    private func forget(_ id: String) { UserDefaults.standard.set(Self.waitingIds.filter { $0 != id }, forKey: Self.waiting) }

    func discard() { drop(stopped()) }

    /// Somebody who throws a training away does not want to see it in Fitness either.
    func remove(_ id: String) {
        forget(id)
        guard HealthReader.available, may(HKWorkoutType.workoutType()) else { return }
        Task { for type in HealthReader.written { _ = try? await store.deleteObjects(of: type, predicate: Self.ours(id)) } }
    }

    private func stopped() -> AnyObject? {
        defer {
            run = nil
            live = nil
            UserDefaults.standard.removeObject(forKey: Self.running)
        }
        return run
    }

    private func drop(_ running: AnyObject?) {
        if #available(iOS 26.0, *) { (running as? LiveWorkout)?.drop() }
    }

    private func may(_ type: HKSampleType) -> Bool { store.authorizationStatus(for: type) == .sharingAuthorized }

    private static func metadata(_ workout: Workout) -> [String: Any] {
        [mark: workout.id, HKMetadataKeyWorkoutBrandName: workout.name, HKMetadataKeyIndoorWorkout: true]
    }

    /// Everything at once, after the training.
    private func write(from: Date, to: Date, metadata: [String: Any], energy: HKSample?) async throws -> Measured? {
        let builder = HKWorkoutBuilder(healthStore: store, configuration: Self.configuration, device: .local())
        try await inTime("beginning") { try await builder.beginCollection(at: from) }
        try await inTime("naming") { try await builder.addMetadata(metadata) }
        let heart = try? await heartRate(from: from, to: to)
        if let energy { try await inTime("the energy") { try await builder.addSamples([energy]) } }
        try await inTime("ending") { try await builder.endCollection(at: to) }
        let done: HKWorkout? = try await inTime("keeping") { try await builder.finishWorkout() }
        // Nothing here measured the energy, so a heart rate that a watch left behind does not make it more than an estimate.
        return done == nil ? nil : Measured(heartRate: heart, kcal: nil)
    }

    /// The older way, which goes around the builder. For when that one does not answer.
    private func save(from: Date, to: Date, metadata: [String: Any], energy: HKSample?) async throws {
        let workout = HKWorkout(
            activityType: Self.configuration.activityType, start: from, end: to, workoutEvents: nil,
            totalEnergyBurned: (energy as? HKQuantitySample)?.quantity, totalDistance: nil, metadata: metadata
        )
        let store = store
        try await inTime("saving") { try await store.save(workout) }
        guard let energy else { return }
        // The workout is there already, so without this it only misses the link with its energy.
        do {
            try await inTime("adding the energy") {
                try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
                    store.add([energy], to: workout) { _, error in
                        if let error { continuation.resume(throwing: error) } else { continuation.resume() }
                    }
                }
            }
        } catch { Self.log.error("The energy did not get in: \(String(describing: error), privacy: .public)") }
    }

    /// What a watch or strap stored by itself during these minutes.
    private func heartRate(from: Date, to: Date) async throws -> Double? {
        let minutes = HKQuery.predicateForSamples(withStart: from, end: to, options: .strictStartDate)
        let query = HKStatisticsQueryDescriptor(predicate: .quantitySample(type: HKQuantityType(.heartRate), predicate: minutes), options: .discreteAverage)
        let store = store
        return try await inTime("the heart rate") { try await query.result(for: store)?.averageQuantity()?.doubleValue(for: .beats) }
    }
}

struct NoAnswer: Error { let to: String }

/// Apple Health sometimes never answers, and whoever waits for it would wait forever.
func inTime<T: Sendable>(_ what: String, seconds: Double = 10, _ work: @escaping @Sendable () async throws -> T) async throws -> T {
    try await withCheckedThrowingContinuation { continuation in
        let answered = OSAllocatedUnfairLock(initialState: false)
        let answer: @Sendable (Result<T, any Error>) -> Void = { result in
            let first = answered.withLock { was in
                defer { was = true }
                return !was
            }
            if first { continuation.resume(with: result) }
        }
        Task.detached {
            do { answer(.success(try await work())) } catch { answer(.failure(error)) }
        }
        Task.detached {
            try? await Task.sleep(for: .seconds(seconds))
            answer(.failure(NoAnswer(to: what)))
        }
    }
}

extension HKUnit {
    static var beats: HKUnit { .count().unitDivided(by: .minute()) }
}

/// Nil is what nothing measured.
struct Measured {
    let heartRate: Double?
    let kcal: Double?
}

/// A workout that the iPhone itself runs. It goes on when the screen is off.
@available(iOS 26.0, *)
private final class LiveWorkout: NSObject, HKWorkoutSessionDelegate, HKLiveWorkoutBuilderDelegate, @unchecked Sendable {
    private let session: HKWorkoutSession
    private let builder: HKLiveWorkoutBuilder
    private let onChange: @Sendable (Double?, Double?) -> Void

    init(_ session: HKWorkoutSession, _ store: HKHealthStore, onChange: @escaping @Sendable (Double?, Double?) -> Void) {
        self.session = session
        self.onChange = onChange
        builder = session.associatedWorkoutBuilder()
        super.init()
        builder.dataSource = HKLiveWorkoutDataSource(healthStore: store, workoutConfiguration: session.workoutConfiguration)
        session.delegate = self
        builder.delegate = self
    }

    static func start(
        _ store: HKHealthStore, _ configuration: HKWorkoutConfiguration, at start: Date, metadata: [String: Any], onChange: @escaping @Sendable (Double?, Double?) -> Void
    ) async throws -> LiveWorkout {
        let new = LiveWorkout(try HKWorkoutSession(healthStore: store, configuration: configuration), store, onChange: onChange)
        new.session.startActivity(with: start)
        do {
            try await inTime("beginning along") { try await new.builder.beginCollection(at: start) }
            try await inTime("naming along") { try await new.builder.addMetadata(metadata) }
        } catch {
            new.drop()
            throw error
        }
        return new
    }

    private var measured: Measured {
        Measured(
            heartRate: builder.statistics(for: HKQuantityType(.heartRate))?.averageQuantity()?.doubleValue(for: .beats),
            kcal: builder.statistics(for: HKQuantityType(.activeEnergyBurned))?.sumQuantity()?.doubleValue(for: .kilocalorie())
        )
    }

    /// `missing` looks at what was collected and gives back what still has to go in.
    /// Gives back what was measured, and whether Apple Health said that it kept the workout.
    func finish(at end: Date, missing: @MainActor (Measured) -> HKSample?) async throws -> (Measured, Bool) {
        session.stopActivity(with: end)
        // The last samples only come in once it stands still.
        for _ in 0..<30 where session.state != .stopped { try? await Task.sleep(for: .milliseconds(100)) }
        let known = measured
        if let sample = await missing(known) { try await inTime("the energy along") { try await self.builder.addSamples([sample]) } }
        try await inTime("ending along") { try await self.builder.endCollection(at: end) }
        let keeping = Task { try await self.builder.finishWorkout() as HKWorkout? }
        do {
            let done = try await inTime("keeping along", seconds: 5) { try await keeping.value }
            session.end()
            return (known, done != nil)
        } catch is NoAnswer {
            // It may be waiting for the session itself.
            session.end()
            return (known, try await inTime("keeping after the end", seconds: 5) { try await keeping.value } != nil)
        }
    }

    func drop() {
        session.end()
        builder.discardWorkout()
    }

    func workoutBuilder(_: HKLiveWorkoutBuilder, didCollectDataOf _: Set<HKSampleType>) {
        let now = builder.statistics(for: HKQuantityType(.heartRate))?.mostRecentQuantity()?.doubleValue(for: .beats)
        onChange(now, measured.kcal)
    }

    func workoutBuilderDidCollectEvent(_: HKLiveWorkoutBuilder) {}
    func workoutSession(_: HKWorkoutSession, didChangeTo _: HKWorkoutSessionState, from _: HKWorkoutSessionState, date _: Date) {}
    /// The training itself goes on. When it is over, the workout is written at once instead.
    func workoutSession(_: HKWorkoutSession, didFailWithError _: Error) {}
}
