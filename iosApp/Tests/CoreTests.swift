@testable import Cadans
import CadansCore
import CoreML
import Vision
import XCTest

/// The Kotlin core as the app uses it on iOS: databases, dates, copies, errors and secrets.
final class CoreTests: XCTestCase {
    /// Wednesday 9 December 2026, 18:20 in Brussels.
    static let moment: Int64 = 1_796_836_800_000

    static func core(filled: Bool = false, catalog: URL = Bundle.main.resourceURL!) -> AppCore {
        let clock = SetClock(zoneId: "Europe/Brussels")
        let core = AppModel.platform(folder: Sample.emptyFolder(), device: "Test", catalog: catalog, secrets: MemorySecrets()).core(clock: clock)
        if filled { Sample.fill(core, clock, now: moment) }
        clock.stopAt(ms: moment)
        return core
    }

    /// An installed app cannot write in its own bundle, which the simulator does not enforce.
    func testFoodAndExercisesOpenFromAReadOnlyFolder() throws {
        let files = FileManager.default
        let folder = Sample.emptyFolder()
        for name in ["generic.db", "off.db"] {
            let copy = folder.appending(path: name)
            try files.copyItem(at: Bundle.main.resourceURL!.appending(path: name), to: copy)
            try files.setAttributes([.posixPermissions: 0o444], ofItemAtPath: copy.path)
        }
        try files.setAttributes([.posixPermissions: 0o555], ofItemAtPath: folder.path)
        defer { try? files.setAttributes([.posixPermissions: 0o755], ofItemAtPath: folder.path) }
        let core = Self.core(catalog: folder)
        XCTAssertFalse(try core.nutrition.search(text: "melk").isEmpty)
        XCTAssertGreaterThan(try core.training.findExercises(text: "", muscle: nil, equipment: nil).count, 2500)
        XCTAssertEqual(try files.contentsOfDirectory(atPath: folder.path).sorted(), ["generic.db", "off.db"])
    }

    /// Screens read away from the main thread, also while somebody asks the coach something or adds a glass of water.
    func testManyThreadsUseTheCoreAtOnce() async {
        let core = Self.core(filled: true)
        await withTaskGroup(of: Bool.self) { group in
            for index in 0..<120 {
                group.addTask {
                    switch index % 6 {
                    case 0: return !core.talk.ask(topic: .eat).lines.isEmpty
                    case 1: return (try? core.talk.analysis())?.isEmpty == false
                    case 2: return (try? core.talk.suggestions())?.isEmpty == false && (try? core.talk.day()) != nil
                    case 3: return !core.talk.ask(typed: "Can I still have a banana?").lines.isEmpty
                    case 4: return (try? core.homeCards(workoutActive: false, coachHasNews: false))?.isEmpty == false
                    default:
                        core.nutrition.addWater(millilitres: 250, day: core.today)
                        return true
                    }
                }
            }
            for await worked in group { XCTAssertTrue(worked) }
        }
        XCTAssertGreaterThanOrEqual(try core.nutrition.water(day: core.today), 20 * 250)
    }

    /// An error of the shared code used to close the app. Now a page can catch it, with its name still known.
    func testAnErrorOfTheSharedCodeCanBeCaught() {
        let core = Self.core(filled: true)
        XCTAssertThrowsError(try core.nutrition.recent(max: -1)) { error in
            guard let fault = error.fromKotlin as? KotlinThrowable else { return XCTFail("\(error)") }
            let trouble = core.troubles.broke(error: fault, place: "food")
            XCTAssertEqual(trouble.what, "IllegalArgumentException")
            XCTAssertEqual(trouble.place, "food")
            XCTAssertFalse(trouble.stopped)
            XCTAssertTrue(trouble.lines.contains { $0.contains("NutritionBook") }, trouble.lines.joined(separator: "\n"))
        }
    }

