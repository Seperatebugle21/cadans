@testable import Cadans
import AVFoundation
import CadansCore
import HealthKit
import ImageIO
import SwiftUI
import UserNotifications
import XCTest

final class PlatformTests: XCTestCase {
    private let night = Date(timeIntervalSince1970: 1_796_770_800) // 9 December 2026, 00:00 in Brussels

    private func piece(_ stage: SleepNights.Stage, from: Double, to: Double, device: String = "watch") -> SleepNights.Piece {
        SleepNights.Piece(stage: stage, start: night.addingTimeInterval(from * 3600), end: night.addingTimeInterval(to * 3600), device: device, id: UUID().uuidString)
    }

    func testSleepPiecesBecomeOneNight() throws {
        let nights = SleepNights.join([
            piece(.core, from: -1, to: 1), piece(.deep, from: 1, to: 2.5), piece(.awake, from: 2.5, to: 2.75), piece(.rem, from: 2.75, to: 4), piece(.core, from: 4, to: 6.5),
            piece(.inBed, from: -1.5, to: 7, device: "phone"),
        ], core: CoreTests.core())
        let result = try XCTUnwrap(nights.first)
        XCTAssertEqual(nights.count, 1)
        XCTAssertEqual(result.day.iso, "2026-12-09")
        XCTAssertEqual(result.asleepMinutes, 435)
        XCTAssertEqual(result.deepMinutes?.intValue, 90)
        XCTAssertEqual(result.remMinutes?.intValue, 75)
        XCTAssertEqual(result.awakeMinutes?.intValue, 15)
        XCTAssertEqual(result.phases, "L120D90A15R75L150")
    }

    func testWhatTheWatchMeasuredBelongsToItsNight() throws {
        let core = CoreTests.core()
        let nights = SleepNights.join([piece(.core, from: -1, to: 1), piece(.deep, from: 1, to: 2.5), piece(.core, from: 2.5, to: 6.5)], core: core)
        let start = try XCTUnwrap(nights.first).startMs
        let signals = [(Signal.heart, 60, 52.0), (.breathing, 90, 14.5), (.oxygen, 90, 97), (.temperature, 200, 34.8), (.heart, 700, 90)]
            .map { SignalReading(signal: $0.0, atMs: start + Int64($0.1) * 60_000, value: $0.2) }
        _ = core.health.import(data: HealthImport(measurements: [], nights: nights, activities: [], signals: signals))
        let report = try XCTUnwrap(try core.health.nightReport(day: nights[0].day))
        XCTAssertEqual(report.spans.map(\.phase), [.light, .deep, .light])
        XCTAssertEqual(report.vitals.map(\.vital), [.heartaverage, .heartlow, .breathing, .oxygen, .temperature])
        XCTAssertEqual(report.vitals.first?.value, 52)
        XCTAssertEqual(core.texts().about(part: report.parts[0]).isEmpty, false)
    }

    func testNobodyWaitsForeverForAppleHealth() async throws {
        let answer = try await inTime("quick", seconds: 5) { 7 }
        XCTAssertEqual(answer, 7)
        let before = Date.now
        do {
            try await inTime("never", seconds: 0.2) { try await Task.sleep(for: .seconds(60)) }
            XCTFail("It did not stop")
        } catch { XCTAssertEqual((error as? NoAnswer)?.to, "never") }
        XCTAssertLessThan(Date.now.timeIntervalSince(before), 30)
    }

