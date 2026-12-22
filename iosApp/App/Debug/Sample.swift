#if DEBUG
import CadansCore
import Foundation

/// Data for UI tests and screenshots, entered through the same functions the screens call.
/// Only exists in debug builds, and only when the app is started with `-sample` or `-fresh`.
enum Sample {
    static func requestedCore(device: String) -> AppCore? {
        let arguments = ProcessInfo.processInfo.arguments
        guard arguments.contains("-sample") || arguments.contains("-fresh") else { return nil }
        let clock = SetClock(zoneId: TimeZone.current.identifier)
        let folder = emptyFolder()
        let secrets = MemorySecrets()
        if arguments.contains("-friends") {
            secrets.write(name: "session", value: #"{"access_token":"x","refresh_token":"x","user":{"id":"me","email":"anna@example.com"},"expiresAtMs":9999999999999}"#)
            let first = AppModel.platform(folder: folder, device: device, secrets: secrets).core(clock: clock)
            first.store.putSetting(name: "social", content: friends(today: first.today))
        }
        // The address leads nowhere, so everything social shows what was known last.
        let core = AppModel.platform(folder: folder, device: device, secrets: secrets, cloudUrl: arguments.contains("-friends") ? "http://127.0.0.1:9" : nil).core(clock: clock)
        if arguments.contains("-sample") { fill(core, clock, now: Date.now.ms) }
        return core
    }

    /// With -locked the app starts locked. The first question fails and the second one succeeds, as with a finger that missed.
    @MainActor
    static func requestedLock() -> AppLock? {
        guard ProcessInfo.processInfo.arguments.contains("-locked") else { return nil }
        let defaults = UserDefaults(suiteName: "locked")!
        defaults.set(true, forKey: "locks")
        var asked = 0
        return AppLock(defaults: defaults, hasCode: { true }, prove: { _ in
            asked += 1
            return asked > 1
        })
    }

    private static func friends(today: Day) -> String {
        func day(_ back: Int) -> String { today.shifted(-back).iso }
        func scores(_ list: [(Int, Int, Bool)]) -> String { "[" + list.map { #"{"day":"\#(day($0.0))","value":\#($0.1),"by_hand":\#($0.2)}"# }.joined(separator: ",") + "]" }
        return #"""
        {"me":{"id":"me","name":"Anna","minor":false,"shares":true},
         "decisions":[{"id":1,"kind":"warning","reason":"One of your friends was bothered by several requests in a row."}],
         "friends":[{"id":"b","name":"Bram","state":"friend"},{"id":"c","name":"Cleo","state":"friend","muted":true},{"id":"d","name":"Dries","state":"asks"}],
         "blocked":[{"id":"g","name":"Gust"}],
         "moments":[{"id":3,"person":"b","name":"Bram","kind":"Running","minutes":42,"day":"\#(day(0))","by_hand":false,"cheers":2,"cheered":true},
                    {"id":2,"person":"me","name":"Anna","kind":"Strength","minutes":55,"day":"\#(day(1))","by_hand":false,"cheers":1},
                    {"id":1,"person":"b","name":"Bram","kind":"Swimming","minutes":30,"day":"\#(day(3))","by_hand":true}],
         "challenges":[{"id":"c1","mine":true,"by":"Anna","measure":"workouts","mode":"each","target":3,"starts":"\#(day(16))","periods":4,"joined":true,"total":13,"people":[
            {"id":"me","name":"Anna","joined":true,"scores":\#(scores([(16, 1, false), (14, 1, false), (11, 1, false), (9, 1, false), (7, 2, false), (2, 1, false), (1, 1, false)]))},
            {"id":"b","name":"Bram","joined":true,"breaks":[{"id":1,"from":"\#(day(9))","to":"\#(day(3))","state":"yes"}],"scores":\#(scores([(15, 1, false), (13, 1, false), (10, 1, true), (1, 1, false)]))},
            {"joined":true,"scores":\#(scores([(15, 1, false)]))},
            {"id":"c","name":"Cleo","joined":false}]},
          {"id":"c2","mine":false,"by":"Bram","measure":"steps","mode":"most","starts":"\#(day(-5))","periods":2,"joined":false,"people":[{"id":"b","name":"Bram","joined":true},{"id":"me","name":"Anna","joined":false}]}]}
        """#
    }

    static func emptyFolder() -> URL {
        let folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }

    static var adult: OnboardingAnswers {
        SwiftNamesKt.emptyAnswers().with(
            birthDate: Days.shared.of(year: 1994, month: 5, day: 17), goals: [.buildmuscle, .sleepbetter], activities: [.gym, .running, .cycling],
            experience: .intermediate, trainingDays: 4, sessionMinutes: 60, equipment: Set(Equipment.entries),
            heightCm: .some(178), weightKg: .some(76.4), permissions: Set(CoachPermission.entries)
        )
    }

    /// Ten weeks of believable use. The clock runs normally again afterwards.
    static func fill(_ core: AppCore, _ clock: SetClock, now: Int64) {
        clock.stopAt(ms: now)
        let today = core.today
        core.profiles.finishOnboarding(answers: adult)
        if let plan = core.starterPlan() { core.training.acceptPlan(plan: plan, replace: false) }
        for back in stride(from: 70, to: 0, by: -1) where back % 7 < 5 && back % 2 == 0 {
            train(core, clock, on: today.shifted(-back), back: back)
        }
        clock.stopAt(ms: now)
        health(core, today)
        food(core, today)
        _ = core.milestones.addDistance(type: .running, metres: 10_000, by: today.shifted(60))
        _ = core.milestones.addWeight(kg: 79, by: today.shifted(90))
        clock.run()
    }

    private static func train(_ core: AppCore, _ clock: SetClock, on day: Day, back: Int) {
        guard let routine = core.training.nextRoutine() else { return }
        let start = core.store.now.at(day: day, minuteOfDay: 18 * 60)
        clock.stopAt(ms: start)
        let workout = core.training.start(routine: routine, name: routine.name)
        clock.stopAt(ms: start + Int64(52 + back % 14) * 60_000)
        let week = (70 - back) / 7
        let base = [60.0, 72.5, 40, 25, 17.5, 12.5, 30, 20]
        let exercises = workout.exercises.enumerated().map { index, exercise in
            exercise.with(sets: exercise.sets.enumerated().map { number, set in
                set.with(weightKg: .some(base[index % 8] + Double((week + 1) / 2) * 2.5), reps: .some(10 - number + week % 2), rir: .some(2), done: true)
            })
        }
        _ = core.training.finish(workout: workout.with(exercises: exercises), effort: 7.boxed)
    }

    private static func health(_ core: AppCore, _ today: Day) {
        let clock = core.store.now
        var measurements: [CadansCore.Measurement] = []
        var nights: [SleepNight] = []
        for back in 0...90 {
            let day = today.shifted(-back)
            let wave = sin(Double(back) * 0.9)
            func add(_ metric: Metric, _ value: Double) {
                measurements.append(CadansCore.Measurement(id: "", metric: metric, value: value, day: day, atMs: clock.at(day: day, minuteOfDay: 420), source: .healthkit, externalId: "\(metric.name)\(back)"))
            }
            if back % 3 == 0 { add(.weight, 76.4 + Double(90 - back) * 0.012 + wave * 0.3) }
            add(.steps, 7600 + wave * 2600)
            add(.restingheartrate, 56 - wave * 2)
            add(.heartratevariability, 58 + wave * 7)
            let asleep = Int(438 + wave * 34)
            let wake = clock.at(day: day, minuteOfDay: Int32(420 + wave * 12))
            nights.append(SleepNight(
                id: "", day: day, startMs: wake - Int64(asleep + 22) * 60_000, endMs: wake, asleepMinutes: Int32(asleep), deepMinutes: (asleep / 6).boxed,
                remMinutes: (asleep / 5).boxed, lightMinutes: (asleep - asleep / 6 - asleep / 5).boxed, awakeMinutes: 22.boxed, source: .healthkit, externalId: "n\(back)"
            ))
            if (1...30).contains(back) {
                core.health.saveCheckIn(day: day, energy: (wave > 0.2 ? 4 : 3).boxed, mood: 4.boxed, freshness: (3 + back % 2).boxed, calm: 4.boxed, note: "")
            }
        }
        _ = core.health.import(data: HealthImport(measurements: measurements, nights: nights, activities: []))
        let run = today.shifted(-3)
        let ride = today.shifted(-6)
        _ = core.health.addActivity(type: .running, day: run, startMs: clock.at(day: run, minuteOfDay: 540), minutes: 42, distanceM: 7400.0.boxed, effort: 6.boxed, note: "")
        _ = core.health.addActivity(type: .cycling, day: ride, startMs: clock.at(day: ride, minuteOfDay: 840), minutes: 95, distanceM: 38_200.0.boxed, effort: 5.boxed, note: "")
    }

    private static func food(_ core: AppCore, _ today: Day) {
        let foods = [("havermout", 60.0), ("melk halfvol", 200), ("banaan", 120), ("volkoren brood", 105), ("kipfilet", 150), ("rijst", 180)].compactMap { name, grams in
            core.nutrition.search(text: name).first { $0.per100g.amounts.count > 6 }.map { (food: $0, grams: grams) }
        }
        for back in 0...21 {
            for (index, item) in foods.enumerated() where back > 0 || index < 5 {
                _ = core.nutrition.log(food: item.food, grams: item.grams * (1 + Double(back % 4) * 0.1), meal: index < 3 ? .breakfast : index < 5 ? .lunch : .dinner, day: today.shifted(-back))
            }
        }
        _ = core.nutrition.saveRecipe(id: nil, name: "Chicken with rice", ingredients: foods.suffix(2).map { Ingredient(food: $0.food, grams: 400) }, servings: 2, cookedGrams: nil)
        core.nutrition.addWater(millilitres: 750, day: today)
    }
}

/// Keeps sample data out of the keychain.
final class MemorySecrets: SecretStore {
    private var values: [String: String] = [:]
    func read(name: String) -> String? { values[name] }
    func write(name: String, value: String?) { values[name] = value }
}
#endif