    /// What the app can still write down when only a signal is left.
    func testTheAppWritesDownWhereItStopped() throws {
        let file = Sample.emptyFolder().appending(path: "stopped.txt")
        defer { Stops.prepare(Stops.file) }
        Stops.prepare(file)
        Stops.at("night")
        Stops.note(SIGTRAP)
        let written = try String(contentsOf: file, encoding: .utf8)
        XCTAssertTrue(written.hasPrefix("signal 05\nplace night\n"), written)
        // The first one is the closest to what happened, so a second one does not take its place.
        Stops.note(SIGABRT)
        XCTAssertEqual(try String(contentsOf: file, encoding: .utf8), written)
        let core = Self.core()
        core.troubles.put(file: written)
        let trouble = try XCTUnwrap(core.troubles.waiting)
        XCTAssertEqual(trouble.what, "SIGTRAP")
        XCTAssertEqual(trouble.place, "night")
        XCTAssertFalse(trouble.lines.isEmpty, written)
        XCTAssertTrue(trouble.about.hasPrefix("Cadans "), trouble.about)
        core.troubles.settle(trouble: trouble)
        XCTAssertNil(core.troubles.waiting)
    }

    func testDataSurvivesClosingTheApp() {
        let folder = Sample.emptyFolder()
        func open() -> AppCore { AppModel.platform(folder: folder, device: "Test", secrets: MemorySecrets()).core() }
        open().profiles.finishOnboarding(answers: Sample.adult)
        XCTAssertEqual(open().profiles.profile()?.trainingDaysPerWeek, 4)
    }

    @MainActor
    func testAutomaticBackupsGoToThePickedFolder() async throws {
        let folder = Sample.emptyFolder()
        try Data("x".utf8).write(to: folder.appending(path: "holiday.jpg"))
        let clock = SetClock(zoneId: "Europe/Brussels")
        clock.stopAt(ms: 1_797_000_000_000)
        let core = AppModel.platform(folder: Sample.emptyFolder(), device: "Test", secrets: MemorySecrets()).core(clock: clock)
        core.profiles.finishOnboarding(answers: Sample.adult)
        let app = AppModel(core: core)
        let token = try XCTUnwrap(PickedFolder(url: folder).token())
        try await core.autoBackup.turnOn(password: "correct horse", folder: token, folderName: "Backups")
        for minute in 1...9 {
            clock.stopAt(ms: 1_797_000_000_000 + Int64(minute) * 60_000)
            let worked = await app.backUp()
            XCTAssertTrue(worked)
        }
        let files = try FileManager.default.contentsOfDirectory(atPath: folder.path).sorted()
        XCTAssertEqual(files.count, 8, files.joined(separator: ", "))
        let newest = try String(contentsOf: folder.appending(path: files[files.count - 2]), encoding: .utf8)
        let other = AppModel.platform(folder: Sample.emptyFolder(), device: "Other", secrets: MemorySecrets()).core()
        let restored = try await other.backup.restore(file: newest, password: "correct horse")
        XCTAssertGreaterThan(restored.added, 0)

        try FileManager.default.removeItem(at: folder)
        let worked = await app.backUp()
        XCTAssertFalse(worked)
        XCTAssertEqual(core.autoBackup.state?.failing, true)
    }

    @MainActor
    func testTheWidgetOpensTheScannerOnlyWhenTheAppIsSetUp() {
        let scan = URL(string: "cadans://scan")!
        let app = AppModel(core: Self.core(filled: true))
        app.open(scan)
        XCTAssertEqual(app.tab, .coach)
        XCTAssertTrue(app.scanning)
        let fresh = AppModel(core: Self.core())
        fresh.open(scan)
        XCTAssertFalse(fresh.scanning)
        XCTAssertEqual(fresh.tab, .today)
    }