    @MainActor
    func testTheButtonStopsWaitingWhenAppleHealthIsSilent() async {
        let app = AppModel(core: CoreTests.core())
        let before = app.healthConnected
        defer { app.healthConnected = before }
        let failed = app.t[.healthFailed]
        // The page of Apple Health stays away, and comes much later.
        let (answer, giveAnswer) = AsyncStream.makeStream(of: Void.self)
        let late = HealthQuestion(patience: 0.2, ask: { for await _ in answer { return } }, load: { _, _ in 3 })
        let reading = Task { await late.read(app, all: true) { "\($0) new" } }
        await wait { late.message == failed && !late.busy }
        giveAnswer.yield()
        await reading.value
        XCTAssertEqual(late.message, "3 new")
        XCTAssertFalse(late.busy)

        // Somebody reads the page at leisure. Only once it is gone, the time runs.
        let page = Page()
        let (choice, choose) = AsyncStream.makeStream(of: Void.self)
        let slow = HealthQuestion(patience: 0.5, ask: {
            await page.show(true)
            for await _ in choice { return }
        }, load: { _, _ in 5 }, pages: { page.open ? 1 : 0 })
        let choosing = Task { await slow.read(app, all: true) { "\($0) new" } }
        try? await Task.sleep(for: .seconds(2))
        XCTAssertTrue(slow.busy)
        XCTAssertNil(slow.message)
        page.show(false)
        await wait { slow.message == failed && !slow.busy }
        choose.yield()
        await choosing.value
        XCTAssertEqual(slow.message, "5 new")

        // The page came, but reading gives no answer.
        let silent = HealthQuestion(ask: {}, load: { _, _ in throw NoAnswer(to: "steps") })
        await silent.read(app, all: true) { _ in nil }
        XCTAssertEqual(silent.message, failed)
        XCTAssertFalse(silent.busy)
    }

    @MainActor
    private final class Page {
        private(set) var open = false
        func show(_ open: Bool) { self.open = open }
    }

    @MainActor
    private func wait(until ready: () -> Bool) async {
        for _ in 0..<600 where !ready() { try? await Task.sleep(for: .milliseconds(50)) }
        XCTAssertTrue(ready(), "It did not come")
    }

    func testTheSharedPlaceIsReadFromTheSignature() throws {
        let rights = "<key>com.apple.security.application-groups</key><array><string>group.app.cadans.AB12</string></array><key>keychain-access-groups</key><array><string>AB12.*</string></array>"
        let head = "<?xml version=\"1.0\"?><plist version=\"1.0\"><dict>"
        let profile = Data([0x30, 0x82, 0xFF]) + Data((head + "<key>Entitlements</key><dict>\(rights)</dict></dict></plist>").utf8) + Data([0x00, 0xA0])
        XCTAssertEqual(SharedPlace.rights(inProfile: profile)["com.apple.security.application-groups"] as? [String], ["group.app.cadans.AB12"])
        XCTAssertTrue(SharedPlace.rights(inProfile: Data("nothing here".utf8)).isEmpty)

        // A program with only what matters here: its head, where the signature stands, and in that signature the rights.
        func words(_ all: [UInt32], big: Bool) -> Data { all.reduce(into: Data()) { data, word in withUnsafeBytes(of: big ? word.bigEndian : word.littleEndian) { data.append(contentsOf: $0) } } }
        let list = Data((head + rights + "</dict></plist>").utf8)
        let signature = words([0xFADE_0CC0, UInt32(28 + list.count), 1, 5, 20, 0xFADE_7171, UInt32(8 + list.count)], big: true) + list
        let program = words([0xFEED_FACF, 0x0100_000C, 0, 2, 1, 16, 0, 0, 0x1D, 16, 48, UInt32(signature.count)], big: false) + signature
        XCTAssertEqual(SharedPlace.rights(inProgram: program)["keychain-access-groups"] as? [String], ["AB12.*"])
        XCTAssertTrue(SharedPlace.rights(inProgram: program.dropLast(30)).isEmpty)
        XCTAssertTrue(SharedPlace.rights(inProgram: Data("#!/bin/sh".utf8)).isEmpty)
    }

    func testWhatTheAppLeavesForTheWidgetsCanBeReadBack() throws {
        try XCTSkipIf(SharedPlace.count == 0, "This build has no signature")
        defer { _ = Snapshot.write(nil) }
        _ = Snapshot.write(nil)
        XCTAssertNil(Snapshot.read())
        var snapshot = try XCTUnwrap(try Snapshot.make(CoreTests.core(filled: true)))
        XCTAssertTrue(Snapshot.write(snapshot))
        XCTAssertEqual(Snapshot.read(), snapshot)
        snapshot.food.energy += 100
        XCTAssertTrue(Snapshot.write(snapshot))
        XCTAssertEqual(Snapshot.read(), snapshot)
    }

