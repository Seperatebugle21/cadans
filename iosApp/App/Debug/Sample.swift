#if DEBUG
import CadansCore
import Foundation
import UIKit

/// Data for UI tests and screenshots, entered through the same functions the screens call.
/// Only exists in debug builds, and only when the app is started with `-sample` or `-fresh`.
enum Sample {
    static func requestedCore(device: String) -> AppCore? {
        let arguments = ProcessInfo.processInfo.arguments
        guard arguments.contains("-sample") || arguments.contains("-fresh") else { return nil }
        if arguments.contains("-model") { PhoneModel.stand = "This is a text for a test." } else { PhoneModel.off = true }
        // What an earlier test connected or chose would otherwise still be on.
        if !arguments.contains("-keepsHealth") { for key in ["healthConnected", "healthWorkouts", "runningInHealth", "waitingForHealth", "maps"] { UserDefaults.standard.removeObject(forKey: key) } }
        let clock = SetClock(zoneId: TimeZone.current.identifier)
        let folder = emptyFolder()
        let secrets = MemorySecrets()
        if arguments.contains("-friends") {
            secrets.write(name: "session", value: #"{"access_token":"x","refresh_token":"x","user":{"id":"me","email":"anna@example.com"},"expiresAtMs":9999999999999}"#)
            let first = AppModel.platform(folder: folder, device: device, secrets: secrets).core(clock: clock)
            for name in ["social", "social_posts"] { first.store.putSetting(name: name, content: moved(name, today: first.today).replacing("\"moderator\": false", with: arguments.contains("-admin") ? desk : "\"moderator\": false")) }
        }
        // The address leads nowhere, so everything social shows what was known last. Only with one of these there are fixed answers.
        let cloud = arguments.contains("-friends") || arguments.contains("-newphone")
        let core = AppModel.platform(folder: folder, device: device, secrets: secrets, cloudUrl: cloud ? "http://127.0.0.1:9" : nil, app: arguments.contains("-newer") ? ThisApp(version: Stops.app.version, build: 400, phone: Stops.app.phone) : Stops.app, answers: arguments.contains { ["-admin", "-newphone", "-online"].contains($0) } ? "SampleServer" : nil).core(clock: clock)
        // It has to be Wednesday for a training that was missed on Tuesday, and Sunday to look back at a week, whatever day the test runs.
        let monday = Days.shared.startOfWeek(day: Day.from(.now))
        let moment = arguments.contains("-missed") ? monday.shifted(2).date.ms : arguments.contains("-sunday") ? monday.shifted(6).date.ms : nil
        if arguments.contains("-sample") { fill(core, clock, now: moment ?? Date.now.ms) }
        if let moment { clock.stopAt(ms: moment) }
        if arguments.contains("-missed") {
            plan(core, "Legs", "barbell-squat", weekday: 2)
            plan(core, "Chest", "barbell-bench-press-medium-grip", weekday: 5)
        }
        // A training of forty minutes, so that a test does not have to wait for one.
        if arguments.contains("-training"), let routine = try? core.training.nextRoutine() {
            clock.stopAt(ms: Date.now.ms - 40 * 60_000)
            let workout = core.training.start(routine: routine, name: routine.name)
            core.training.saveWorkout(workout: workout.with(exercises: workout.exercises.map { $0.with(sets: $0.sets.map { $0.seconds == nil ? $0.with(weightKg: .some(40), reps: .some(8), done: true) : $0.with(done: true) }) }))
            clock.run()
        }
        // Two products that were looked up before, so that a test does not depend on the internet.
        if arguments.contains("-products") {
            core.products.online = true
            core.store.putSetting(name: "products_recent", content: try! String(contentsOf: Bundle.main.url(forResource: "products", withExtension: "json")!, encoding: .utf8))
        }
        // As if the app stopped the last time, with words in the error that may not go anywhere.
        if arguments.contains("-stopped") { core.troubles.put(file: "signal 5\nplace night\n0   Cadans   0x0000000104f2b1c4 kfun:app.cadans.app.HealthBook#night(kotlinx.datetime.LocalDate){} + 512\n") }
        if arguments.contains("-newer") {
            core.store.putSetting(name: "release", content: #"{"version": "0.4.0", "build": 420, "page": "https://example.com/cadans", "news": {"en": ["A page that did not exist before."]}}"#)
            core.store.putSetting(name: "release-looked", content: "\(Date.now.ms)")
        }
        if arguments.contains("-updated") { core.store.putSetting(name: "release-seen", content: "0.1.0") }
        return core
    }

    /// With -breaks and the name of a page, the first time that it reads goes wrong, with an error from the shared code.
    @MainActor
    static func faulty<Value>(_ read: @escaping (AppCore) throws -> Value, _ broken: Broken?) -> (AppCore) throws -> Value {
        let arguments = ProcessInfo.processInfo.arguments
        guard let broken, broken.turn == 0, let at = arguments.firstIndex(of: "-breaks"), arguments[at + 1] == broken.place else { return read }
        return { core in
            _ = try core.nutrition.recent(max: -1)
            return try read(core)
        }
    }

    /// The photo that a test gives, because a simulator has no camera.
    static var plate: UIImage? { ProcessInfo.processInfo.environment["PLATE"].flatMap(UIImage.init(contentsOfFile:)) }

    /// What waits for somebody who runs the app.
    private static let desk = #""moderator": true, "desk": {"reports": 2, "appeals": 1, "feedback": 2, "products": 2, "mark": "9.3.21.6", "data_bytes": 38500000, "file_bytes": 214000000}"#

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

    /// The same friends as in the Android tests. They were written down on 9 December 2026, so every day moves along to today.
    static func moved(_ file: String, today: Day) -> String {
        let written = Days.shared.of(year: 2026, month: 12, day: 9)
        let late = Int(today.toEpochDays() - written.toEpochDays())
        let text = try! String(contentsOf: Bundle.main.url(forResource: file, withExtension: "json")!, encoding: .utf8)
        return text.replacing(#/(\d{4})-(\d{2})-(\d{2})/#) { found in
            Days.shared.of(year: Int32(found.1)!, month: Int32(found.2)!, day: Int32(found.3)!).shifted(late).iso
        }
    }

    /// A routine that nobody did yet, on one day of the week.
    static func plan(_ core: AppCore, _ name: String, _ exercise: String, weekday: Int) {
        guard let exercise = try? core.training.exercise(id: exercise) else { return }
        let routine = core.training.doNewRoutine(name: name).with(exercises: [core.training.planned(exercise: exercise)])
        core.training.saveRoutine(routine: routine.with(schedule: Schedule(from: core.today.shifted(-9), weekdays: [weekday.boxed], everyDays: nil)))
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
        guard let routine = try? core.training.nextRoutine() else { return }
        let start = core.store.now.at(day: day, minuteOfDay: 18 * 60)
        clock.stopAt(ms: start)
        let workout = core.training.start(routine: routine, name: routine.name)
        clock.stopAt(ms: start + Int64(52 + back % 14) * 60_000)
        let week = (70 - back) / 7
        let base = [60.0, 72.5, 40, 25, 17.5, 12.5, 30, 20]
        let exercises = workout.exercises.enumerated().map { index, exercise in
            exercise.with(sets: exercise.sets.enumerated().map { number, set in
                if set.seconds != nil { return set.with(seconds: .some(30 + week * 3 - number * 5), done: true) }
                return set.with(weightKg: .some(base[index % 8] + Double((week + 1) / 2) * 2.5), reps: .some(10 - number + week % 2), rir: .some(2), done: true)
            })
        }
        _ = core.training.finish(workout: workout.with(exercises: exercises), effort: 7.boxed)
    }

    private static func health(_ core: AppCore, _ today: Day) {
        let clock = core.store.now
        var measurements: [CadansCore.Measurement] = []
        var nights: [SleepNight] = []
        var signals: [SignalReading] = []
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
            let deep = 85 + Int(wave * 9)
            let start = wake - Int64(asleep + 22) * 60_000
            let light = asleep - deep - 101
            nights.append(SleepNight(
                id: "", day: day, startMs: start, endMs: wake, asleepMinutes: Int32(asleep), deepMinutes: deep.boxed,
                remMinutes: 101.boxed, lightMinutes: light.boxed, awakeMinutes: 22.boxed, source: .healthkit, externalId: "n\(back)",
                phases: "L14D\(deep - 47)L22A2R12L30D31L18R22A6L\(light - 172)D16L26R31A3L38R36L24A11", vitals: nil
            ))
            func signal(_ signal: Signal, _ minute: Int, _ value: Double) { signals.append(SignalReading(signal: signal, atMs: start + Int64(minute) * 60_000, value: value)) }
            for minute in stride(from: 0, through: asleep + 22, by: 10) {
                let x = Double(minute)
                signal(.heart, minute, 49 - wave * 2 + 11 * exp(-x / 80) + 2.5 * sin(x / 33) + 6 * pow(x / 460, 4))
            }
            for hour in 1...6 {
                signal(.breathing, hour * 60, 14.4 + wave * 0.3 + Double(hour % 3) * 0.2)
                signal(.oxygen, hour * 60, 96 + Double(hour % 3) - (hour == 4 ? 3 : 0))
                signal(.variability, hour * 60, 60 + wave * 7 + Double(hour))
            }
            signal(.temperature, 200, 34.6 + wave * 0.15 + (back == 0 ? 0.5 : 0))
            if (1...30).contains(back) {
                core.health.saveCheckIn(day: day, energy: (wave > 0.2 ? 4 : 3).boxed, mood: 4.boxed, freshness: (3 + back % 2).boxed, calm: 4.boxed, note: "")
            }
        }
        _ = core.health.import(data: HealthImport(measurements: measurements, nights: nights, activities: [], signals: signals))
        let run = today.shifted(-3)
        let ride = today.shifted(-6)
        _ = core.health.addActivity(type: .running, day: run, startMs: clock.at(day: run, minuteOfDay: 540), minutes: 42, distanceM: 7400.0.boxed, effort: 6.boxed, note: "")
        _ = core.health.addActivity(type: .cycling, day: ride, startMs: clock.at(day: ride, minuteOfDay: 840), minutes: 95, distanceM: 38_200.0.boxed, effort: 5.boxed, note: "")
        // With -gym there are strength trainings too, of which nobody ever knows how far they went.
        if ProcessInfo.processInfo.arguments.contains("-gym") {
            for back in [1, 8, 15, 22, 29] {
                let day = today.shifted(-back)
                _ = core.health.addActivity(type: .gym, day: day, startMs: clock.at(day: day, minuteOfDay: 1110), minutes: Int32(75 - back), distanceM: nil, effort: 7.boxed, note: "")
            }
        }
    }

    /// With -track the run went around a park, with a heart that climbs along. A virtual iPhone has no such thing in Apple Health.
    static func track(_ activity: CadansCore.Activity) -> ActivityTrack? {
        if ProcessInfo.processInfo.arguments.contains("-gym"), activity.type == .gym {
            let count = Int(activity.minutes) * 4
            let beats: [Beat] = (0...count).map { (at: Int) -> Beat in
                let sets: Double = 26 * sin(Double(at) / 7)
                let breath: Double = 8 * sin(Double(at) / 2)
                return Beat(atMs: activity.startMs + Int64(at) * 15_000, beats: Int32(112 + sets + breath))
            }
            return ActivityTrack(route: [], beats: beats, steps: nil, ascentM: nil)
        }
        guard ProcessInfo.processInfo.arguments.contains("-track"), activity.type == .running else { return nil }
        let all = Int(activity.minutes) * 12
        let at = { (index: Int) in activity.startMs + Int64(index) * 5000 }
        let way = (0...all).map { index in
            let turn = Double(index) / Double(all) * 2.15 * .pi
            let far = 1 + 0.22 * sin(3 * turn) + 0.09 * sin(7 * turn)
            return TrackPoint(atMs: at(index), latitude: 50.811 + 0.0088 * far * sin(turn), longitude: 4.376 + 0.0128 * far * cos(turn), altitudeM: (74 + 26 * sin(turn * 1.5)).boxed)
        }
        let beats = stride(from: 0, through: all, by: 3).map { Beat(atMs: at($0), beats: Int32(118 + 44 * Double($0) / Double(all) + 9 * sin(Double($0) / 25))) }
        return ActivityTrack(route: way, beats: beats, steps: 7420.boxed, ascentM: nil)
    }

    private static func food(_ core: AppCore, _ today: Day) {
        let foods = [("havermout", 60.0), ("melk halfvol", 200), ("banaan", 120), ("volkoren brood", 105), ("kipfilet", 150), ("rijst", 180)].compactMap { name, grams in
            (try? core.nutrition.search(text: name))?.first { $0.per100g.amounts.count > 6 }.map { (food: $0, grams: grams) }
        }
        for back in 0...21 {
            for (index, item) in foods.enumerated() where back > 0 || index < 5 {
                _ = core.nutrition.log(food: item.food, grams: item.grams * (1 + Double(back % 4) * 0.1), meal: index < 3 ? .breakfast : index < 5 ? .lunch : .dinner, day: today.shifted(-back))
            }
        }
        _ = core.nutrition.saveRecipe(id: nil, name: "Chicken with rice", ingredients: foods.suffix(2).map { Ingredient(food: $0.food, grams: 700) }, servings: 2, cookedGrams: nil, link: nil)
        core.nutrition.addWater(millilitres: 750, day: today)
    }
}

/// Answers in place of a server: for the pages of who runs the app, for a phone that somebody signs in on for the first time,
/// and with -online for what friends do for each other.
/// What a server allows is tested against a real one.
@objc(SampleServer)
final class SampleServer: URLProtocol {
    private static let answers: [String: Any] = {
        let text = Sample.moved("admin", today: .from(.now))
        return (try? JSONSerialization.jsonObject(with: Data(text.utf8))) as? [String: Any] ?? [:]
    }()