    /// The camera of another phone reads what stands on the screen, and opens the page with the code filled in.
    @MainActor
    func testTheCodeOfAFriendGoesFromScreenToPage() throws {
        let code = FriendCode(text: "ABCDE-23456", untilMs: 0)
        let picture = try XCTUnwrap(Squares.picture(of: code.link))
        let large = UIGraphicsImageRenderer(size: CGSize(width: 600, height: 600)).image { canvas in
            UIColor.white.setFill()
            canvas.fill(CGRect(x: 0, y: 0, width: 600, height: 600))
            canvas.cgContext.interpolationQuality = .none
            UIImage(cgImage: picture).draw(in: CGRect(x: 60, y: 60, width: 480, height: 480))
        }
        let reader = try XCTUnwrap(CIDetector(ofType: CIDetectorTypeQRCode, context: nil, options: [CIDetectorAccuracy: CIDetectorAccuracyHigh]))
        let read = try reader.features(in: CIImage(cgImage: XCTUnwrap(large.cgImage))).compactMap { ($0 as? CIQRCodeFeature)?.messageString }
        XCTAssertEqual(read, ["cadans://friend?code=ABCDE-23456"])
        let app = AppModel(core: Self.core(filled: true))
        try app.open(XCTUnwrap(URL(string: XCTUnwrap(read.first))))
        XCTAssertEqual(app.wanted, [.friends, .addFriend("ABCDE-23456")])
        app.wanted = []
        app.open(URL(string: "cadans://friend?code=nothing")!)
        XCTAssertEqual(app.wanted, [.friends, .addFriend(nil)])
    }

    func testHealthDataStaysOutOfTheBackupsOfThePhone() throws {
        XCTAssertEqual(try AppModel.dataFolder().resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup, true)
    }

    @MainActor
    func testSiriAnswersWithTheLockOnUnlessSomebodyChoseOtherwise() async {
        let defaults = UserDefaults(suiteName: UUID().uuidString)!
        var hasCode = true
        let lock = AppLock(defaults: defaults, hasCode: { hasCode }, prove: { _ in true })
        lock.siriAnswers = false
        XCTAssertFalse(lock.silencesSiri, "there is no lock yet")
        lock.siriAnswers = true
        await lock.turnOn("")
        XCTAssertTrue(lock.on)
        XCTAssertFalse(lock.silencesSiri)
        lock.siriAnswers = false
        XCTAssertTrue(lock.silencesSiri)
        XCTAssertTrue(AppLock(defaults: defaults, hasCode: { true }, prove: { _ in true }).silencesSiri, "the choice is kept")
        hasCode = false
        XCTAssertFalse(lock.silencesSiri)
    }

    @MainActor
    func testTheLockAsksOnlyAfterARealAbsence() async {
        let defaults = UserDefaults(suiteName: UUID().uuidString)!
        var hasCode = true
        var isOwner = false
        let lock = AppLock(defaults: defaults, hasCode: { hasCode }, prove: { _ in isOwner })
        XCTAssertFalse(lock.locked)
        await lock.turnOn("")
        XCTAssertFalse(lock.on)
        isOwner = true
        await lock.turnOn("")
        XCTAssertTrue(lock.on)
        XCTAssertFalse(lock.returned(duringWorkout: false))

        let start = ContinuousClock.now
        lock.left(at: start)
        XCTAssertFalse(lock.returned(duringWorkout: false, at: start + .seconds(59)))
        lock.left(at: start)
        XCTAssertFalse(lock.returned(duringWorkout: true, at: start + .seconds(600)))
        lock.left(at: start)
        XCTAssertTrue(lock.returned(duringWorkout: false, at: start + .seconds(60)))
        isOwner = false
        await lock.unlock("")
        XCTAssertTrue(lock.locked)
        XCTAssertTrue(AppLock(defaults: defaults, hasCode: { true }, prove: { _ in false }).locked)
        // Without a code on the phone the app could never be opened again.
        hasCode = false
        lock.left(at: start)
        XCTAssertFalse(lock.returned(duringWorkout: false, at: start + .seconds(600)))
        XCTAssertFalse(lock.locked)
    }

    /// The same photo and joints as in the test on Android.
    func testItFindsTheShouldersInAPhoto() throws {
        let url = try XCTUnwrap(Bundle(for: CoreTests.self).url(forResource: "portrait", withExtension: "jpg"))
        let body: PoseReader.Body?
        do { body = try PoseReader.read(VNImageRequestHandler(url: url), width: 512, height: 512) } catch { throw XCTSkip("Vision does not work in this simulator: \(error)") }
        let found = try XCTUnwrap(body)
        for (name, joint, x, y) in [("left", found.left.shoulder, 301.0, 248.0), ("right", found.right.shoulder, 115.0, 224.0)] {
            XCTAssertLessThan(hypot(joint.x - x, joint.y - y) / 512, 0.08, "The \(name) shoulder is at \(joint.x), \(joint.y)")
            XCTAssertGreaterThan(joint.confidence, 0.5)
        }
    }