    func testOwnWorkoutsDoNotComeBackFromHealth() {
        XCTAssertTrue(HealthReader.isOurs([WorkoutRecorder.mark: "a"]))
        XCTAssertFalse(HealthReader.isOurs(["HKIndoorWorkout": true]))
        XCTAssertFalse(HealthReader.isOurs(nil))
    }

    /// They are kept here already, and the list of activities shows both.
    func testOwnWorkoutsStandBetweenTheActivities() throws {
        let core = CoreTests.core(filled: true)
        let all = try core.movements(until: core.today, days: 366)
        XCTAssertTrue(all.contains { $0.workout != nil })
        XCTAssertTrue(all.contains { $0.activity?.type == .running })
        XCTAssertEqual(all.map(\.startMs), all.map(\.startMs).sorted(by: >))
        let workout = try XCTUnwrap(all.compactMap(\.workout).first)
        XCTAssertTrue(core.texts().facts(workout: workout).contains(" · "))
    }

    /// The app remembers when it read, also after it was closed, and does not ask again right away.
    @MainActor
    func testReadingHealthWaitsUntilSomebodyConnectsIt() async {
        let app = AppModel(core: CoreTests.core())
        let before = app.healthConnected
        defer { app.healthConnected = before }
        app.healthConnected = false
        let read = app.healthRead
        await app.refreshHealth()
        await app.refreshInBackground()
        XCTAssertEqual(app.healthRead, read)
    }

    /// A copy that forgets a field would turn seconds back into repetitions.
    func testCopiesKeepHowAnExerciseIsCounted() throws {
        let core = CoreTests.core(filled: true)
        let plank = try XCTUnwrap(try core.training.exercise(id: "plank"))
        XCTAssertTrue(plank.timed)
        let planned = core.training.planned(exercise: plank)
        XCTAssertEqual(planned.with(sets: 5).timed?.boolValue, true)
        XCTAssertEqual(core.texts().plan(exercise: planned.with(reps: RepRange(low: 20, high: 40))), "3 × 20–40 s")
        let entry = core.training.added(exercise: plank)
        XCTAssertEqual(entry.with(sets: entry.sets).timed?.boolValue, true)
        XCTAssertNil(core.training.counted(entry: entry, timed: false).sets.first?.seconds)
    }

    func testTwoDevicesDoNotAddUp() throws {
        let nights = SleepNights.join([piece(.unspecified, from: -1, to: 7.5, device: "phone"), piece(.core, from: 0, to: 5, device: "watch"), piece(.deep, from: 5, to: 6, device: "watch")], core: CoreTests.core())
        XCTAssertEqual(nights.count, 1)
        XCTAssertEqual(nights.first?.asleepMinutes, 360)
    }

    func testANapIsNoNight() {
        XCTAssertTrue(SleepNights.join([piece(.unspecified, from: 14, to: 14.5)], core: CoreTests.core()).isEmpty)
        let two = SleepNights.join([piece(.unspecified, from: 0, to: 7), piece(.unspecified, from: 13, to: 14.5)], core: CoreTests.core())
        XCTAssertEqual(two.map(\.asleepMinutes), [420])
    }

    func testStagesStayUnknownWithoutAWatch() {
        let nights = SleepNights.join([piece(.unspecified, from: 0, to: 7)], core: CoreTests.core())
        XCTAssertNil(nights.first?.deepMinutes)
        XCTAssertNil(nights.first?.remMinutes)
        XCTAssertNil(nights.first?.phases)
    }

    func testWorkoutTypes() {
        XCTAssertEqual(HealthReader.type(.running), .running)
        XCTAssertEqual(HealthReader.type(.functionalStrengthTraining), .gym)
        XCTAssertEqual(HealthReader.type(.archery), .other)
    }