    /// Somebody with data on the server. The right code is 12345678.
    private static let account: [String: Any] = {
        let session: [String: Any] = ["access_token": "t", "refresh_token": "r", "expires_in": 3600, "user": ["id": "me", "email": "anna@example.com"]]
        return [
            "settings": ["external": ["email": true]], "token": session, "verify": session, "otp": [String: Any](), "key_envelope": [["salt": "x", "rounds": 1, "wrapped": "x"]],
            "device": [Any](), "pull_items": [Any](), "push_items": [Any](), "key_open": ["key": String(repeating: "A", count: 43) + "=", "code": "AAAA-BBBB-CCCC"], "media_left": [Any](),
        ]
    }()
    nonisolated(unsafe) private static var opened = false

    private static let friends: [String: Any] = {
        let text = Sample.moved("social", today: .from(.now))
        return (try? JSONSerialization.jsonObject(with: Data(text.utf8))) as? [String: Any] ?? [:]
    }()
    nonisolated(unsafe) private static var nudged: [Any] = []
    /// Whether a code was made. Then somebody uses it at once.
    nonisolated(unsafe) private static var coded = false
    nonisolated(unsafe) private static var closed = false

    /// What Hanne sent: something that everybody has and something that she made.
    private static var routines: [Any] {
        guard !closed else { return [] }
        let own: [String: Any] = ["id": "own:1", "name": "Wall push", "pattern": "Isolation", "level": "Beginner", "equipment": NSNull(), "primary": ["Chest"], "secondary": [String](), "compound": false, "category": "strength", "custom": true]
        let exercises: [[String: Any]] = [["id": "a", "exerciseId": "pushups", "name": "Push-Up", "sets": 4], ["id": "b", "exerciseId": "own:1", "name": "Wall push", "sets": 3]]
        return [["id": 5, "person": "h", "name": "Hanne", "at": "\(Day.from(.now).iso)T07:00:00Z", "body": ["name": "Chest at home", "exercises": exercises, "own": [own]] as [String: Any]] as [String: Any]]
    }

