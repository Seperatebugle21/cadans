import XCTest

/// Days for a routine, a goal below the advice and the page of the coach.
final class CoachTests: AppTestCase {
    func testARoutineGetsDaysAndTodayCanBeSkipped() {
        launch("-sample")
        open("training")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "More: ")).firstMatch)
        tap("Choose days")
        tap("Fixed days")
        see("Remind me if it is not done yet")
        shoot("routine-days")
        tap("Every so many days")
        see("Days until the next time")
        shoot("routine-every")
        tap("Fixed days")
        tap("Save")
        allowNotifications()
        XCTAssertTrue(button("Skip today").waitForExistence(timeout: 10))
        see("This week")
        shoot("training-plan")
        // Every day of the week leads to all there is to do on it.
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Monday'")).firstMatch)
        find("Goals for the day")
        shoot("day")
        // An exercise of today shows how it is done.
        toTheTop()
        let today = Date.now.formatted(.dateTime.weekday(.wide).locale(Locale(identifier: "en_US")))
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", today)).firstMatch)
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS ' × '")).firstMatch)
        find("Technique")
        shoot("day-exercise")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        app.navigationBars.buttons.element(boundBy: 0).tap()
        tap("Skip today")
        see("Skipped today")
        shoot("training-skipped")
        open("today")
        see("Skipped today")
        shoot("today-skipped")
        tap("Do it today after all")
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
        XCTAssertTrue(button("Skip today").exists)
        shoot("today-planned")
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Settings'")).firstMatch.tap()
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Reminders'")).firstMatch)
        let on = app.switches.matching(NSPredicate(format: "label CONTAINS 'Training' AND value == '1'")).firstMatch
        XCTAssertTrue(on.waitForExistence(timeout: 10), "Choosing days also switches the reminder on")
    }

    func testAGoalBelowTheAdviceNeedsTheReasonsFirst() {
        launch("-sample")
        open("food")
        tap("More")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Daily targets'")).firstMatch)
        let field = app.textFields["Energy"].firstMatch
        setNumber("1000", field)
        tap("Save")
        see("only safe with a doctor")
        XCTAssertFalse(button("Set it anyway").exists, "This limit does not move")
        setNumber("100000", field)
        tap("Save")
        see("too high")
        setNumber("1400", field)
        tap("Save")
        XCTAssertTrue(button("Set it anyway").waitForExistence(timeout: 5))
        shoot("goal-refused")
        tap("Set it anyway")
        see("At rest your body uses about")
        shoot("goal-reasons")
        let sure = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'I understand, set'")).firstMatch
        XCTAssertTrue(sure.waitForExistence(timeout: 5) || scroll(to: sure))
        XCTAssertTrue(sure.label.contains("400 kcal"), sure.label)
        tap(sure)
        toTheTop()
        see("You chose to go below what I advise.")
        shoot("goal-below")
    }

    func testAPlanFollowsWhatSomebodyAsksFor() {
        launch("-sample")
        open("training")
        tap("Make a plan for me")
        see("Nothing chosen")
        shoot("plan-ask")
        tap("Chest")
        tap("Triceps")
        tap("Hard")
        see("Long rests")
        shoot("plan-ask-chosen")
        tap("Show my plan")
        see("Chest, triceps A")
        shoot("plan")
        let days = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"].map(button)
        XCTAssertTrue(days[0].waitForExistence(timeout: 5))
        XCTAssertEqual(days.filter(\.isEnabled).count, 3, "These muscles can take three days at most")
        tap(days.first(where: \.isEnabled)!)
        see("Back to the suggestion")
        shoot("plan-days")
        tap("Back to the suggestion")
        tap("Replace my current routines")
        see("They go to the trash")
        shoot("plan-replace")
        tap("Use this plan")
        see("Chest, triceps")
        shoot("plan-used")
    }

    func testTheCoachKnowsTheDayAndAnswers() {
        launch("-sample", "-model")
        open("coach")
        see("Ask the coach")
        shoot("coach")
        let field = app.descendants(matching: .any).matching(identifier: "ask").firstMatch
        type("Can I still have a banana?\n", into: field)
        see("g of protein")
        shoot("coach-banana")
        tap(field)
        field.typeText("I have a fever, can I train?\n")
        see("fever")
        XCTAssertFalse(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Written by the language model'")).firstMatch.exists, "Safety never goes to the model")
        clear()
        tap("What can I still eat?")
        let add = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Add to today'")).firstMatch
        XCTAssertTrue(add.waitForExistence(timeout: 10))
        shoot("coach-eat")
        tap(add)
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Added'")).firstMatch.waitForExistence(timeout: 5))
        clear()
        tap(field)
        field.typeText("Who won the world cup?\n")
        see("Written by the language model")
        shoot("coach-model")
        clear()
        for index in 0..<4 {
            app.swipeUp()
            sleep(1)
            shoot("coach-below-\(index)")
        }
        toTheTop()
        open("today")
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
    }

    func testAScannedProductShowsEverythingAndAnswers() {
        launch("-sample", "-products")
        open("coach")
        tap("Scan a product")
        let field = app.textFields["barcode"].firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 10))
        type("3017620422003", into: field)
        tap("Search")
        see("Something for now and then")
        see("Watch out for")
        shoot("product")
        tap("Can I have this tomorrow?")
        see("Tomorrow you have")
        shoot("product-tomorrow")
        let plan = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plan for tomorrow: '")).firstMatch
        XCTAssertTrue(plan.waitForExistence(timeout: 10) || scroll(to: plan))
        tap(plan)
        for (name, words) in [("product-values", "Added sugar"), ("product-ingredients", "palm oil"), ("product-scores", "Ultra-processed"), ("product-more", "3017620422003")] {
            find(words)
            shoot(name)
        }
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'What I do not eat'")).firstMatch)
        let nuts = app.switches["Nuts"].firstMatch
        XCTAssertTrue(nuts.waitForExistence(timeout: 10) || scroll(to: nuts))
        nuts.switches.firstMatch.tap()
        shoot("avoid")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        toTheTop()
        see("Better not: it contains nuts")
        shoot("product-warning")
    }

    func testTheWidgetOpensTheScanner() {
        launch("-sample", "-products")
        open("food")
        app.open(URL(string: "cadans://scan")!)
        scanFromTheWidget()
        XCTAssertTrue(part("coach").waitForExistence(timeout: 10) || app.navigationBars.buttons.firstMatch.exists)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(button("Scan a product").waitForExistence(timeout: 10) || scroll(to: button("Scan a product")), "Back leads to Coach")
    }

    func testTheWidgetOpensTheScannerOfAnAppThatWasClosed() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-products", "-language", "en"]
        app.open(URL(string: "cadans://scan")!)
        scanFromTheWidget()
    }

    private func scanFromTheWidget() {
        let field = app.textFields["barcode"].firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 30))
        shoot("widget-scanner")
        type("3017620422003", into: field)
        tap("Search")
        see("Something for now and then")
    }

    func testNothingIsLookedUpBeforeSomebodyChoseThat() {
        launch("-sample")
        open("coach")
        tap("Scan a product")
        let field = app.textFields["barcode"].firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 10))
        type("9876543210982", into: field)
        tap("Search")
        see("Look up products")
        XCTAssertTrue(button("Look up products").exists)
        XCTAssertTrue(button("Create food").exists)
        shoot("product-unknown")
        tap("Create food")
        tap("Photo of the label")
        // Without a camera somebody can still choose a photo.
        see("Choose a photo")
        shoot("label-photo")
    }

    func testTheDayAndAMenuForTheWeek() {
        launch("-sample")
        open("coach")
        see("You can also ask Siri")
        tap("What does my day look like?")
        see("kcal left today")
        shoot("coach-day")
        clear()
        tap("Make a menu for my week")
        see("A week of food from tomorrow on")
        shoot("coach-menu")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Something else: '")).firstMatch)
        tap("Put it in my plan")
        find("It is in your plan")
        shoot("coach-menu-planned")
        tap("Take it out again")
        XCTAssertTrue(button("Put it in my plan").waitForExistence(timeout: 10))
    }

    func testTheMuscleMapShowsWhatIsTired() {
        launch("-sample")
        open("health")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Muscle map'")).firstMatch)
        see("Tap a muscle to see how it is doing.")
        shoot("body")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Chest'")).firstMatch)
        toTheTop()
        XCTAssertFalse(app.staticTexts["Tap a muscle to see how it is doing."].exists)
        shoot("body-chosen")
        find("How you feel counts more")
        toTheTop()
        tap("Done")
        // The muscle stays chosen, and now tells what it did.
        see("Chest: ")
        shoot("muscles-done-chosen")
        tap("4 weeks")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Chest'")).firstMatch)
        toTheTop()
        see("Tap a muscle to see what it did.")
        shoot("muscles-done")
        tap(app.scrollViews.buttons["Today"].firstMatch)
        find("Your other routines")
        toTheTop()
        shoot("muscles-today")
    }

    private func clear() {
        tap("Clear the conversation")
        toTheTop()
    }

    private func setNumber(_ number: String, _ field: XCUIElement) {
        tap(field)
        // What is in it gets selected, but only when the field was not in use yet. Otherwise the end is the place to be.
        sleep(1)
        field.coordinate(withNormalizedOffset: CGVector(dx: 0.97, dy: 0.5)).tap()
        sleep(1)
        field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 8) + number)
        // On a slow Mac that tap can put the cursor in front, and then the old number is still there. A double tap selects it.
        for _ in 0..<3 where field.value as? String != number {
            field.doubleTap()
            sleep(1)
            field.typeText(XCUIKeyboardKey.delete.rawValue + number)
        }
        XCTAssertEqual(field.value as? String, number)
    }
}
