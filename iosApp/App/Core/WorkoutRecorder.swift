import CadansCore
import HealthKit

/// Makes a training here one in Apple Health too, so that it shows in Fitness with its time and its energy.
///
/// From iOS 26 an iPhone runs such a workout itself: it starts together with the training and collects the heart rate from
/// earphones or a strap. An older iPhone cannot do that, so there the workout is written when the training is over.
/// Without a heart rate nothing measures the energy of lifting weights. Then the estimate of the app goes in.
@MainActor
@Observable
final class WorkoutRecorder {
    static let shared = WorkoutRecorder()

    enum Outcome { case kept, refused }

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

    /// Marks what this app wrote, with the id of the training.
    nonisolated static let mark = "CadansWorkout"
    private static let running = "runningInHealth"
    /// Somebody who forgot to stop did not train all evening. The estimate of the energy has the same limit.
    private static let longest: TimeInterval = 3 * 3600
    private static let shortest: TimeInterval = 60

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
        guard #available(iOS 26.0, *) else { return }
        if let left = await left() { run = left } else {
            run = try? await LiveWorkout.start(store, Self.configuration, at: Date(ms: workout.startedAtMs), metadata: Self.metadata(workout), onChange: changed)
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
        guard let app, app.keepsWorkouts, HealthReader.available, let ended = workout.endedAtMs?.int64Value else { return drop(running) }
        let from = Date(ms: workout.startedAtMs)
        let to = min(Date(ms: ended), from.addingTimeInterval(Self.longest))
        guard to.timeIntervalSince(from) >= Self.shortest else { return drop(running) }
        guard may(HKWorkoutType.workoutType()) else {
            if store.authorizationStatus(for: HKWorkoutType.workoutType()) == .sharingDenied { outcomes[workout.id] = .refused }
            return drop(running)
        }
        let estimate = workout.energyEstimated && may(HKQuantityType(.activeEnergyBurned)) ? workout.energyKcal?.doubleValue : nil
        let metadata = Self.metadata(workout)
        func energy(_ kcal: Double) -> HKSample {
            HKQuantitySample(type: HKQuantityType(.activeEnergyBurned), quantity: HKQuantity(unit: .kilocalorie(), doubleValue: kcal), start: from, end: to, metadata: [Self.mark: workout.id])
        }
        var result: Measured?
        if #available(iOS 26.0, *), let running = running as? LiveWorkout {
            result = try? await running.finish(at: to) { known in
                // With a heart rate the iPhone knows better. Otherwise only what is missing goes in.
                guard known.heartRate == nil, let estimate, estimate - (known.kcal ?? 0) >= 1 else { return nil }
                return energy(estimate - (known.kcal ?? 0))
            }
            if result == nil { running.drop() }
        }
        if result == nil { result = try? await write(from: from, to: to, metadata: metadata, energy: estimate.map(energy)) }
        guard let result else { return }
        outcomes[workout.id] = .kept
        let measured = result.heartRate != nil ? result.kcal : nil
        app.core.training.measured(id: workout.id, energyKcal: measured?.boxed, averageHeartRate: result.heartRate.map { Int($0.rounded()).boxed })
    }

    func discard() { drop(stopped()) }

    /// Somebody who throws a training away does not want to see it in Fitness either.
    func remove(_ id: String) {
        guard HealthReader.available, may(HKWorkoutType.workoutType()) else { return }
        let ours = HKQuery.predicateForObjects(withMetadataKey: Self.mark, operatorType: .equalTo, value: id)
        Task { for type in HealthReader.written { _ = try? await store.deleteObjects(of: type, predicate: ours) } }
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
        try await builder.beginCollection(at: from)
        try await builder.addMetadata(metadata)
        let heart = try? await heartRate(from: from, to: to)
        if let energy { try await builder.addSamples([energy]) }
        try await builder.endCollection(at: to)
        let done: HKWorkout? = try await builder.finishWorkout()
        // Nothing here measured the energy, so a heart rate that a watch left behind does not make it more than an estimate.
        return done == nil ? nil : Measured(heartRate: heart, kcal: nil)
    }

    /// What a watch or strap stored by itself during these minutes.
    private func heartRate(from: Date, to: Date) async throws -> Double? {
        let minutes = HKQuery.predicateForSamples(withStart: from, end: to, options: .strictStartDate)
        let query = HKStatisticsQueryDescriptor(predicate: .quantitySample(type: HKQuantityType(.heartRate), predicate: minutes), options: .discreteAverage)
        return try await query.result(for: store)?.averageQuantity()?.doubleValue(for: .beats)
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
            try await new.builder.beginCollection(at: start)
            try await new.builder.addMetadata(metadata)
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
    func finish(at end: Date, missing: (Measured) -> HKSample?) async throws -> Measured? {
        session.stopActivity(with: end)
        // The last samples only come in once it stands still.
        for _ in 0..<30 where session.state != .stopped { try? await Task.sleep(for: .milliseconds(100)) }
        let known = measured
        if let sample = missing(known) { try await builder.addSamples([sample]) }
        try await builder.endCollection(at: end)
        let done: HKWorkout? = try await builder.finishWorkout()
        session.end()
        return done == nil ? nil : known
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