    private static var state: [String: Any] {
        let asking: [Any] = coded ? [["id": "n", "name": "Nora", "state": "asks"]] : []
        return friends.merging(["nudged": nudged, "routines": routines, "friends": (friends["friends"] as? [Any] ?? []) + asking]) { $1 }
    }

    /// What a friend reads and answers. It remembers who was encouraged and what was asked.
    private func social(_ name: String) -> Any? {
        let asked = (try? JSONSerialization.jsonObject(with: Data(sent.utf8))) as? [String: Any]
        switch name {
        case "social_state": return Self.state
        case "challenge_open": return (Self.friends["challenges"] as? [[String: Any]])?.first { $0["id"] as? String == asked?["challenge"] as? String }
        case "challenge_nudge": if let asked { Self.nudged.append(asked) }
        case "product_suggest": return "asked"
        case "friend_code":
            Self.coded = true
            return "ABCDE23456"
        case "news_mark": return "\(Self.coded)\(Self.closed)"
        case "friend_answer": Self.coded = false
        case "routine_close": Self.closed = true
        case "send_feedback": break
        case "products_since", "media_left": return [Any]()
        default: break
        }
        return nil
    }

    private func answer(_ name: String) -> (Int, Any?) {
        if ProcessInfo.processInfo.arguments.contains("-online") { return (200, social(name)) }
        guard ProcessInfo.processInfo.arguments.contains("-newphone") else { return (200, Self.answers[name]) }
        if name == "verify" {
            Self.opened = sent.contains("\"12345678\"")
            if !Self.opened { return (403, ["code": 403, "error_code": "otp_expired", "msg": "Token has expired or is invalid"]) }
        }
        if name == "key_open", !Self.opened { return (200, NSNull()) }
        return (200, Self.account[name] ?? Self.answers[name])
    }

