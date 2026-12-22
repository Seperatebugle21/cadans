@testable import Cadans
import CadansCore
import HealthKit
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
        XCTAssertTrue((13...14).contains(planned.count), "\(planned.count)")
        XCTAssertEqual(Set(planned.map(\.identifier)).count, planned.count)
        XCTAssertTrue(planned.allSatisfy { !$0.content.title.isEmpty && ($0.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() != nil || $0.trigger != nil })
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
}
