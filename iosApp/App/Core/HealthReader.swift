import CadansCore
import HealthKit

/// Reads from Apple Health. The app never writes to it.
///
/// Apple Health does not tell an app whether reading was refused; it then simply returns nothing.
struct HealthReader {
    private let store = HKHealthStore()

    static var available: Bool { HKHealthStore.isHealthDataAvailable() }

    private static let samples: [(HKQuantityTypeIdentifier, Metric, HKUnit, Double)] = [
        (.bodyMass, .weight, .gramUnit(with: .kilo), 1),
        // Stored as a share, shown as a percentage.
        (.bodyFatPercentage, .bodyfat, .percent(), 100),
        (.waistCircumference, .waist, .meterUnit(with: .centi), 1),
        (.restingHeartRate, .restingheartrate, .count().unitDivided(by: .minute()), 1),
        (.heartRateVariabilitySDNN, .heartratevariability, .secondUnit(with: .milli), 1),
        (.vo2Max, .vo2max, HKUnit(from: "ml/kg*min"), 1),
    ]
    private static let totals: [(HKQuantityTypeIdentifier, Metric, HKUnit)] = [
        (.stepCount, .steps, .count()),
        (.activeEnergyBurned, .activeenergy, .kilocalorie()),
        (.appleExerciseTime, .activeminutes, .minute()),
    ]

    static var types: Set<HKObjectType> {
        let quantities = samples.map { HKQuantityType($0.0) } + totals.map { HKQuantityType($0.0) }
        return Set(quantities as [HKObjectType] + [HKCategoryType(.sleepAnalysis), HKWorkoutType.workoutType(), HKQuantityType(.distanceWalkingRunning), HKQuantityType(.distanceCycling)])
    }

    func ask() async throws { try await store.requestAuthorization(toShare: [], read: Self.types) }

    func read(_ core: AppCore, days: Int = 90) async throws -> HealthImport {
        let to = Date(ms: core.nowMs)
        let from = Calendar.gregorian.startOfDay(for: to.addingTimeInterval(-Double(days - 1) * 86_400))
        let period = HKQuery.predicateForSamples(withStart: from, end: to)

        var measurements: [CadansCore.Measurement] = []
        for (identifier, metric, unit, factor) in Self.samples {
            let found = try await HKSampleQueryDescriptor(predicates: [.quantitySample(type: HKQuantityType(identifier), predicate: period)], sortDescriptors: []).result(for: store)
            measurements += found.map { sample in
                let at = sample.startDate.ms
                return Self.measurement(metric, sample.quantity.doubleValue(for: unit) * factor, day: core.dayOf(epochMs: at), atMs: at, id: sample.uuid.uuidString)
            }
        }
        for (identifier, metric, unit) in Self.totals {
            measurements += try await daily(HKQuantityType(identifier), metric, unit, from: from, to: to, core)
        }
        let sleep = try await HKSampleQueryDescriptor(predicates: [.categorySample(type: HKCategoryType(.sleepAnalysis), predicate: period)], sortDescriptors: [SortDescriptor(\.startDate)]).result(for: store)
        let workouts = try await HKSampleQueryDescriptor(predicates: [.workout(period)], sortDescriptors: []).result(for: store)
        return HealthImport(
            measurements: measurements.filter { $0.value > 0 },
            nights: SleepNights.join(sleep.map(SleepNights.Piece.init), core: core),
            activities: workouts.map { Self.activity($0, core) }
        )
    }