    /// The same photo and numbers as in the test on Android. What the models say has to be what they said where they were measured.
    func testThePhoneSeesOnAPlateWhatWasMeasured() throws {
        let bundle = Bundle(for: CoreTests.self)
        let photo = try XCTUnwrap(UIImage(contentsOfFile: try XCTUnwrap(bundle.path(forResource: "plate", ofType: "jpg")))?.cgImage)
        let lines = try String(contentsOf: XCTUnwrap(bundle.url(forResource: "plate", withExtension: "txt")), encoding: .utf8).split(separator: "\n").map { $0.split(separator: "|").map(String.init) }
        let foods = Self.core().nutrition.plateFoods()
        let start = Date.now
        let numbers = try PlateLooker.numbers(photo)
        print("PLATE \(Date.now.timeIntervalSince(start)) s for a photo")
        let expected = lines.filter { $0[0] == "chance" }.compactMap { Double($0[2]) }
        XCTAssertEqual(expected.count, foods.count)
        XCTAssertEqual(Int(numbers.present.size), foods.count)
        for (index, chance) in expected.enumerated() {
            let found = 1 / (1 + exp(-Double(numbers.present.get(index: Int32(index)))))
            XCTAssertEqual(found, chance, accuracy: 0.15, foods[index].food.name)
        }
        let plate = Dictionary(uniqueKeysWithValues: lines.filter { $0[0] == "plate" }.map { ($0[1], Double($0[2]) ?? 0) })
        let items = PlateReader.shared.read(numbers: numbers, foods: foods, shot: PlateShot(size: .normal, tilt: 0, way: .pi / 2, edges: PlateEdges.companion.whole))
        XCTAssertEqual(Set(items.map(\.food.name)), Set(plate.keys))
        let said = try Self.said(photo)
        for item in items { XCTAssertEqual(item.grams, plate[item.food.name] ?? 0, accuracy: (plate[item.food.name] ?? 0) * 0.2, "\(item.food.name). \(said)") }
    }

    /// How large everything is that goes from one model to the other, to find out where a phone starts to count differently.
    private static func said(_ photo: CGImage) throws -> String {
        func size(_ numbers: [Float]) -> String { String(format: "%.3f", numbers.reduce(0) { $0 + Double($1) * Double($1) }.squareRoot()) }
        let pixels = try PlateLooker.pixels(photo)
        let seen = try PlateLooker.run("PlateEyes", ["image": MLFeatureValue(shapedArray: pixels)])
        let found = try PlateLooker.run("PlateFood", ["tokens": try PlateLooker.value(seen, "tokens"), "pool": try PlateLooker.value(seen, "pool")])
        var parts = ["pixels \(size(pixels.scalars))"]
        func add(_ from: MLFeatureProvider, _ names: [String]) throws {
            for name in names {
                let numbers = try PlateLooker.value(from, name).shapedArrayValue(of: Float.self)?.scalars ?? []
                parts.append("\(name) \(size(numbers))")
            }
        }
        try add(seen, ["tokens", "pool"])
        try add(found, ["present", "here", "weight", "middle", "food", "mass", "rich"])
        return parts.joined(separator: " ")
    }

    func testDaysGoToSwiftAndBack() {
        for iso in ["2026-01-01", "2026-03-29", "2026-10-25", "2028-02-29", "2026-12-31"] {
            let day = Days.shared.parse(iso: iso)
            XCTAssertEqual(Day.from(day.date).iso, iso)
            XCTAssertEqual(day.shifted(1).shifted(-1), day)
        }
    }

    func testCopiesCanEmptyAValueAndLeaveTheRest() {
        let core = Self.core()
        let set = core.training.doNewSet(after: nil).with(weightKg: .some(80), reps: .some(5), done: true)
        XCTAssertEqual(set.weightKg?.doubleValue, 80)
        let emptied = set.with(weightKg: .some(nil))
        XCTAssertNil(emptied.weightKg)
        XCTAssertEqual(emptied.reps?.intValue, 5)
        XCTAssertTrue(emptied.done)
        XCTAssertEqual(emptied.id, set.id)
    }