    /// What was asked. On its way through the system a body turns into a stream.
    private var sent: String {
        if let body = request.httpBody { return String(decoding: body, as: UTF8.self) }
        guard let stream = request.httpBodyStream else { return "" }
        stream.open()
        defer { stream.close() }
        var all = Data()
        var part = [UInt8](repeating: 0, count: 4096)
        while case let count = stream.read(&part, maxLength: part.count), count > 0 { all.append(contentsOf: part[..<count]) }
        return String(decoding: all, as: UTF8.self)
    }

    override class func canInit(with _: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let url = request.url else { return }
        let (status, known) = answer(url.lastPathComponent)
        let body = known.flatMap { try? JSONSerialization.data(withJSONObject: $0, options: .fragmentsAllowed) } ?? Data()
        let head = HTTPURLResponse(url: url, statusCode: body.isEmpty ? 204 : status, httpVersion: "HTTP/1.1", headerFields: ["Content-Type": "application/json"])!
        client?.urlProtocol(self, didReceive: head, cacheStoragePolicy: .notAllowed)
        if !body.isEmpty { client?.urlProtocol(self, didLoad: body) }
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}

/// Keeps sample data out of the keychain.
final class MemorySecrets: SecretStore {
    private var values: [String: String] = [:]
    func read(name: String) -> String? { values[name] }
    func write(name: String, value: String?) { values[name] = value }
}
#endif
