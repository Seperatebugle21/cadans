import CadansCore
import CoreLocation
import HealthKit

/// Reads from Apple Health. `WorkoutRecorder` is the only part of the app that writes to it.
///
/// Apple Health does not tell an app whether reading was refused; it then simply returns nothing.
///
/// Sometimes it never answers either. Every question therefore gets its own time, and the first silence ends the reading.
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
    /// What a watch measures during the night, next to the heart rate.
    private static let nightly: [(HKQuantityTypeIdentifier, Signal, HKUnit, Double)] = [
        (.heartRateVariabilitySDNN, .variability, .secondUnit(with: .milli), 1),
        (.respiratoryRate, .breathing, .beats, 1),
        (.oxygenSaturation, .oxygen, .percent(), 100),
        (.appleSleepingWristTemperature, .temperature, .degreeCelsius(), 1),
    ]

    static var types: Set<HKObjectType> { basics.union(nightly.map { HKQuantityType($0.0) }).union([HKSeriesType.workoutRoute()]) }

    /// What the app asked for from its first version on. Apple Health refuses a question about something it never asked permission for.
    private static var basics: Set<HKObjectType> {
        let quantities = samples.map { HKQuantityType($0.0) } + totals.map { HKQuantityType($0.0) }
        return Set(quantities as [HKObjectType] + [HKCategoryType(.sleepAnalysis), HKWorkoutType.workoutType(), HKQuantityType(.distanceWalkingRunning), HKQuantityType(.distanceCycling), HKQuantityType(.heartRate)])
    }

    static var written: Set<HKSampleType> { [HKWorkoutType.workoutType(), HKQuantityType(.activeEnergyBurned)] }

    /// Whether there is something that this app never asked permission for. What was refused does not count.
    func hasMoreToAsk() async -> Bool {
        let store = store
        return (try? await inTime("the permissions") { try await store.statusForAuthorizationRequest(toShare: Self.written, read: Self.types) }) == .shouldRequest
    }

    /// Has no end of its own, because somebody may take their time on the page that Apple Health shows. `HealthQuestion` watches over it.
    func ask() async throws { try await store.requestAuthorization(toShare: Self.written, read: Self.types) }

    /// Everything there is the first time or when somebody asks for it, and otherwise the last month.
    func update(_ core: AppCore, all: Bool) async throws -> Int {
        let whole = all || !core.health.historyRead
        let count = core.health.import(data: try await read(core, days: whole ? nil : Self.recentDays))
        if whole { core.health.historyRead = true }
        return Int(count)
    }

    static let recentDays = 30
    /// Watches measure the heart rate variability many times a day. What is older than this becomes one average a day.
    private static let detailedDays = 90

    /// Years of a watch take a while on an old phone, a month never does.
    private static func patience(_ days: Int?) -> Double { days == nil ? 60 : 20 }

    /// Without `days` it goes back to the first thing that Apple Health knows.
    func read(_ core: AppCore, days: Int?) async throws -> HealthImport {
        let store = store
        let patience = Self.patience(days)
        let to = Date(ms: core.nowMs)
        func back(_ days: Int) -> Date { Calendar.gregorian.startOfDay(for: to.addingTimeInterval(-Double(days - 1) * 86_400)) }
        var from = Date.distantPast
        if let days { from = back(days) } else if let first = try await oldest() { from = Calendar.gregorian.startOfDay(for: first) } else { from = back(Self.recentDays) }
        let detailed = max(from, back(Self.detailedDays))

        var measurements: [CadansCore.Measurement] = []
        for (identifier, metric, unit, factor) in Self.samples {
            var start = from
            if metric == .heartratevariability && detailed > from {
                measurements += try await daily(HKQuantityType(identifier), metric, unit, .discreteAverage, from: from, to: detailed, core, patience)
                start = detailed
            }
            let period = HKQuery.predicateForSamples(withStart: start, end: to, options: .strictStartDate)
            let query = HKSampleQueryDescriptor(predicates: [.quantitySample(type: HKQuantityType(identifier), predicate: period)], sortDescriptors: [])
            let found = try await inTime(metric.name, seconds: patience) { try await query.result(for: store) }
            measurements += found.map { sample in
                let at = sample.startDate.ms
                return Self.measurement(metric, sample.quantity.doubleValue(for: unit) * factor, day: core.dayOf(epochMs: at), atMs: at, id: sample.uuid.uuidString)
            }
        }
        for (identifier, metric, unit) in Self.totals {
            measurements += try await daily(HKQuantityType(identifier), metric, unit, .cumulativeSum, from: from, to: to, core, patience)
        }
        let nights = try await nights(from: from, to: to, core, patience)
        let trained = HKSampleQueryDescriptor(predicates: [.workout(HKQuery.predicateForSamples(withStart: from, end: to))], sortDescriptors: [])
        let workouts = try await inTime("the workouts", seconds: patience) { try await trained.result(for: store) }
        return try await HealthImport(
            measurements: measurements.filter { $0.value > 0 },
            nights: nights,
            // The trainings of this app are here already.
            activities: workouts.filter { !Self.isOurs($0.metadata) }.map { Self.activity($0, core) },
            signals: signals(from: max(from, back(Self.recentDays)), to: to, nights)
        )
    }

    /// What was measured in these nights. The heart comes as the average of every ten minutes, because a watch measures it all the time.
    /// A kind that was never allowed gives an error, and may not stop the others.
    private func signals(from: Date, to: Date, _ nights: [SleepNight]) async throws -> [SignalReading] {
        let store = store
        func answer<T: Sendable>(_ signal: Signal, _ work: @escaping @Sendable () async throws -> T) async throws -> T? {
            do { return try await inTime(signal.name, seconds: Self.patience(Self.recentDays), work) } catch let silence as NoAnswer { throw silence } catch { return nil }
        }
        let slot = 600.0
        func during(_ date: Date) -> Bool { nights.contains { date.ms >= $0.startMs - Int64(slot * 1000) && date.ms <= $0.endMs } }
        let period = HKQuery.predicateForSamples(withStart: from, end: to)
        var readings: [SignalReading] = []
        for (identifier, signal, unit, factor) in Self.nightly {
            let query = HKSampleQueryDescriptor(predicates: [.quantitySample(type: HKQuantityType(identifier), predicate: period)], sortDescriptors: [])
            for sample in try await answer(signal, { try await query.result(for: store) }) ?? [] {
                // The temperature is about the whole night, so its middle says to which night it belongs.
                let middle = sample.startDate.addingTimeInterval(sample.endDate.timeIntervalSince(sample.startDate) / 2)
                if during(middle) { readings.append(SignalReading(signal: signal, atMs: middle.ms, value: sample.quantity.doubleValue(for: unit) * factor)) }
            }
        }
        let heart = HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: HKQuantityType(.heartRate), predicate: period), options: .discreteAverage,
            anchorDate: Date(timeIntervalSince1970: (from.timeIntervalSince1970 / slot).rounded(.down) * slot), intervalComponents: DateComponents(minute: 10)
        )
        for part in try await answer(.heart, { try await heart.result(for: store).statistics() }) ?? [] where during(part.startDate) {
            if let beats = part.averageQuantity()?.doubleValue(for: .beats) { readings.append(SignalReading(signal: .heart, atMs: part.startDate.ms, value: beats)) }
        }
        return readings
    }

    /// The way, the heart and the steps of one activity. Read when somebody opens it, and kept nowhere.
    /// Nil when it does not come from Apple Health, or came from another phone.
    func track(_ activity: CadansCore.Activity) async -> ActivityTrack? {
        #if DEBUG
        if let track = Sample.track(activity) { return track }
        #endif
        guard activity.source == .healthkit, let id = activity.externalId.flatMap(UUID.init(uuidString:)) else { return nil }
        let query = HKSampleQueryDescriptor(predicates: [.workout(HKQuery.predicateForObject(with: id))], sortDescriptors: [], limit: 1)
        guard let workout = try? await query.result(for: store).first else { return nil }
        let period = HKQuery.predicateForSamples(withStart: workout.startDate, end: workout.endDate)
        async let way = way(of: workout)
        async let beats = beats(during: period, from: workout.startDate)
        async let steps = steps(during: period, activity.type)
        let climbed = (workout.metadata?[HKMetadataKeyElevationAscended] as? HKQuantity)?.doubleValue(for: .meter())
        let track = await ActivityTrack(route: way, beats: beats, steps: steps.map { $0.boxed }, ascentM: climbed?.boxed)
        return track.isEmpty ? nil : track
    }

    private func way(of workout: HKWorkout) async -> [TrackPoint] {
        let query = HKSampleQueryDescriptor(predicates: [.workoutRoute(HKQuery.predicateForObjects(from: workout))], sortDescriptors: [SortDescriptor(\.startDate)])
        var points: [TrackPoint] = []
        for route in (try? await query.result(for: store)) ?? [] {
            do {
                for try await place in HKWorkoutRouteQueryDescriptor(route).results(for: store) where (0..<60).contains(place.horizontalAccuracy) {
                    let height = place.verticalAccuracy > 0 ? place.altitude.boxed : nil
                    points.append(TrackPoint(atMs: place.timestamp.ms, latitude: place.coordinate.latitude, longitude: place.coordinate.longitude, altitudeM: height))
                }
            } catch { continue }
        }
        return points
    }

    private func beats(during period: NSPredicate, from start: Date) async -> [Beat] {
        let query = HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: HKQuantityType(.heartRate), predicate: period), options: .discreteAverage, anchorDate: start, intervalComponents: DateComponents(second: 15)
        )
        return ((try? await query.result(for: store))?.statistics() ?? []).compactMap { part in
            part.averageQuantity().map { Beat(atMs: part.startDate.ms, beats: Int32($0.doubleValue(for: .beats).rounded())) }
        }
    }

    private func steps(during period: NSPredicate, _ type: ActivityType) async -> Int? {
        guard [.running, .walking, .hiking].contains(type) else { return nil }
        let query = HKStatisticsQueryDescriptor(predicate: .quantitySample(type: HKQuantityType(.stepCount), predicate: period), options: .cumulativeSum)
        return (try? await query.result(for: store))?.sumQuantity().map { Int($0.doubleValue(for: .count())) }
    }

    static func isOurs(_ metadata: [String: Any]?) -> Bool { metadata?[WorkoutRecorder.mark] != nil }

    /// When the oldest sample of any kind was made.
    private func oldest() async throws -> Date? {
        let store = store
        var first: Date?
        for case let type as HKSampleType in Self.basics {
            let query = HKSampleQueryDescriptor(predicates: [.sample(type: type)], sortDescriptors: [SortDescriptor(\.startDate)], limit: 1)
            let date = try await inTime("the oldest \(type.identifier)", seconds: Self.patience(nil)) { try await query.result(for: store).first?.startDate }
            if let date { first = min(first ?? date, date) }
        }
        return first
    }

    /// A year at a time, because a watch cuts every night into dozens of pieces. Every year starts to look half a day
    /// early, otherwise the night at the edge would lose its first hours and replace the whole one.
    private func nights(from: Date, to: Date, _ core: AppCore, _ patience: Double) async throws -> [SleepNight] {
        let store = store
        var nights: [SleepNight] = []
        var start = from
        while start < to {
            let noon = Calendar.gregorian.date(bySettingHour: 12, minute: 0, second: 0, of: start.addingTimeInterval(365 * 86_400)) ?? to
            let end = min(noon, to)
            let year = HKQuery.predicateForSamples(withStart: start.addingTimeInterval(-12 * 3600), end: end, options: .strictStartDate)
            let query = HKSampleQueryDescriptor(predicates: [.categorySample(type: HKCategoryType(.sleepAnalysis), predicate: year)], sortDescriptors: [SortDescriptor(\.startDate)])
            let pieces = try await inTime("the sleep", seconds: patience) { try await query.result(for: store) }
            nights += SleepNights.join(pieces.map(SleepNights.Piece.init), core: core).filter { $0.endMs >= start.ms }
            start = end
        }
        return nights
    }

    /// One number a day comes from the statistics query, which already removes steps counted by both phone and watch.
    private func daily(_ type: HKQuantityType, _ metric: Metric, _ unit: HKUnit, _ how: HKStatisticsOptions, from: Date, to: Date, _ core: AppCore, _ patience: Double) async throws -> [CadansCore.Measurement] {
        let store = store
        let query = HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: type, predicate: HKQuery.predicateForSamples(withStart: from, end: to)),
            options: how, anchorDate: from, intervalComponents: DateComponents(day: 1)
        )
        let days = try await inTime(metric.name, seconds: patience) { try await query.result(for: store).statistics() }
        return days.compactMap { day in
            guard let sum = (how == .cumulativeSum ? day.sumQuantity() : day.averageQuantity())?.doubleValue(for: unit) else { return nil }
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
        let heart = workout.statistics(for: HKQuantityType(.heartRate))?.averageQuantity()?.doubleValue(for: .beats)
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

        var span: PhaseSpan? {
            let phase: Phase? = switch stage {
            case .deep: .deep
            case .rem: .rem
            case .core: .light
            case .awake: .awake
            case .unspecified, .inBed: nil
            }
            return phase.map { PhaseSpan(phase: $0, startMs: start.ms, endMs: end.ms) }
        }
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
            source: .healthkit, externalId: "\(device)-\(day.iso)",
            phases: Nights.shared.write(spans: pieces.compactMap(\.span), startMs: start.ms), vitals: nil
        )
    }
}