    /// Day totals come from the statistics query, which already removes steps counted by both phone and watch.
    private func daily(_ type: HKQuantityType, _ metric: Metric, _ unit: HKUnit, from: Date, to: Date, _ core: AppCore) async throws -> [CadansCore.Measurement] {
        let query = HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: type, predicate: HKQuery.predicateForSamples(withStart: from, end: to)),
            options: .cumulativeSum, anchorDate: from, intervalComponents: DateComponents(day: 1)
        )
        return try await query.result(for: store).statistics().compactMap { day in
            guard let sum = day.sumQuantity()?.doubleValue(for: unit) else { return nil }
            let at = day.startDate.ms
            let date = core.dayOf(epochMs: at)
            return Self.measurement(metric, sum, day: date, atMs: at, id: "\(metric.name)-\(date.iso)")
        }
    }

    private static func measurement(_ metric: Metric, _ value: Double, day: Day, atMs: Int64, id: String) -> CadansCore.Measurement {
        CadansCore.Measurement(id: "", metric: metric, value: value, day: day, atMs: atMs, source: .healthkit, externalId: id)
    }

    private static func activity(_ workout: HKWorkout, _ core: AppCore) -> CadansCore.Activity {
        func sum(_ identifier: HKQuantityTypeIdentifier, _ unit: HKUnit) -> Double? {
            workout.statistics(for: HKQuantityType(identifier))?.sumQuantity()?.doubleValue(for: unit)
        }
        let start = workout.startDate.ms
        let distance = sum(.distanceWalkingRunning, .meter()) ?? sum(.distanceCycling, .meter())
        let heart = workout.statistics(for: HKQuantityType(.heartRate))?.averageQuantity()?.doubleValue(for: .count().unitDivided(by: .minute()))
        return CadansCore.Activity(
            id: "", type: type(workout.workoutActivityType), day: core.dayOf(epochMs: start), startMs: start,
            minutes: Int32(max(1, workout.duration / 60)), distanceM: distance.flatMap { $0 > 0 ? $0.boxed : nil },
            energyKcal: sum(.activeEnergyBurned, .kilocalorie()).flatMap { $0 > 0 ? $0.boxed : nil }, energyEstimated: false,
            averageHeartRate: heart.map { Int($0.rounded()).boxed }, effort: nil, note: "", source: .healthkit, externalId: workout.uuid.uuidString
        )
    }

    static func type(_ kind: HKWorkoutActivityType) -> ActivityType {
        switch kind {
        case .running: .running
        case .walking: .walking
        case .cycling: .cycling
        case .swimming: .swimming
        case .gymnastics: .calisthenics
        case .soccer, .basketball, .volleyball, .handball, .rugby, .hockey, .waterPolo, .americanFootball, .baseball, .softball, .lacrosse: .teamsport
        case .tennis, .badminton, .squash, .tableTennis, .racquetball, .pickleball: .racket
        case .yoga: .yoga
        case .pilates, .flexibility, .mindAndBody, .cooldown: .mobility
        case .hiking: .hiking
        case .rowing: .rowing
        case .traditionalStrengthTraining, .functionalStrengthTraining, .crossTraining, .coreTraining, .highIntensityIntervalTraining: .gym
        default: .other
        }
    }
}

/// Apple Health stores sleep in many small pieces, from more than one device. This makes one night of them.
enum SleepNights {
    enum Stage { case deep, rem, core, unspecified, awake, inBed }

    struct Piece {
        let stage: Stage
        let start: Date
        let end: Date
        let device: String
        let id: String

        init(stage: Stage, start: Date, end: Date, device: String, id: String) {
            (self.stage, self.start, self.end, self.device, self.id) = (stage, start, end, device, id)
        }

        init(_ sample: HKCategorySample) {
            let stage: Stage = switch HKCategoryValueSleepAnalysis(rawValue: sample.value) {
            case .asleepDeep: .deep
            case .asleepREM: .rem
            case .asleepCore: .core
            case .awake: .awake
            case .inBed: .inBed
            default: .unspecified
            }
            self.init(stage: stage, start: sample.startDate, end: sample.endDate, device: sample.sourceRevision.source.bundleIdentifier, id: sample.uuid.uuidString)
        }

        var minutes: Double { end.timeIntervalSince(start) / 60 }
        var asleep: Bool { stage != .awake && stage != .inBed }
    }

    /// Pieces of one device less than three hours apart belong to the same night. When two devices
    /// recorded the same day, the one that knows the stages wins, and then the longest.
    static func join(_ pieces: [Piece], core: AppCore) -> [SleepNight] {
        var nights: [SleepNight] = []
        for (device, all) in Dictionary(grouping: pieces.filter { $0.stage != .inBed }, by: \.device) {
            var group: [Piece] = []
            for piece in all.sorted(by: { $0.start < $1.start }) {
                if let last = group.map(\.end).max(), piece.start.timeIntervalSince(last) > 3 * 3600 {
                    night(group, device, core).map { nights.append($0) }
                    group = []
                }
                group.append(piece)
            }
            night(group, device, core).map { nights.append($0) }
        }
        let rank = { (night: SleepNight) in (night.deepMinutes != nil ? 10_000 : 0) + Int(night.asleepMinutes) }
        return Dictionary(grouping: nights, by: { $0.day.iso }).values.compactMap { $0.max { rank($0) < rank($1) } }.sorted { $0.startMs < $1.startMs }
    }

    private static func night(_ pieces: [Piece], _ device: String, _ core: AppCore) -> SleepNight? {
        guard let start = pieces.map(\.start).min(), let end = pieces.map(\.end).max() else { return nil }
        func minutes(_ stage: Stage) -> Double { pieces.filter { $0.stage == stage }.map(\.minutes).reduce(0, +) }
        let asleep = pieces.filter(\.asleep).map(\.minutes).reduce(0, +)
        // Shorter than this is a nap or a mistake of the watch.
        guard asleep >= 60 else { return nil }
        let staged = pieces.contains { $0.stage == .deep || $0.stage == .rem }
        func known(_ stage: Stage) -> KotlinInt? { staged ? Int(minutes(stage).rounded()).boxed : nil }
        let day = core.dayOf(epochMs: end.ms)
        return SleepNight(
            id: "", day: day, startMs: start.ms, endMs: end.ms, asleepMinutes: Int32(asleep.rounded()),
            deepMinutes: known(.deep), remMinutes: known(.rem), lightMinutes: known(.core), awakeMinutes: known(.awake),
            source: .healthkit, externalId: "\(device)-\(day.iso)"
        )
    }
}
