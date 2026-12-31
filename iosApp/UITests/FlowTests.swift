import XCTest

/// The app used like a person would: tap, type and look at the result.
@MainActor
class AppTestCase: XCTestCase {
    var app: XCUIApplication!
    /// What the app gets to know on top of its arguments, such as where a photo is.
    var environment: [String: String] = [:]

    override func setUp() async throws { continueAfterFailure = false }

    /// What was on the screen when a test failed.
    override func tearDown() async throws {
        guard let run = testRun, run.failureCount + run.unexpectedExceptionCount > 0, app != nil else { return }
        shoot("failed-\(name.filter(\.isLetter))")
        for line in app.debugDescription.split(separator: "\n").prefix(160) { print("TREE \(line.prefix(180))") }
    }

    func launch(_ start: String, _ extra: String...) {
        // Halfway through a test that crosses midnight, today is another day. So wait for the new one.
        let left = Calendar.current.startOfDay(for: .now.addingTimeInterval(86_400)).timeIntervalSinceNow
        if left < 240 { sleep(UInt32(left) + 2) }
        app = XCUIApplication()
        app.launchArguments = [start, "-language", "en"] + extra
        app.launchEnvironment = environment
        app.launch()
        // On a slow Mac it can take a while before the first page is there. Whoever scrolls before that ends up anywhere.
        if start == "-sample", !extra.contains("-locked") { _ = app.scrollViews.firstMatch.waitForExistence(timeout: 60) }
    }

    func button(_ name: String) -> XCUIElement { app.buttons[name].firstMatch }

    /// One of the parts in the bar at the bottom.
    func part(_ name: String) -> XCUIElement { app.buttons["tab-\(name)"].firstMatch }

    func open(_ name: String) {
        XCTAssertTrue(part(name).waitForExistence(timeout: 20))
        part(name).tap()
        // The bar shows the choice at once. When it does not, the virtual iPhone lost the tap, just like in `type`.
        for attempt in 1...3 where !isChosen(name) {
            print("##[warning]The tap on the part \(name) was lost, time \(attempt)")
            part(name).tap()
        }
        // The colour has to cover the old screen first, and then everything comes in one after another.
        sleep(2)
    }

    private func isChosen(_ name: String) -> Bool {
        let chosen = XCTNSPredicateExpectation(predicate: NSPredicate(format: "isSelected == true"), object: part(name))
        return XCTWaiter().wait(for: [chosen], timeout: 10) == .completed
    }

    func tap(_ name: String, file: StaticString = #filePath, line: UInt = #line) { tap(button(name), file: file, line: line) }

    /// Scrolls until the element can be tapped, and waits until it stands still.
    func tap(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(element.waitForExistence(timeout: 10) || scroll(to: element), "Not found: \(element)", file: file, line: line)
        // Something that just appears cannot be tapped for a moment. Scrolling then would only move it away.
        for _ in 0..<10 where !isFree(element) { usleep(200_000) }
        if !isFree(element) { _ = scroll(to: element) }
        var before = element.frame
        for _ in 0..<10 {
            usleep(150_000)
            let now = element.frame
            if now == before { break }
            before = now
        }
        element.tap()
    }

    func scroll(to element: XCUIElement) -> Bool {
        for _ in 0..<12 {
            if element.exists && isFree(element) { return true }
            // On a slow Mac one swipe can go past it.
            let past = element.exists && !element.frame.isEmpty && element.frame.midY < app.frame.minY + 125
            if app.keyboards.firstMatch.exists {
                // Only half of the screen is left. A swipe goes right past a field, and a swipe back closes the sheet.
                drag(past ? 0.18 : -0.18)
            } else if past {
                app.swipeDown(velocity: .slow)
            } else {
                app.swipeUp(velocity: .slow)
            }
        }
        return element.exists
    }

    /// Moves the page by a part of the screen and holds still at the end.
    private func drag(_ part: Double) {
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: part < 0 ? 0.48 : 0.28))
        from.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: (part < 0 ? 0.48 : 0.28) + part)), withVelocity: .slow, thenHoldForDuration: 0.2)
    }

    /// Whether a finger can reach it. What lies below one of the bars counts as hittable for XCTest.
    private func isFree(_ element: XCUIElement) -> Bool {
        guard element.isHittable else { return false }
        if element.elementType == .textField && element.frame.midY < app.frame.minY + 125 { return false }
        // The strip around the line at the very bottom belongs to iOS, which keeps the tap for itself.
        if element.frame.midY > app.frame.maxY - 34 { return false }
        // The keyboard is see-through and lies over the page, but a tap on it stays there.
        let keys = app.keyboards.firstMatch
        if keys.exists, element.frame.midY > keys.frame.minY - 16 { return false }
        let bar = part("today")
        return !bar.exists || !bar.isHittable || element.frame.midY < bar.frame.minY - 4
    }

    /// Back to the start of the screen, wherever it stands.
    func toTheTop() {
        for _ in 0..<3 { app.swipeDown(velocity: .fast) }
        sleep(1)
    }

    /// The system asks this itself, outside the app.
    func allowNotifications() {
        let allow = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow"]
        if allow.waitForExistence(timeout: 5) { allow.tap() }
    }

    func see(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        let found = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
        XCTAssertTrue(found.waitForExistence(timeout: 10), "Not on screen: \(text)", file: file, line: line)
    }

    /// Goes down until the text exists. A long page only makes what is almost on the screen.
    func find(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        let found = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
        for _ in 0..<10 where !found.waitForExistence(timeout: 1) || !found.isHittable { app.swipeUp(velocity: .slow) }
        XCTAssertTrue(found.exists, "Not on the page: \(text)", file: file, line: line)
    }

    /// Waits, because the old screen may still be there for a moment.
    func isOff(_ name: String) -> Bool {
        let off = XCTNSPredicateExpectation(predicate: NSPredicate(format: "isEnabled == false"), object: button(name))
        return XCTWaiter().wait(for: [off], timeout: 10) == .completed
    }

    func shoot(_ name: String) {
        let picture = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        picture.name = name
        picture.lifetime = .keepAlways
        add(picture)
    }

    /// A slow virtual iPhone sometimes loses a tap. Then nobody types yet, so it taps again, and says so in the log: when this
    /// happens often, or always in the same place, it is the app.
    func type(_ text: String, into field: XCUIElement) {
        tap(field)
        for attempt in 1...3 where !typing(in: field) {
            print("##[warning]The tap on \(field.label) was lost, time \(attempt)")
            tap(field)
        }
        field.typeText(text)
    }

    private func typing(in field: XCUIElement) -> Bool {
        for _ in 0..<10 {
            if field.value(forKey: "hasKeyboardFocus") as? Bool == true { return true }
            usleep(500_000)
        }
        return false
    }
}