    func testRemindersAreOnlyPlannedWhenSwitchedOnAndUseful() throws {
        let core = CoreTests.core(filled: true)
        let now = Date(ms: CoreTests.moment)
        XCTAssertTrue(try Reminders.plan(core, now: now).isEmpty)
        core.reminders.set(kind: .bedtime, minuteOfDay: 1320.boxed)
        let planned = try Reminders.plan(core, now: now)
        XCTAssertTrue((Reminders.daysAhead - 1...Reminders.daysAhead).contains(planned.count), "\(planned.count)")
        XCTAssertEqual(Set(planned.map(\.identifier)).count, planned.count)
        XCTAssertTrue(planned.allSatisfy { !$0.content.title.isEmpty && ($0.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() != nil || $0.trigger != nil })
        core.reminders.set(kind: .bedtime, minuteOfDay: nil)
        core.reminders.set(kind: .week, minuteOfDay: 1140.boxed)
        let sundays = try Reminders.plan(core, now: now).compactMap { ($0.trigger as? UNCalendarNotificationTrigger)?.dateComponents }
        XCTAssertTrue((1...2).contains(sundays.count))
        XCTAssertTrue(sundays.allSatisfy { Calendar.gregorian.component(.weekday, from: Calendar.gregorian.date(from: $0)!) == 1 })
    }

    func testTheTrainingReminderNamesWhatIsStillOpen() throws {
        let core = CoreTests.core(filled: true)
        let now = Date(ms: CoreTests.moment)
        core.reminders.set(kind: .training, minuteOfDay: 1439.boxed)
        let routine = try XCTUnwrap(try core.training.nextRoutine())
        core.training.saveRoutine(routine: routine.with(schedule: core.training.schedule(repeat: .every)))
        func planned() throws -> [UNNotificationRequest] { try Reminders.plan(core, now: now) }
        let all = try planned()
        XCTAssertEqual(all.map(\.identifier), (0..<3).map { "reminder-\(Reminder.training.name)-\($0)" }, "It waits until it is done, and is brought up on three days at most")
        XCTAssertTrue(all.allSatisfy { $0.content.body.contains(routine.name) }, all.first?.content.body ?? "")
        XCTAssertTrue(all.contains { $0.identifier.hasSuffix("-0") })
        core.training.skip(routineId: routine.id, day: core.today)
        XCTAssertEqual(try planned().compactMap { $0.identifier.split(separator: "-").last }, ["2", "3", "4"], "Whoever skips is not reminded until it is planned again")
        core.training.unskip(routineId: routine.id, day: core.today)
        XCTAssertTrue(try planned().contains { $0.identifier.hasSuffix("-0") })
    }

    func testTheModelOnThePhoneGetsTheFactsAndTheLimits() {
        let rules = PhoneModel.rules("- Sleep: 7 h", Locale(identifier: "nl_BE"))
        for part in ["You MUST respond in Dutch", "nl_BE", "- Sleep: 7 h", "ask a doctor", "Never advise eating less"] { XCTAssertTrue(rules.contains(part), part) }
    }

    func testWidgetsShowTodayAndNothingWithoutAProfile() throws {
        XCTAssertNil(try Snapshot.make(CoreTests.core()))
        let snapshot = try XCTUnwrap(try Snapshot.make(CoreTests.core(filled: true)))
        XCTAssertGreaterThan(snapshot.food.energy, 500)
        XCTAssertNotNil(snapshot.food.goal)
        XCTAssertEqual(snapshot.training.minutes.count, 7)
        XCTAssertEqual(snapshot.training.letters.count, 7)
        XCTAssertFalse(snapshot.training.name.isEmpty)
        let days = try XCTUnwrap(snapshot.days)
        XCTAssertEqual(days.count, 7, "A widget cannot ask the app what tomorrow brings")
        // The clock of this test stands still, so today is the day of the snapshot. The widget looks up each day by its date.
        for (index, glance) in days.enumerated() {
            let day = try XCTUnwrap(Calendar.current.date(byAdding: .day, value: index, to: snapshot.day))
            XCTAssertTrue(Calendar.current.isDate(glance.day, inSameDayAs: day), "Day \(index)")
        }
        XCTAssertTrue(days.allSatisfy { !$0.title.isEmpty && !$0.lines.isEmpty && $0.lines.allSatisfy { !$0.text.isEmpty && UIImage(systemName: $0.symbol) != nil } })
        XCTAssertEqual(try JSONDecoder().decode(Snapshot.self, from: JSONEncoder().encode(snapshot)), snapshot)
    }

    func testWhatAnOlderVersionWroteForTheWidgetsCanStillBeRead() throws {
        let snapshot = try XCTUnwrap(try Snapshot.make(CoreTests.core(filled: true)))
        var old = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(snapshot)) as? [String: Any])
        old["days"] = nil
        let read = try JSONDecoder().decode(Snapshot.self, from: JSONSerialization.data(withJSONObject: old))
        XCTAssertNil(read.days)
        XCTAssertEqual(read.food, snapshot.food)
    }

    func testTicksAreRoundAndCoverTheData() {
        // The rule itself is tested with the shared code. This is how the charts here use it.
        let t = Texts(language: "en", now: SetClock(zoneId: "Europe/Brussels"))
        func lines(_ scale: ChartScale, _ low: Double, _ high: Double, _ format: (Double) -> String) -> [String] {
            scale.ticks(low: low, high: high).map { scale.label(value: $0.doubleValue, text: format($0.doubleValue)) }
        }
        XCTAssertEqual(lines(.whole, 0, 2300) { t.kcal(value: $0) }, ["0", "1,000", "2,000", "3,000"])
        XCTAssertEqual(lines(.tenths, 71.2, 78.9) { t.kg(value: $0) }, ["70", "75", "80"])
        XCTAssertEqual(lines(.minutes, 0, 195) { t.duration(minutes: Int32($0.rounded())) }, ["0", "2 h", "4 h"])
        XCTAssertEqual(lines(.hours, 0, 8) { t.duration(minutes: Int32(($0 * 60).rounded())) }, ["0", "3 h", "6 h", "9 h"])
    }

    private func file(_ name: String) throws -> URL {
        let parts = name.split(separator: ".").map(String.init)
        return try XCTUnwrap(Bundle(for: PlatformTests.self).url(forResource: parts[0], withExtension: parts[1]))
    }

    /// A drawn label, read with the real text recognition of iOS.
    private func label(_ rows: [String]) -> UIImage {
        let size = CGSize(width: 1400, height: 140 + 90 * rows.count)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { canvas in
            UIColor.white.setFill()
            canvas.fill(CGRect(origin: .zero, size: size))
            for (row, text) in rows.enumerated() {
                for (column, words) in text.split(separator: "|").enumerated() {
                    (String(words) as NSString).draw(at: CGPoint(x: [60, 760, 1130][column], y: 80 + 90 * row), withAttributes: [.font: UIFont.systemFont(ofSize: 44), .foregroundColor: UIColor.black])
                }
            }
        }
    }

    func testALabelIsReadWhateverWayItIsHeld() throws {
        let picture = try XCTUnwrap(label([
            "Voedingswaarde|per 100 g|per 45 g", "Energie|1550 kJ / 368 kcal|166 kcal", "Vetten|6,2 g|2,8 g", "waarvan verzadigde vetzuren|1,1 g|0,5 g",
            "Koolhydraten|62 g|28 g", "waarvan suikers|15 g|6,8 g", "Vezels|9,4 g|4,2 g", "Eiwitten|11 g|5,0 g", "Zout|0,05 g|0,02 g",
        ]).jpegData(compressionQuality: 0.95))
        let upright = try LabelReader.read(picture)
        XCTAssertTrue(upright.sure)
        for (nutrient, amount) in [(Nutrient.energy, 368.0), (.fat, 6.2), (.saturatedfat, 1.1), (.carbs, 62), (.sugar, 15), (.fiber, 9.4), (.protein, 11), (.sodium, 20)] {
            XCTAssertEqual(try XCTUnwrap(upright.per100g[nutrient], nutrient.name), amount, accuracy: 0.01, nutrient.name)
        }
        let flat = try XCTUnwrap(UIImage(data: picture)?.cgImage)
        let turned = UIGraphicsImageRenderer(size: CGSize(width: flat.height, height: flat.width), format: { $0.scale = 1; return $0 }(UIGraphicsImageRendererFormat())).image { canvas in
            canvas.cgContext.translateBy(x: CGFloat(flat.height), y: 0)
            canvas.cgContext.rotate(by: .pi / 2)
            UIImage(cgImage: flat).draw(at: .zero)
        }
        let sideways = try LabelReader.read(XCTUnwrap(turned.cgImage))
        XCTAssertTrue(sideways.sure)
        XCTAssertEqual(sideways.per100g[.energy], 368)
    }

    /// A label that is written as a text, in two languages, with the lines in another order.
    func testALabelThatIsWrittenAsATextIsRead() throws {
        let read = try LabelReader.read(XCTUnwrap(label([
            "Gemiddelde voedingswaarde per 100 g - Valeur nutritive par 100 g:", "Eiwitten / Protéines: 11 g - Koolhydraten / Glucides: 62 g -",
            "waarvan suikers / dont sucres: 15 g - Vezels / Fibres: 9,4 g -", "Zout / Sel: 0,05 g - Vetten / Lipides: 6,2 g - waarvan", "verzadigd / dont saturés: 1,1 g - Energie: 1550 kJ / 368 kcal.",
        ]).jpegData(compressionQuality: 0.95)))
        XCTAssertTrue(read.sure)
        for (nutrient, amount) in [(Nutrient.energy, 368.0), (.fat, 6.2), (.saturatedfat, 1.1), (.carbs, 62), (.sugar, 15), (.fiber, 9.4), (.protein, 11), (.sodium, 20)] {
            XCTAssertEqual(try XCTUnwrap(read.per100g[nutrient], nutrient.name), amount, accuracy: 0.01, nutrient.name)
        }
    }

    func testAPhotoWithoutALabelGivesNothing() throws {
        XCTAssertFalse(try LabelReader.read(XCTUnwrap(label(["Bakkerij De Molen"]).jpegData(compressionQuality: 0.9))).found)
        XCTAssertThrowsError(try LabelReader.read(Data("no picture".utf8)))
    }

    func testAPhotoStandsUprightAndForgetsWhereItWasMade() throws {
        func facts(_ data: Data) throws -> [CFString: Any] {
            let source = try XCTUnwrap(CGImageSourceCreateWithData(data as CFData, nil))
            return try XCTUnwrap(CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any])
        }
        let original = try Data(contentsOf: file("located.jpg"))
        XCTAssertNotNil(try facts(original)[kCGImagePropertyGPSDictionary])
        let made = try MediaPrep.photo(original)
        XCTAssertEqual([Int(made.file.width), Int(made.file.height)], [1200, Int(MediaFile.companion.LONGEST_SIDE)])
        XCTAssertFalse(made.file.video)
        let after = try facts(made.file.asData())
        XCTAssertNil(after[kCGImagePropertyGPSDictionary])
        XCTAssertNil((after[kCGImagePropertyTIFFDictionary] as? [CFString: Any])?[kCGImagePropertyTIFFMake])
    }

    func testAVideoBecomesSmallerAndForgetsWhereItWasMade() async throws {
        let made = try await MediaPrep.video(file("located.mp4")).file
        XCTAssertTrue(made.video)
        XCTAssertEqual(min(made.width, made.height), 720)
        XCTAssertGreaterThan(made.height, made.width)
        let data = made.asData()
        for secret in ["50.85", "secret"] { XCTAssertNil(data.range(of: Data(secret.utf8)), secret) }
        let copy = FileManager.default.temporaryDirectory.appending(path: "\(UUID().uuidString).mp4")
        defer { try? FileManager.default.removeItem(at: copy) }
        try data.write(to: copy)
        let asset = AVURLAsset(url: copy)
        let place = try await MediaPrep.tellsWhere(asset)
        let sound = try await asset.loadTracks(withMediaType: .audio)
        let length = try await asset.load(.duration).seconds
        XCTAssertFalse(place)
        XCTAssertEqual(sound.count, 1)
        XCTAssertEqual(length, 2, accuracy: 0.3)
    }

    func testALongVideoIsRefused() async throws {
        do {
            _ = try await MediaPrep.video(file("long.mp4"))
            XCTFail("It was accepted")
        } catch MediaPrep.Trouble.tooLong {}
    }

    @MainActor
    func testNewsBecomesOneNotification() throws {
        XCTAssertNil(News.message(News.latest, []))
        let content = try XCTUnwrap(News.message(News.latest, ["Cleo wants to be friends", "Bram already did “Push-ups” today. Your turn!"])).content
        XCTAssertEqual(content.title, "Cleo wants to be friends")
        XCTAssertEqual(content.body, "Bram already did “Push-ups” today. Your turn!")
    }

    /// Bars once had no width and nobody noticed, because the axes were there.
    @MainActor
    func testChartsDrawWhatTheyShow() throws {
        let points = (0..<4).map { Point(x: Double($0), label: "\($0)", value: 5) }
        let bars = try orangeShare(SeriesChart(title: "", points: points, format: { "\(Int($0))" }, bars: true))
        XCTAssertGreaterThan(bars, 0.1)
        let line = try orangeShare(SeriesChart(title: "", points: points, format: { "\(Int($0))" }))
        XCTAssertGreaterThan(line, 0.001)
        XCTAssertLessThan(line, 0.05)
    }

    @MainActor
    func testAButtonThatIsOffStaysReadable() throws {
        let off = try pixels(Button("Continue") {}.filled().disabled(true).environment(\.colorScheme, .light).background(.white))
        let darkest = off.map { Int($0.red) + Int($0.green) + Int($0.blue) }.min() ?? 765
        XCTAssertLessThan(darkest, 330)
    }

    /// On the screen itself, because a chart only starts to grow there.
    @MainActor
    private func orangeShare(_ view: some View) throws -> Double {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.frame = CGRect(x: 0, y: 0, width: 320, height: 400)
        window.rootViewController = UIHostingController(rootView: view.environment(\.ground, Hue.home.ground(evening: true)).background(.black))
        window.isHidden = false
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 2))
        let image = UIGraphicsImageRenderer(bounds: window.bounds).image { _ in window.drawHierarchy(in: window.bounds, afterScreenUpdates: true) }
        window.isHidden = true
        let all = try pixels(XCTUnwrap(image.cgImage))
        return Double(all.filter { $0.red > 200 && $0.green < 170 && $0.blue < 170 }.count) / Double(all.count)
    }

    @MainActor
    private func pixels(_ view: some View) throws -> [(red: UInt8, green: UInt8, blue: UInt8)] {
        try pixels(XCTUnwrap(ImageRenderer(content: view).cgImage))
    }

    private func pixels(_ image: CGImage) throws -> [(red: UInt8, green: UInt8, blue: UInt8)] {
        var bytes = [UInt8](repeating: 0, count: image.width * image.height * 4)
        let space = CGColorSpaceCreateDeviceRGB()
        try bytes.withUnsafeMutableBytes { memory in
            let canvas = try XCTUnwrap(CGContext(
                data: memory.baseAddress, width: image.width, height: image.height, bitsPerComponent: 8, bytesPerRow: image.width * 4,
                space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ))
            canvas.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        }
        return stride(from: 0, to: bytes.count, by: 4).map { (bytes[$0], bytes[$0 + 1], bytes[$0 + 2]) }
    }
}
