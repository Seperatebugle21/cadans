import XCTest

/// Opens every screen once, keeps a picture of it and lets iOS check it for accessibility.
final class ScreenTests: AppTestCase {
    private var problems: [String] = []

    func testEveryScreenInEnglish() throws {
        launch("-sample")
        try tour("light", audit: true)
        print("ACCESSIBILITY: \(problems.count) remarks")
        for problem in problems { print("ACCESSIBILITY \(problem)") }
    }

    func testEveryScreenInTheDark() throws {
        launch("-sample", "-theme", "dark")
        try tour("dark", audit: false)
    }

    func testFriendsWithoutAConnection() {
        launch("-sample", "-friends")
        XCTAssertTrue(app.tabBars.firstMatch.waitForExistence(timeout: 20))
        tap("Settings")
        tap("Friends")
        XCTAssertTrue(app.staticTexts["No connection. You see what was known last."].waitForExistence(timeout: 10))
        shoot("friends")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "3 workouts a week")).firstMatch)
        sleep(1)
        shoot("challenge")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        tap("New challenge")
        sleep(1)
        XCTAssertFalse(button("Send invitations").isEnabled)
        shoot("challenge-new")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        tap("Bram")
        tap("Report")
        sleep(1)
        shoot("friend-report")
    }

    func testMainScreensInGermanWithLargeText() throws {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-language", "de", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL"]
        app.launch()
        XCTAssertTrue(app.tabBars.firstMatch.waitForExistence(timeout: 20))
        for index in 0..<4 {
            app.tabBars.buttons.element(boundBy: index).tap()
            sleep(1)
            shoot("large-\(index)")
        }
    }

    private func tour(_ look: String, audit: Bool) throws {
        func keep(_ name: String) throws {
            sleep(1)
            shoot("\(look)-\(name)")
            guard audit else { return }
            try app.performAccessibilityAudit { issue in
                self.problems.append("\(name): \(issue.compactDescription) [\(issue.element?.label ?? "?")]")
                return true
            }
        }
        func visit(_ name: String, _ picture: String) throws {
            tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch)
            try keep(picture)
        }
        func back() { app.navigationBars.buttons.element(boundBy: 0).tap() }

        XCTAssertTrue(app.tabBars.firstMatch.waitForExistence(timeout: 20))
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
        try keep("today")
        app.swipeUp()
        try keep("today-below")
        app.swipeDown()
        try visit("Arrange cards", "arrange")
        back()
        try visit("Settings", "settings")
        for (row, picture) in [("Profile and goals", "profile"), ("What the coach may see", "permissions"), ("Reminders", "reminders"), ("Health data", "health-data"), ("Account and sync", "account"), ("Backup", "backup"), ("Trash", "trash"), ("Send feedback", "feedback"), ("About Cadans", "about")] {
            try visit(row, picture)
            back()
        }
        back()

        app.tabBars.buttons["Training"].tap()
        try keep("training")
        try visit("Exercises", "exercises")
        tap(app.cells.buttons.element(boundBy: 3))
        try keep("exercise")
        back()
        back()
        try visit("New routine", "routine")
        back()

        app.tabBars.buttons["Food"].tap()
        try keep("food")
        try visit("Shopping list", "shopping")
        back()
        tap(button("More"))
        try visit("Daily targets", "targets")
        back()
        tap(app.buttons["Tomorrow"])
        try keep("food-tomorrow")
        tap(app.cells.buttons["Today"].firstMatch)
        try visit("All nutrients", "nutrients")
        back()

        app.tabBars.buttons["Health"].tap()
        try keep("health")
        for (row, picture) in [("Recovery", "recovery"), ("Sleep", "sleep"), ("Check-in", "check-in"), ("Activities", "activities"), ("Milestones", "milestones"), ("What goes together", "links"), ("Report", "report"), ("Weight", "metric")] {
            try visit(row, picture)
            back()
        }
    }
}
