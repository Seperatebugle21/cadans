@testable import Cadans
import CadansCore
import HealthKit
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
    }

    func testTheSharedPlaceIsReadFromTheSignature() {
        let list = "<?xml version=\"1.0\"?><plist version=\"1.0\"><dict><key>Entitlements</key><dict><key>com.apple.security.application-groups</key><array><string>group.app.cadans.AB12</string></array></dict></dict></plist>"
        XCTAssertEqual(Snapshot.groups(inProfile: Data([0x30, 0x82, 0xFF]) + Data(list.utf8) + Data([0x00, 0xA0])), ["group.app.cadans.AB12"])
        XCTAssertEqual(Snapshot.groups(inProfile: Data("nothing here".utf8)), [])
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
    }

    func testWorkoutTypes() {
        XCTAssertEqual(HealthReader.type(.running), .running)
        XCTAssertEqual(HealthReader.type(.functionalStrengthTraining), .gym)
        XCTAssertEqual(HealthReader.type(.archery), .other)
    }

    func testRemindersAreOnlyPlannedWhenSwitchedOnAndUseful() {
        let core = CoreTests.core(filled: true)
        let now = Date(ms: CoreTests.moment)
        XCTAssertTrue(Reminders.plan(core, now: now).isEmpty)
        core.reminders.set(kind: .bedtime, minuteOfDay: 1320.boxed)
        let planned = Reminders.plan(core, now: now)
        XCTAssertTrue((Reminders.daysAhead - 1...Reminders.daysAhead).contains(planned.count), "\(planned.count)")
        XCTAssertEqual(Set(planned.map(\.identifier)).count, planned.count)
        XCTAssertTrue(planned.allSatisfy { !$0.content.title.isEmpty && ($0.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() != nil || $0.trigger != nil })
        core.reminders.set(kind: .bedtime, minuteOfDay: nil)
        core.reminders.set(kind: .week, minuteOfDay: 1140.boxed)
        let sundays = Reminders.plan(core, now: now).compactMap { ($0.trigger as? UNCalendarNotificationTrigger)?.dateComponents }
        XCTAssertTrue((1...2).contains(sundays.count))
        XCTAssertTrue(sundays.allSatisfy { Calendar.gregorian.component(.weekday, from: Calendar.gregorian.date(from: $0)!) == 1 })
    }

    func testWidgetsShowTodayAndNothingWithoutAProfile() throws {
        XCTAssertNil(Snapshot.make(CoreTests.core()))
        let snapshot = try XCTUnwrap(Snapshot.make(CoreTests.core(filled: true)))
        XCTAssertGreaterThan(snapshot.food.energy, 500)
        XCTAssertNotNil(snapshot.food.goal)
        XCTAssertEqual(snapshot.training.minutes.count, 7)
        XCTAssertEqual(snapshot.training.letters.count, 7)
        XCTAssertFalse(snapshot.training.name.isEmpty)
        XCTAssertEqual(try JSONDecoder().decode(Snapshot.self, from: JSONEncoder().encode(snapshot)), snapshot)
    }

    func testTicksAreRoundAndCoverTheData() {
        XCTAssertEqual(Ticks.between(0, 74), [0, 25, 50, 75])
        XCTAssertEqual(Ticks.between(0, 2300), [0, 1000, 2000, 3000])
        for (low, high) in [(71.2, 78.9), (0, 0.4), (54, 61), (0, 12_345)] {
            let ticks = Ticks.between(low, high)
            XCTAssertLessThanOrEqual(ticks[0], low)
            XCTAssertGreaterThanOrEqual(ticks[ticks.count - 1], high)
            XCTAssertLessThanOrEqual(ticks.count, 6)
        }
        XCTAssertEqual(Ticks.between(5, 5).count, 2)
    }

    /// Bars once had no width and nobody noticed, because the axes were there.
    @MainActor
    func testChartsDrawWhatTheyShow() throws {
        let points = (0..<4).map { Point(x: Double($0), label: "\($0)", value: 5) }
        let bars = try redShare(SeriesChart(title: "", points: points, color: Color(red: 1, green: 0, blue: 0), format: { "\(Int($0))" }, bars: true))
        XCTAssertGreaterThan(bars, 0.2)
        let line = try redShare(SeriesChart(title: "", points: points, color: Color(red: 1, green: 0, blue: 0), format: { "\(Int($0))" }))
        XCTAssertGreaterThan(line, 0.001)
        XCTAssertLessThan(line, 0.05)
    }

    @MainActor
    func testAButtonThatIsOffStaysReadable() throws {
        let off = try pixels(Button("Continue") {}.filled().disabled(true).environment(\.colorScheme, .light).background(.white))
        let darkest = off.map { Int($0.red) + Int($0.green) + Int($0.blue) }.min() ?? 765
        XCTAssertLessThan(darkest, 330)
    }

    @MainActor
    private func redShare(_ view: some View) throws -> Double {
        let all = try pixels(view.frame(width: 320).background(.white))
        return Double(all.filter { $0.red > 200 && $0.green < 170 && $0.blue < 170 }.count) / Double(all.count)
    }

    @MainActor
    private func pixels(_ view: some View) throws -> [(red: UInt8, green: UInt8, blue: UInt8)] {
        let image = try XCTUnwrap(ImageRenderer(content: view).cgImage)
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
