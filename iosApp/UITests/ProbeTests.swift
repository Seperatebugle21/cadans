import XCTest

/// Finds out why a programme does not start on an iPhone. Goes away when that is known.
final class ProbeTests: AppTestCase {
    func testTyped() { probe(typed: true) }

    func testChosen() { probe(typed: false) }

    private func probe(typed: Bool) {
        launch("-sample")
        open("training")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Towards one goal'")).firstMatch)
        see("What do you want to reach?")
        tap("Plank")
        if typed { type("120", into: app.textFields["Your goal"].firstMatch) } else { tap("2 min") }
        app.swipeUp()
        find("Week by week")
        let go = button("Start this programme")
        let next = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'Your next training'")).firstMatch
        func say(_ what: String) -> Bool {
            let there = next.waitForExistence(timeout: 10)
            print("TREE PROBE typed \(typed), \(what): \(there), keyboard \(app.keyboards.firstMatch.exists), button \(go.exists ? "\(go.frame)" : "gone")")
            shoot("probe-\(typed ? "typed" : "chosen")-\(what.filter(\.isLetter))")
            return there
        }
        tap(go)
        if say("first tap") { return }
        go.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.5)).tap()
        if say("second tap") { return }
        app.swipeDown()
        tap(go)
        if say("after a swipe") { return }
        app.navigationBars.buttons.element(boundBy: 0).tap()
        print("TREE PROBE card \(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plank for'")).firstMatch.waitForExistence(timeout: 10))")
        shoot("probe-card")
        XCTFail("It did not start")
    }
}