    func testAProgrammeStartsStaysAndStops() throws {
        let goals = Self.core().training.goals
        XCTAssertNil(try goals.progress())
        let proposal = goals.propose(aim: .plank, exercise: nil, able: KotlinDouble(value: 45), target: KotlinDouble(value: 120), days: goals.days(aim: .plank))
        goals.start(proposal: try XCTUnwrap(proposal.programme))
        let progress = try XCTUnwrap(try goals.progress())
        XCTAssertEqual(progress.programme.target, 120)
        XCTAssertFalse(progress.reached)
        goals.stop()
        XCTAssertNil(try goals.progress())
    }

    func testBackupComesBackAndTellsWhatIsWrong() async throws {
        let core = Self.core()
        core.profiles.finishOnboarding(answers: Sample.adult)
        let file = try await core.backup.create(password: "a long password")
        XCTAssertFalse(file.contains("1994-05-17"))
        let other = Self.core()
        let result = try await other.backup.restore(file: file, password: "a long password")
        XCTAssertGreaterThan(result.added, 0)
        XCTAssertEqual(other.profiles.profile()?.birthDate.iso, "1994-05-17")
        do {
            _ = try await other.backup.restore(file: file, password: "something else")
            XCTFail("A wrong password must not open a backup")
        } catch { XCTAssertTrue(error.fromKotlin is WrongSecretException, "\(error)") }
        do {
            _ = try await other.backup.restore(file: "hello", password: "a long password")
            XCTFail("Any text must not count as a backup")
        } catch { XCTAssertTrue(error.fromKotlin is NotABackupException, "\(error)") }
    }

    func testEveryTextExistsInEveryLanguage() {
        for language in Texts.companion.SUPPORTED {
            let t = Texts(language: language, now: SetClock(zoneId: "Europe/Brussels"))
            for key in T.entries { XCTAssertFalse(t[key].isEmpty, "\(key.name) in \(language)") }
            for permission in CoachPermission.entries { XCTAssertFalse(t.name(value: permission).isEmpty) }
        }
    }

    func testTheKeychainKeepsAndForgets() {
        let keychain = Keychain()
        keychain.write(name: "test", value: "first")
        keychain.write(name: "test", value: "second")
        XCTAssertEqual(keychain.read(name: "test"), "second")
        keychain.write(name: "test", value: nil)
        XCTAssertNil(keychain.read(name: "test"))
    }

    func testCoachAnswersSiri() async throws {
        let app = await AppModel.opened.value
        let answer = await Aloud.answer(app) { $0.say(topic: .today) }
        XCTAssertFalse(answer.isEmpty)
        XCTAssertFalse(answer.contains("\n"))
        XCTAssertLessThanOrEqual(CoachShortcuts.appShortcuts.count, 10)
        // Every sentence reached the app in every language. The build copies the files, and only the app shows whether they are read.
        for language in ["en", "nl", "fr", "de"] {
            let url = try XCTUnwrap(Bundle.main.url(forResource: "AppShortcuts", withExtension: "strings", subdirectory: nil, localization: language))
            let sentences = try XCTUnwrap(NSDictionary(contentsOf: url) as? [String: String])
            XCTAssertGreaterThan(sentences.count, 130, language)
            XCTAssertTrue(sentences.values.allSatisfy { $0.contains("${applicationName}") }, language)
        }
        // The questions that share one shortcut: each has its words in the language of the phone, and Coach knows what is meant.
        XCTAssertGreaterThan(CoachQuestion.allCases.count, 40)
        let unknown = await MainActor.run { app.t[.aloudUnknown] }
        for question in CoachQuestion.allCases {
            XCTAssertFalse(question.asked.hasPrefix("SiriAsk"), question.rawValue)
            let answer = await Aloud.answer(app) { $0.say(typed: question.asked) }
            XCTAssertFalse(answer.isEmpty || answer == unknown, question.asked)
        }
        let names = Bundle.main.object(forInfoDictionaryKey: "INAlternativeAppNames") as? [[String: String]]
        XCTAssertEqual(names?.first?["INAlternativeAppName"], "Coach")
    }
}
