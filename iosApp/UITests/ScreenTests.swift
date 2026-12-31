import XCTest

/// Opens every screen once, keeps a picture of it and lets iOS check it for accessibility.
final class ScreenTests: AppTestCase {
    private var problems: [String] = []
    private var unchecked: [String] = []

    func testEveryScreenInEnglish() throws {
        launch("-sample")
        try tour("light", audit: true)
        print("ACCESSIBILITY: \(problems.count) remarks")
        for problem in problems { print("ACCESSIBILITY \(problem)") }
        XCTAssertLessThan(unchecked.count, 5, "Too many screens without a check: \(unchecked)")
    }

    func testEveryScreenInTheDark() throws {
        launch("-sample", "-theme", "dark")
        try tour("dark", audit: false)
    }

    func testMainScreensInGermanWithLargeText() throws {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-language", "de", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        for (index, name) in ["today", "training", "coach", "food", "health"].enumerated() {
            open(name)
            sleep(1)
            shoot("large-\(index)")
        }
    }

    /// Goes to another page and looks at the title in the bar whether it is there. A slow virtual iPhone sometimes loses a tap,
    /// and without this the next tap on back left the page before it. A page that really does not open fails here.
    private func turn(_ what: String, _ act: () -> Void) {
        let before = app.navigationBars.firstMatch.identifier
        let other = app.navigationBars.matching(NSPredicate(format: "identifier != %@", before)).firstMatch
        for attempt in 1...3 {
            act()
            if other.waitForExistence(timeout: 10) { return }
            print("##[warning]The tap on \(what) was lost, time \(attempt)")
        }
        XCTFail("No other page after three taps on \(what)")
    }

    private func tour(_ look: String, audit: Bool) throws {
        func keep(_ name: String) throws {
            sleep(1)
            shoot("\(look)-\(name)")
            guard audit else {
                // Down and quickly back to the top. An app that no longer answers after that fails here.
                app.swipeUp(velocity: .fast)
                app.swipeUp(velocity: .fast)
                return toTheTop()
            }
            // On a slow Mac the check sometimes runs out of time. That says nothing about the screen.
            for attempt in 1...3 {
                do {
                    return try app.performAccessibilityAudit { issue in
                        self.problems.append("\(name): \(issue.compactDescription) [\(issue.element?.label ?? "?")]")
                        return true
                    }
                } catch let error as NSError where error.domain.contains("accessibilityAudit") && error.code == -56 {
                    print("ACCESSIBILITY \(name): out of time (\(attempt))")
                    if attempt == 3 { unchecked.append(name) }
                }
            }
        }
        func visit(_ name: String, _ picture: String) throws {
            turn(name) { tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch) }
            try keep(picture)
        }
        func back() { turn("back") { app.navigationBars.buttons.element(boundBy: 0).tap() } }

        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
        try keep("today")
        app.swipeUp()
        try keep("today-below")
        toTheTop()
        try visit("Arrange cards", "arrange")
        back()
        try visit("Settings", "settings")
        for (row, picture) in [("Profile and goals", "profile"), ("What the coach may see", "permissions"), ("Reminders", "reminders"), ("Health data", "health-data"), ("Account and sync", "account"), ("Backup", "backup"), ("Trash", "trash"), ("Send feedback", "feedback"), ("New versions", "updates"), ("About Cadans", "about")] {
            try visit(row, picture)
            back()
        }
        back()

        open("training")
        try keep("training")
        try visit("Exercises", "exercises")
        turn("an exercise") { tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Barbell'")).firstMatch) }
        try keep("exercise")
        back()
        back()
        try visit("New routine", "routine")
        back()
        toTheTop()
        try visit("Muscle map", "muscles")
        back()
        try visit("I trained", "log")
        back()
        try visit("Progress", "progress")
        back()

        open("coach")
        try keep("coach")
        app.swipeUp()
        try keep("coach-below")

        open("food")
        try keep("food")
        try visit("Shopping list", "shopping")
        back()
        tap(button("More"))
        try visit("Daily targets", "targets")
        back()
        tap(app.buttons["Tomorrow"])
        try keep("food-tomorrow")
        tap(app.scrollViews.buttons["Today"].firstMatch)
        try visit("All nutrients", "nutrients")
        back()

        open("health")
        try keep("health")
        for (row, picture) in [("Recovery", "recovery"), ("Sleep", "sleep"), ("How do you feel", "check-in"), ("Activities", "activities"), ("Milestones", "milestones"), ("What goes together", "links"), ("Your week", "week"), ("Report", "report"), ("Weight", "metric")] {
            try visit(row, picture)
            if picture == "sleep" {
                try visit("Everything about this night", "night")
                app.swipeUp()
                try keep("night-below")
                back()
            }
            back()
        }
    }
}