final class FlowTests: AppTestCase {
    func testTheLockCoversTheAppUntilTheOwnerProves() {
        launch("-sample", "-locked")
        see("Cadans is locked")
        shoot("locked")
        XCTAssertFalse(part("food").isHittable)
        tap("Unlock")
        XCTAssertTrue(app.staticTexts["Cadans is locked"].waitForNonExistence(timeout: 5))
        open("food")
        see("Breakfast")
    }

    /// The app was closed during a workout. It has to go on with one tap, also right after the start.
    func testAWorkoutGoesOnWhenTheAppOpensAgain() {
        launch("-sample", "-training")
        tap("Resume workout")
        XCTAssertTrue(button("Done").waitForExistence(timeout: 15), "The workout did not open")
        allowNotifications()
        shoot("workout-resumed")
        tap("Close")
        XCTAssertTrue(button("Done").waitForNonExistence(timeout: 10), "The workout did not close")
        tap("Resume workout")
        XCTAssertTrue(button("Done").waitForExistence(timeout: 15), "The workout did not open again")
    }

    func testFromTheFirstStartToAPlan() {
        launch("-fresh")
        see("in one rhythm")
        shoot("onboarding-welcome")
        tap("Get started")
        XCTAssertTrue(isOff("Continue"), "An age has to be chosen")
        let wheels = app.pickerWheels
        XCTAssertTrue(wheels.element(boundBy: 2).waitForExistence(timeout: 5))
        wheels.element(boundBy: 2).adjust(toPickerWheelValue: "1994")
        shoot("onboarding-birthday")
        tap("Continue")
        tap("Build muscle")
        shoot("onboarding-goals")
        tap("Continue")
        tap("Strength training")
        shoot("onboarding-activities")
        tap("Continue")
        XCTAssertTrue(isOff("Continue"))
        shoot("onboarding-experience")
        tap("One to three years")
        tap("Continue")
        for _ in 0..<6 {
            // The next page needs a moment, and the last one has another button.
            sleep(1)
            if button("Use this plan").exists { break }
            shoot("onboarding-step")
            tap("Continue")
        }
        see("Ready to go")
        shoot("onboarding-ready")
        tap("Use this plan")
        XCTAssertTrue(part("today").waitForExistence(timeout: 10))
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
        shoot("today-first-day")
    }

    func testTheCameraCountFillsInTheSet() {
        launch("-sample", "-person")
        tap("Start workout")
        allowNotifications()
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "More: ")).firstMatch)
        tap("Count with the camera")
        XCTAssertTrue(button("Use 5").waitForExistence(timeout: 60))
        shoot("count")
        tap("Use 5")
        let reps = app.textFields["Reps, Set 1"].firstMatch
        XCTAssertTrue(reps.waitForExistence(timeout: 5))
        XCTAssertEqual(reps.value as? String, "5")
    }

    func testARecordWithTheCameraAndByHand() {
        launch("-sample", "-person")
        openRecords()
        let plank = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plank, '")).firstMatch
        XCTAssertTrue(plank.exists || scroll(to: plank))
        shoot("training-records")
        tap(plank)
        tap("Count with the camera")
        see("Press start")
        tap("Start")
        // The time stops by itself when the person in the picture touches the floor.
        XCTAssertTrue(app.staticTexts["You touched the floor or left your position"].waitForExistence(timeout: 60))
        shoot("plank-over")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Save ")).firstMatch)
        find("Counted by the camera")
        XCTAssertFalse(app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'A new record!'")).firstMatch.exists, "In a training it was longer")
        toTheTop()
        tap("Fill it in yourself")
        type("2", into: app.textFields["Minutes"].firstMatch)
        type("5", into: app.textFields["Seconds"].firstMatch)
        tap("Save")
        see("A new record!")
        see("2:05")
        shoot("record")
    }

    func testAnOwnRecordInKilograms() {
        launch("-sample")
        openRecords()
        tap("Add a record")
        let search = app.textFields["search"].firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        type("dumbbell bench press", into: search)
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Dumbbell Bench Press'")).firstMatch)
        type("82.5", into: app.textFields["kg"].firstMatch)
        shoot("record-kg-fill")
        // Save stands above the keyboard, so nobody has to look for it.
        XCTAssertTrue(app.keyboards.firstMatch.exists && button("Save").isHittable)
        tap("Save")
        see("A new record!")
        shoot("record-party")
        let card = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Dumbbell Bench Press, 82.5 kg'")).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 10) || scroll(to: card))
        tap(button("Pin on top: Dumbbell Bench Press"))
        XCTAssertTrue(button("Unpin: Dumbbell Bench Press").waitForExistence(timeout: 10))
        toTheTop()
        shoot("record-pinned")
        tap(card)
        see("Written down by you")
        shoot("record-kg")
    }

    private func openRecords() {
        open("training")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Progress'")).firstMatch)
        tap("Records")
    }

    func testProgressTellsWhatGetsBetter() {
        launch("-sample")
        open("training")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Progress'")).firstMatch)
        see("Coach")
        see("This month")
        sleep(2)
        shoot("progress")
        find("Your exercises")
        shoot("progress-exercises")
        toTheTop()
        tap("Charts")
        let chart = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'Heaviest weight' AND value CONTAINS ':'")).firstMatch
        XCTAssertTrue(chart.waitForExistence(timeout: 10))
        shoot("progress-charts")
        tap("All")
        tap("Total kg")
        XCTAssertTrue(app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'Total kg' AND value CONTAINS ':'")).firstMatch.waitForExistence(timeout: 10))
        shoot("progress-charts-all")
        toTheTop()
        tap("Overview")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Body measurements'")).firstMatch)
        tap("Add measurements")
        type("82", into: app.textFields["Waist"].firstMatch)
        shoot("girth-add")
        tap("Save")
        see("82 cm")
        shoot("girths")
    }

    func testATrainingFilledInAfterwards() {
        launch("-sample")
        open("training")
        tap("I trained")
        see("One of your routines")
        shoot("log-choose")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Last time:'")).firstMatch)
        see("Untick what you did not do")
        let ticks = app.buttons.matching(identifier: "tick")
        let left = ticks.element(boundBy: 1).label
        tap(ticks.element(boundBy: 1))
        let first = ticks.element(boundBy: 0).label
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ AND identifier != 'tick'", first)).firstMatch)
        XCTAssertTrue(app.textFields.matching(NSPredicate(format: "label IN {'Reps', 'Seconds'}")).firstMatch.waitForExistence(timeout: 10))
        shoot("log-numbers")
        find("What you trained")
        shoot("log-muscles")
        tap("Save")
        see("Workout done")
        shoot("log-done")
        find("What you trained")
        shoot("log-done-muscles")
        find(first)
        XCTAssertFalse(app.staticTexts[left].exists, "It was not ticked")
    }

    func testOnlyANameWithTheMuscles() {
        launch("-sample")
        open("training")
        tap("I trained")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Only a name'")).firstMatch)
        XCTAssertTrue(isOff("Save"))
        tap("Push day")
        shoot("log-name")
        find("Chosen: Chest")
        shoot("log-point")
        tap("Save")
        see("Workout done")
        see("Push day")
        shoot("log-name-done")
        // The training takes the place of both pages of filling in.
        app.navigationBars.buttons.element(boundBy: 0).tap()
        see("This week")
        // A look at a week before.
        tap("Week before")
        shoot("training-week-before")
        XCTAssertTrue(button("Week after").isEnabled)
    }

    func testAProgrammeTowardsOneGoal() {
        launch("-sample")
        open("training")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Towards one goal'")).firstMatch)
        see("What do you want to reach?")
        // How long somebody holds a plank now, and how long that has to become.
        tap("Plank")
        let able = app.textFields.element(boundBy: 0)
        XCTAssertTrue(able.waitForExistence(timeout: 10))
        if Int(able.value as? String ?? "") == nil { type("45", into: able) }
        type("120", into: app.textFields["Your goal"].firstMatch)
        app.swipeUp()
        find("Week by week")
        shoot("programme-offer")
        tap("Start this programme")
        see("Your next training")
        // The chart follows a finger sideways.
        let chart = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH 'Week by week' AND value CONTAINS ':'")).firstMatch
        XCTAssertTrue(chart.waitForExistence(timeout: 10) && scroll(to: chart))
        let before = chart.value as? String
        chart.coordinate(withNormalizedOffset: CGVector(dx: 0.1, dy: 0.6)).press(forDuration: 0.05, thenDragTo: chart.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.6)), withVelocity: .slow, thenHoldForDuration: 0.3)
        XCTAssertNotEqual(chart.value as? String, before)
        shoot("programme-chart")
        toTheTop()
        shoot("programme")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plank for'")).firstMatch.waitForExistence(timeout: 10))
        shoot("programme-card")
    }

    func testAWorkoutFromStartToSummary() {
        launch("-sample")
        tap("Start workout")
        allowNotifications()
        let weight = app.textFields["kg, Set 1"].firstMatch
        XCTAssertTrue(weight.waitForExistence(timeout: 10))
        type("82.5", into: weight)
        type("8", into: app.textFields["Reps, Set 1"].firstMatch)
        tap("Mark set 1 as done")
        XCTAssertTrue(button("Skip rest").waitForExistence(timeout: 5))
        shoot("workout")
        tap("Skip rest")
        XCTAssertTrue(button("Skip rest").waitForNonExistence(timeout: 5))
        tap("Done")
        shoot("workout-finish")
        tap("Finish workout")
        see("Workout done")
        see("82.5")
        shoot("workout-done")
        tap("Done")
        XCTAssertTrue(button("Start workout").waitForExistence(timeout: 10))
    }

    func testAddingChangingAndRemovingFood() {
        launch("-sample")
        open("food")
        shoot("food")
        tap("Add food: Dinner")
        let search = app.textFields["search"].firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        shoot("food-add")
        type("spaghetti", into: search)
        let result = app.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'spaghetti'")).firstMatch
        XCTAssertTrue(result.waitForExistence(timeout: 10))
        shoot("food-search")
        result.tap()
        XCTAssertTrue(app.textFields["Amount in grams"].waitForExistence(timeout: 5))
        tap("100 g")
        sleep(1)
        shoot("food-portion")
        tap("Add")
        // The page with what was found has a button with that name too.
        XCTAssertTrue(search.waitForNonExistence(timeout: 10))
        let logged = app.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'spaghetti'")).firstMatch
        XCTAssertTrue(logged.waitForExistence(timeout: 10) || scroll(to: logged))
        tap(logged)
        tap("Delete")
        // The first tap only asks.
        tap(app.alerts.buttons["Delete"])
        // This one is of the message, the one of the water has another name.
        tap("Undo")
        XCTAssertTrue(logged.waitForExistence(timeout: 5) || scroll(to: logged))
    }

    func testAMealThatFitsTheDayIsLoggedWithOneTap() {
        launch("-sample")
        open("food")
        tap("Add food: Dinner")
        see("Fits today")
        shoot("food-ideas")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Chicken with rice' AND label CONTAINS 'kcal'")).firstMatch)
        XCTAssertTrue(app.textFields["search"].waitForNonExistence(timeout: 5))
        let logged = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Chicken with rice'")).firstMatch
        XCTAssertTrue(logged.waitForExistence(timeout: 5) || scroll(to: logged))
    }

    func testPastedIngredientsBecomeARecipe() {
        launch("-sample")
        open("food")
        tap("More")
        tap("Recipes")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Recipe from a link'")).firstMatch)
        shoot("recipe-link")
        let field = app.textViews["recipe-link"].firstMatch.exists ? app.textViews["recipe-link"].firstMatch : app.textFields["recipe-link"].firstMatch
        type("2 cups flour\n3 eggs\n2 floating blorks\nsalt to taste", into: field)
        tap("Get the recipe")
        see("Filled in. Go through the amounts")
        shoot("recipe-link-read")
        find("2 floating blorks")
        find("Not counted: salt to taste")
        // The app took a food, and somebody can choose another one.
        let eggs = app.buttons.matching(NSPredicate(format: "label CONTAINS '3 eggs'")).firstMatch
        XCTAssertTrue(eggs.waitForExistence(timeout: 5) || scroll(to: eggs))
        tap(eggs)
        tap("Choose another food")
        XCTAssertTrue(app.textFields["search"].firstMatch.waitForExistence(timeout: 10))
        shoot("recipe-link-other")
        tap("Cancel")
        toTheTop()
        let name = app.textFields["Name"].firstMatch
        type("Pancakes", into: name)
        tap("Save")
        let saved = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Pancakes'")).firstMatch
        XCTAssertTrue(saved.waitForExistence(timeout: 10))
    }

    func testAPlankCountsInSeconds() {
        launch("-sample")
        open("training")
        tap("Empty workout")
        allowNotifications()
        tap("Add exercise")
        let search = app.textFields["search"].firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        type("plank", into: search)
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plank'")).firstMatch)
        let seconds = app.textFields["Seconds, Set 1"].firstMatch
        XCTAssertTrue(seconds.waitForExistence(timeout: 10))
        XCTAssertFalse(app.textFields["Reps, Set 1"].exists)
        shoot("workout-plank")
        // A short one, so that everything can run by itself while somebody watches.
        type("6", into: seconds)
        tap(button("Start 6 s"))
        see("Get ready")
        shoot("hold-ready")
        see("Goal: 6 s")
        shoot("hold-timer")
        // Nobody touches the phone: the set is checked off and the pause starts.
        see("Starts by itself")
        see("Next: Plank ·")
        shoot("hold-rest")
        tap("Skip rest")
        see("Goal: ")
        sleep(4)
        tap("Stop")
        XCTAssertTrue(button("Skip rest").waitForExistence(timeout: 5))
        shoot("workout-plank-held")
    }

    func testAPlankCanAlsoCountRepetitions() {
        launch("-sample")
        open("training")
        tap("Empty workout")
        allowNotifications()
        tap("Add exercise")
        let search = app.textFields["search"].firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        type("plank", into: search)
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Plank'")).firstMatch)
        XCTAssertTrue(app.textFields["Seconds, Set 1"].firstMatch.waitForExistence(timeout: 10))
        // The same exercise in repetitions, for whoever wants that today.
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "More: ")).firstMatch)
        tap("Count in reps")
        XCTAssertTrue(app.textFields["Reps, Set 1"].firstMatch.waitForExistence(timeout: 5))
    }

    func testAnOwnExerciseIsMadeInSeconds() {
        launch("-sample")
        open("training")
        tap("Exercises")
        tap("New exercise")
        let name = app.textFields["Name"].firstMatch
        XCTAssertTrue(name.waitForExistence(timeout: 10))
        type("Bear hold", into: name)
        name.typeText("\n")
        tap("Abs")
        tap("Seconds")
        shoot("exercise-new")
        tap("Save")
        // Its own page opens. It has no drawing, and the page simply has none.
        see("Technique")
        see("Bear hold")
        XCTAssertFalse(app.descendants(matching: .any)["drawing"].firstMatch.exists)
        shoot("exercise-own")
    }

    func testASessionLeadsSomebodyThroughIt() {
        launch("-sample")
        open("training")
        let yoga = button("Yoga")
        XCTAssertTrue(yoga.waitForExistence(timeout: 5) || scroll(to: yoga))
        tap(yoga)
        see("Put your phone down")
        shoot("session")
        tap("Start")
        tap("Pause")
        XCTAssertTrue(button("Go on").waitForExistence(timeout: 5))
        shoot("session-running")
        tap("Next exercise")
        tap("Go on")
        tap("Close")
        see("What you did so far stays")
        tap("Stop")
        see("Put your phone down")
    }

    func testAnExerciseShowsHowItIsDone() {
        launch("-sample")
        open("training")
        tap("Exercises")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Barbell'")).firstMatch)
        XCTAssertTrue(app.descendants(matching: .any)["drawing"].firstMatch.waitForExistence(timeout: 10))
        shoot("exercise-drawing")
    }

    /// The simulator has the Health app too, so this writes a real workout there.
    func testAWorkoutAlsoStandsInAppleHealth() throws {
        launch("-sample")
        tap("Settings")
        // The very first tap on a phone that just started can get lost.
        if !button("Health data").waitForExistence(timeout: 15) {
            toTheTop()
            tap("Settings")
        }
        tap("Health data")
        // Right after a virtual iPhone starts, Health does not answer yet.
        let silent = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Apple Health did not answer'")).firstMatch
        for attempt in 1...6 {
            tap("Connect Apple Health")
            // Either the page of the system comes, or after half a minute there is no answer.
            for _ in 0..<40 where !silent.exists && !button("Read new data").exists && onHealthPage("UIA.Health.AllCategoryButton", "Turn On All") == nil { sleep(1) }
            if onHealthPage("UIA.Health.AllCategoryButton", "Turn On All") != nil {
                // Somebody may read that page at leisure, without the app saying that there is no answer.
                let early = silent.exists
                sleep(35)
                if !early { XCTAssertFalse(silent.exists, "The time went on while the page of Health was open") }
                break
            }
            guard silent.exists, attempt < 6 else { break }
            sleep(10)
        }
        let asked = allowHealth()
        // Then it reads everything there is, and the button gets another name.
        XCTAssertTrue(button("Read new data").waitForExistence(timeout: 60))
        XCTAssertEqual(app.switches["My workouts in Fitness too"].firstMatch.value as? String, "1")
        shoot("health-data")
        app.terminate()

        // The choice and the permission stay, like on a phone. First the way of an older iPhone: it writes the whole workout
        // when the training is over.
        launch("-sample", "-training", "-keepsHealth", "-writesAfter")
        tap("Resume workout")
        allowNotifications()
        shoot("workout-resumed")
        XCTAssertTrue(button("Done").waitForExistence(timeout: 15), "The workout did not open")
        tap("Done")
        sleep(2)
        // Every set is done, so the button also stands below the sheet that asks how it went.
        let finish = app.buttons.matching(NSPredicate(format: "label == 'Finish workout'"))
        try XCTUnwrap((0..<finish.count).map { finish.element(boundBy: $0) }.last { $0.isHittable }).tap()
        see("Workout done")
        seeKept()
        shoot("workout-kept")
        app.terminate()

        // Then one that runs along. A virtual iPhone makes up a heart rate for it, and sometimes locks itself up while doing
        // so. Then the app has to say that it did not work. Less than a minute is not kept.
        launch("-sample", "-keepsHealth")
        tap("Start workout")
        understand(first: asked)
        let weight = app.textFields["kg, Set 1"].firstMatch
        XCTAssertTrue(weight.waitForExistence(timeout: 10))
        type("60", into: weight)
        type("8", into: app.textFields["Reps, Set 1"].firstMatch)
        tap("Mark set 1 as done")
        shoot("workout-live")
        sleep(60)
        tap("Done", until: button("Finish workout"))
        tap("Finish workout", until: app.staticTexts["Workout done"].firstMatch)
        see("Workout done")
        seeKept(or: "Not in Apple Health yet")
        shoot("workout-along")
    }

    /// While a workout runs along, a virtual iPhone makes up health data at full speed, and taps get lost. Then this taps
    /// again and says so in the log. Only for here: a tap that gets lost where nothing runs along can be the app.
    private func tap(_ name: String, until next: XCUIElement) {
        tap(name)
        for attempt in 1...3 where !next.waitForExistence(timeout: 10) {
            print("##[warning]The tap on \(name) was lost, time \(attempt)")
            if button(name).exists { tap(name) }
        }
    }

    /// The first time that an app starts a workout, iOS itself says what that means. It stays until somebody answers. When the
    /// test gets a second go on the same phone, somebody may have answered already.
    private func understand(first: Bool) {
        guard #available(iOS 26.0, *) else { return }
        let understood = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["OK"].firstMatch
        let shown = understood.waitForExistence(timeout: 20)
        if !shown, !first { return }
        XCTAssertTrue(shown, "The workout did not start in Health")
        shoot("workout-first")
        // It lies over the buttons at the top, also in every test after this one. A slow virtual iPhone sometimes loses a tap.
        for _ in 0..<5 where understood.exists {
            understood.tap()
            if understood.waitForNonExistence(timeout: 8) { break }
        }
        XCTAssertFalse(understood.exists, "The words of iOS did not go away")
        sleep(2)
    }

    /// It stands under the numbers, so without going down. Saving takes a few seconds, and longer when Health does not answer.
    /// Then everything on a virtual iPhone is slow, and whoever asks every second what is on the screen gets no answer at all.
    private func seeKept(or other: String = "Also kept in Apple Health", file: StaticString = #filePath, line: UInt = #line) {
        let kept = app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Also kept in Apple Health' OR label CONTAINS %@", other)).firstMatch
        for _ in 0..<24 where !kept.exists { sleep(5) }
        XCTAssertTrue(kept.exists, "The workout did not get into Health", file: file, line: line)
    }

    private func onHealthPage(_ id: String, _ label: String) -> XCUIElement? {
        for place in [app!, XCUIApplication(bundleIdentifier: "com.apple.HealthPrivacyService")] {
            let one = place.descendants(matching: .any).matching(NSPredicate(format: "identifier == %@ OR label == %@", id, label)).firstMatch
            if one.exists { return one }
        }
        return nil
    }

    /// The page on which the system asks what the app may see. Its place and its names differ between versions of iOS. It
    /// only comes once on a phone, so not when the test gets a second go: then the app reads right away. Says whether it came.
    private func allowHealth() -> Bool {
        func found(_ id: String, _ label: String) -> XCUIElement? {
            for _ in 0..<15 where !button("Read new data").exists {
                if let one = onHealthPage(id, label) { return one }
                sleep(1)
            }
            return nil
        }
        guard let all = found("UIA.Health.AllCategoryButton", "Turn On All") else {
            XCTAssertTrue(button("Read new data").exists, "The page of Health did not come")
            return false
        }
        all.tap()
        sleep(1)
        shoot("health-asks")
        guard let allow = found("UIA.Health.Allow.Button", "Allow") else {
            XCTFail("Nothing to allow with")
            return false
        }
        // A slow virtual iPhone sometimes loses a tap. As long as everything is off, there is nothing to allow.
        for _ in 0..<4 where !allow.isEnabled {
            all.tap()
            sleep(3)
        }
        XCTAssertTrue(allow.isEnabled, "Everything is still off")
        allow.tap()
        return true
    }

    func testTheScannerWorksWithoutACamera() {
        launch("-sample")
        open("food")
        tap("Add food: Breakfast")
        tap("Scan barcode")
        let field = app.textFields["barcode"]
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        type("5449000000996", into: field)
        shoot("food-barcode")
        tap("Search")
        XCTAssertTrue(app.textFields["Amount in grams"].waitForExistence(timeout: 10) || button("Create food").exists)
        shoot("food-barcode-result")
    }

    func testTheCheckInIsRemembered() {
        launch("-sample")
        open("health")
        shoot("health")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS 'How do you feel'")).firstMatch)
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS '4 of 5'")).firstMatch)
        shoot("health-check-in")
        tap("Save")
        see("Measurements")
    }

    func testAnActivityOpensWithItsMapAndWhatTheCoachThinks() {
        launch("-sample", "-track")
        open("health")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Activities'")).firstMatch)
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Running'")).firstMatch)
        see("Map of your route")
        shoot("activity-route")
        // The map is asked from Apple, so somebody chooses that first.
        tap("Show the map")
        sleep(6)
        toTheTop()
        shoot("activity-map")
        XCTAssertTrue(app.descendants(matching: .any)["coachSays"].firstMatch.waitForExistence(timeout: 10))
        find("Average pace")
        find("Every kilometre")
        shoot("activity-laps")
        find("Heart rate zones")
        app.swipeUp()
        shoot("activity-zones")
        toTheTop()
        // On a slow Mac a few swipes stop halfway a long page, with the map behind the bar.
        let map = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Map of your route'")).firstMatch
        for _ in 0..<6 where !map.exists || map.frame.minY < app.frame.minY + 100 { app.swipeDown(velocity: .fast) }
        map.tap()
        sleep(5)
        shoot("activity-map-whole")
        tap("Close")
        see("Map of your route")
    }

    /// Nobody measures how far a strength training goes. With one before it, that once closed the app.
    func testAStrengthTrainingOpensItsPage() {
        launch("-sample", "-gym")
        open("health")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Activities'")).firstMatch)
        for index in [0, 1, 4] {
            let training = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Strength training'")).element(boundBy: index)
            XCTAssertTrue(training.waitForExistence(timeout: 10) && scroll(to: training))
            training.tap()
            XCTAssertTrue(app.descendants(matching: .any)["coachSays"].firstMatch.waitForExistence(timeout: 10), "Training \(index)")
            if index == 0 {
                shoot("activity-gym")
                find("Heart rate zones")
                shoot("activity-gym-zones")
            }
            XCTAssertEqual(app.state, .runningForeground)
            app.navigationBars.buttons.firstMatch.tap()
        }
        // A training that was done in Cadans itself stands in the same list, and opens with its sets.
        let own = app.buttons.matching(NSPredicate(format: "label CONTAINS ' sets'")).firstMatch
        XCTAssertTrue(own.waitForExistence(timeout: 10) && scroll(to: own))
        shoot("activities-own")
        own.tap()
        find("Repeat this workout")
    }

    func testThePhasesOfTheNightFollowTheFinger() {
        launch("-sample")
        open("health")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Sleep'")).firstMatch)
        XCTAssertTrue(app.descendants(matching: .any)["coachSays"].firstMatch.waitForExistence(timeout: 10))
        let night = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH 'Phases'")).firstMatch
        XCTAssertTrue(night.waitForExistence(timeout: 10) && scroll(to: night))
        var seen: [String] = []
        for part in [0.3, 0.5, 0.7, 0.95] {
            let from = night.coordinate(withNormalizedOffset: CGVector(dx: 0.2, dy: 0.7))
            from.press(forDuration: 0.05, thenDragTo: night.coordinate(withNormalizedOffset: CGVector(dx: part, dy: 0.7)), withVelocity: .slow, thenHoldForDuration: 0.3)
            let value = night.value as? String ?? ""
            sleep(1)
            XCTAssertEqual(night.value as? String, value, "It has to stay where the finger let go")
            seen.append(value)
        }
        XCTAssertEqual(Set(seen).count, 4, "Every place has its own phase: \(seen)")
        shoot("night-finger")
    }

    /// A real photo, and the real models that look at it.
    func testAPhotoOfThePlateFillsInAMeal() throws {
        environment["PLATE"] = try XCTUnwrap(Bundle(for: FlowTests.self).path(forResource: "plate", ofType: "jpg"))
        launch("-sample")
        open("food")
        tap("Add food: Dinner")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Take a photo of your plate'")).firstMatch)
        tap("From above")
        shoot("plate-fit")
        tap("What is on it?")
        XCTAssertTrue(app.staticTexts["On your plate"].waitForExistence(timeout: 120))
        sleep(1)
        shoot("plate-result")
        let more = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'More: '")).firstMatch
        XCTAssertTrue(more.waitForExistence(timeout: 5))
        let food = String(more.label.dropFirst("More: ".count))
        tap(more)
        tap("Add to Dinner")
        find(food)
        shoot("plate-added")
    }

    func testAMilestoneIsCheckedAndAppears() {
        launch("-sample")
        open("health")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Milestones'")).firstMatch)
        tap("New milestone")
        tap("Body weight")
        type("50", into: app.textFields["Weight"])
        tap("Save")
        see("too low for your height")
        shoot("milestone-refused")
        app.textFields["Weight"].doubleTap()
        app.textFields["Weight"].typeText("75")
        tap("Save")
        see("Body weight, 75 kg")
        shoot("milestones")
    }

    func testAMissedTrainingGoesToAnotherDay() {
        launch("-sample", "-missed")
        let missed = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Missed: Legs'")).firstMatch
        XCTAssertTrue(missed.waitForExistence(timeout: 20))
        shoot("missed-today")
        tap(missed)
        see("Do it on another day")
        see("The rest of your week stays as it is.")
        shoot("missed-day")
        // The week at the top has a Sunday too, and that one opens the day.
        let sundays = app.buttons.matching(NSPredicate(format: "label == 'Sunday'"))
        tap(sundays.element(boundBy: sundays.count - 1))
        tap("Move to Sunday")
        // The page goes along to the new day.
        see("first planned on Tuesday")
        shoot("missed-moved")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(missed.waitForNonExistence(timeout: 10))
        open("training")
        see("Your week has been rearranged.")
        shoot("missed-training")
        tap("Back to my usual days")
        XCTAssertTrue(missed.waitForExistence(timeout: 10))
        tap(missed)
        tap("Let it go")
        XCTAssertTrue(button("Let it go").waitForNonExistence(timeout: 10))
        tap("Undo")
        see("Do it on another day")
    }

    /// Fifty burpees in between, without a training.
    func testSomethingDoneWithoutATraining() {
        launch("-sample")
        open("training")
        tap("I trained")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'One exercise'")).firstMatch)
        XCTAssertTrue(app.textFields["Reps"].firstMatch.waitForExistence(timeout: 10))
        XCTAssertTrue(isOff("Save"))
        tap("Burpees")
        type("50", into: app.textFields["Reps"].firstMatch)
        shoot("extra-new")
        XCTAssertTrue(button("Save").isHittable, "Save stands above the keyboard")
        tap("Save")
        XCTAssertTrue(button("Save").waitForNonExistence(timeout: 10))
        let row = app.buttons.matching(NSPredicate(format: "label BEGINSWITH '50 × Burpees'")).firstMatch
        XCTAssertTrue(row.waitForExistence(timeout: 5) || scroll(to: row))
        _ = scroll(to: row)
        shoot("extra-history")
        // Today tells it too.
        open("today")
        see("Also done: 50 × Burpees")
        shoot("extra-today")
        // A tap in the history changes it or takes it away.
        open("training")
        _ = scroll(to: row)
        if row.isHittable { tap(row) } else {
            // On iOS 26.5 XCTest does not find this row any more after a look at another part of the app, but a finger does.
            print("##[warning]XCTest could not find the row, so a finger taps on its place")
            row.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        }
        XCTAssertTrue(button("Save").waitForExistence(timeout: 10), "The row did not open")
        type("60", into: app.textFields["Reps"].firstMatch)
        shoot("extra-change")
        tap("Save")
        let changed = app.buttons.matching(NSPredicate(format: "label BEGINSWITH '60 × Burpees'")).firstMatch
        XCTAssertTrue(changed.waitForExistence(timeout: 10))
        XCTAssertTrue(button("Save").waitForNonExistence(timeout: 10))
        tap(changed)
        tap("Delete")
        see("It moves to the trash")
        tap(app.alerts.buttons["Delete"])
        XCTAssertTrue(changed.waitForNonExistence(timeout: 10))
    }

    /// Who saw the card about the week and left the app twice, does not need it any more.
    func testTheCardAboutTheWeekLeaves() {
        launch("-sample", "-sunday")
        let card = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Your week'")).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 20))
        shoot("week-card")
        leave()
        XCTAssertTrue(card.waitForExistence(timeout: 10), "Once is not enough")
        leave()
        XCTAssertTrue(card.waitForNonExistence(timeout: 10))
        see("I trained")
        shoot("week-card-gone")
    }

    private func leave() {
        XCUIDevice.shared.press(.home)
        XCTAssertTrue(app.wait(for: .runningBackground, timeout: 20) || app.state == .runningBackgroundSuspended)
        app.activate()
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 20))
    }

    func testABrokenPageDoesNotCloseTheApp() {
        launch("-sample", "-breaks", "training")
        open("training")
        see("Something went wrong here")
        shoot("broken")
        // The other pages do not notice.
        open("food")
        see("Breakfast")
        XCTAssertFalse(app.descendants(matching: .any)["broken"].firstMatch.exists)
        open("training")
        tap("Tell the maker")
        see("Report a fault")
        tap("See what is sent")
        see("[broke] IllegalArgumentException")
        see("Page: training")
        shoot("broken-tell")
        tap("Do not send")
        tap("Try again")
        see("Exercises")
        XCTAssertFalse(app.descendants(matching: .any)["broken"].firstMatch.exists)
    }

    func testAsksToTellTheMakerAfterTheAppStopped() {
        launch("-sample", "-stopped")
        see("Cadans stopped unexpectedly last time")
        shoot("stopped")
        tap("See what is sent")
        see("[stopped] SIGTRAP")
        see("HealthBook#night")
        tap("Do not send")
        XCTAssertTrue(button("Do not send").waitForNonExistence(timeout: 10))
        see("Start workout")
    }

    func testTodayAndSettingsTellAboutANewerVersion() {
        launch("-sample", "-newer")
        see("Cadans 0.4.0 is here")
        XCTAssertTrue(button("Download").exists)
        shoot("update-today")
        tap("What is new")
        see("A page that did not exist before.")
        shoot("update-page")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        tap("Settings")
        see("Cadans 0.4.0 is here")
        shoot("update-settings")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'New versions'")).firstMatch)
        see("Install it over this one")
    }

    func testTellsWhatIsNewAfterAnUpdate() {
        launch("-sample", "-updated")
        see("New in Cadans")
        shoot("update-news")
        tap("Close")
        XCTAssertTrue(button("Close").waitForNonExistence(timeout: 10))
        see("Start workout")
    }
}
