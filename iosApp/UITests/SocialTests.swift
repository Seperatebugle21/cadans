import XCTest

/// What somebody with friends sees without a connection. The requests themselves are tested against a real server.
final class SocialTests: AppTestCase {
    private let offline = "No connection. You see what was known last."

    private func openFriends(_ extra: String...) {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-language", "en"] + extra
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        tap("Settings")
        tap("Friends")
    }

    private func starting(_ words: String) -> XCUIElement { app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", words)).firstMatch }

    private func back() { app.navigationBars.buttons.element(boundBy: 0).tap() }

    private func keep(_ name: String) {
        sleep(1)
        shoot(name)
    }

    func testFriendsAndPostsStayReadable() {
        openFriends()
        see(offline)
        see("Dries")
        keep("friends")
        app.swipeUp()
        see("Finally over the 100. Thanks for the push, Bram!")
        keep("friends-posts")
        tap(starting("2 comments"))
        // What was said below it only comes with a connection.
        see("Comments")
        see(offline)
        keep("post")
        back()
        toTheTop()
        tap("Challenges")
        keep("friends-challenges")
        tap("Friends")
        // Not the challenge to which Bram invites, higher up.
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Bram' AND NOT label CONTAINS 'invites'")).firstMatch)
        tap("Report")
        XCTAssertFalse(button("Send").isEnabled)
        tap(starting("Harassment"))
        keep("friend-report")
        tap("Send")
        see(offline)
        keep("friends-people")
    }

    func testAChallengeShowsWhoReachedWhat() {
        openFriends("-theme", "dark")
        tap("Challenges")
        tap(starting("3 workouts a week"))
        see("Bram")
        keep("challenge")
        app.swipeUp()
        keep("challenge-below")
        back()
        tap(starting("100 × Push-ups a day"))
        XCTAssertFalse(button("Save").isEnabled)
        tap("+25")
        XCTAssertTrue(button("Save").isEnabled)
        keep("challenge-enter")
        tap("Save")
        see(offline)
        app.swipeUp()
        keep("challenge-confirm")
    }

    func testANewChallengeStartsFromAReadyOne() {
        openFriends()
        tap("Challenges")
        tap("New challenge")
        keep("challenge-presets")
        tap("Make your own")
        keep("challenge-new")
        tap("Bram")
        tap(starting("More"))
        app.swipeUp()
        keep("challenge-rules")
        tap("Send invitations")
        XCTAssertTrue(app.staticTexts[offline].waitForExistence(timeout: 10))
    }

    func testAChallengeOnToday() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-language", "en"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        // It asks something today, so it comes right after the training.
        let all = button("All 9 done")
        for _ in 0..<4 where !all.isHittable { app.swipeUp() }
        see("Push-ups: 1 more every day")
        see("still to do today")
        keep("today-friends")
        all.tap()
        see(offline)
    }

    func testASentenceBecomesAChallenge() {
        openFriends()
        tap("Challenges")
        tap("New challenge")
        let field = app.textFields["say-challenge"].exists ? app.textFields["say-challenge"] : app.textViews["say-challenge"]
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        keep("challenge-say")
        field.tap()
        field.typeText("something nice")
        tap("Make it")
        XCTAssertTrue(starting("Make it").isEnabled)
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'I do not get that yet'")).firstMatch.waitForExistence(timeout: 5))
        field.tap()
        field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 20) + "one more push-up every day for a year with Bram")
        tap("Make it")
        see("This is what I understood. Change what is not right.")
        keep("challenge-read")
        for _ in 0..<5 where !app.staticTexts["365"].exists { app.swipeUp() }
        app.swipeUp()
        keep("challenge-grows")
    }

    func testAGroupAndTheNews() {
        openFriends()
        tap(starting("News"))
        keep("news")
        back()
        tap("Friends")
        tap(starting("Sunday runners"))
        see("Cold but worth it. Who joins on Sunday?")
        keep("group")
        tap(starting("4 people"))
        see("Organizer")
        keep("group-people")
        tap(starting("Hanne"))
        tap("Remove from group")
        see("The posts of Hanne in this group disappear too.")
        keep("group-remove")
    }

    /// The pages for who runs the app, with fixed answers in place of the server.
    func testAnAdminSeesReportsAndLetsSomebodyIn() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-admin", "-language", "en"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        tap("Settings")
        tap(starting("Reports"))
        see("You are far too weak for this")
        keep("admin-reports")
        tap("Give a warning")
        see("Reason. The person reads this.")
        keep("admin-warning")
        back()
        tap(starting("Feedback from people"))
        see("Can the rest timer make a different sound?")
        see("IllegalStateException · Activity")
        keep("admin-feedback")
        back()
        tap(starting("New products"))
        see("Oma's koekjes")
        keep("admin-products")
        back()
        tap("Everybody with an account")
        see("bram@example.com")
        keep("admin-people")
        tap(starting("Bram"))
        find("Encrypted data")
        keep("admin-person")
        back()
        back()
        tap("Let somebody back in")
        type("bram@example.com", into: app.textFields["E-mail"].firstMatch)
        tap("Search")
        tap("Let in")
        see("can sign in without a code")
        keep("admin-let-in")
        back()
        tap("The server")
        see("128")
        keep("admin-server")
    }

    /// Somebody with data on the server signs in on a new phone, with a wrong code first.
    func testANewPhoneAsksForTheCodeFromTheMail() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-newphone", "-language", "en"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        tap("Settings")
        tap(starting("Account and sync"))
        type("anna@example.com", into: app.textFields["E-mail"].firstMatch)
        type("a-long-password", into: app.secureTextFields["Password"].firstMatch)
        app.typeText("\n")
        tap("Sign in")
        see("Enter the code from your e-mail")
        see("We sent a code to anna@example.com")
        keep("account-mail-code")
        let field = app.textFields["Code from the e-mail"].firstMatch
        type("111", into: field)
        tap("Continue")
        see("This code is not correct")
        field.tap()
        field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 5) + "12345678")
        tap("Continue")
        see("The server keeps your key for this")
        keep("account-signed-in")
        XCTAssertTrue(app.switches["Code by e-mail on a new device"].firstMatch.exists)

        // The account goes away with another code from the e-mail, and not before.
        tap("Delete account")
        see("This removes your account and all synced data from the server at once. The data on this device stays.")
        tap("Send me a code")
        see("We sent a code to anna@example.com. Type it here to delete your account.")
        keep("account-delete")
        type("12345678", into: app.textFields["Code from the e-mail"].firstMatch)
        tap("Delete account")
        XCTAssertTrue(app.textFields["E-mail"].firstMatch.waitForExistence(timeout: 10))
    }

    private func openOnline() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-online", "-language", "en"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
    }

    func testAFriendWhoStillHasToDoItGetsAFewWords() {
        openOnline()
        tap("Settings")
        tap("Friends")
        tap("Challenges")
        tap(starting("100 × Push-ups a day"))
        tap("Encourage")
        see("Hanne")
        keep("challenge-encourage")
        tap("Mine is done. Now you!")
        see("Sent")
        keep("challenge-encouraged")
    }

    func testARoutineGoesToAFriend() {
        openOnline()
        open("training")
        tap(starting("More: "))
        tap("Send to a friend")
        see("Your friends see the exercises, sets and repetitions and take the routine over with one tap. Your days and weights stay with you.")
        XCTAssertFalse(button("Send").isEnabled)
        tap(starting("Bram"))
        keep("routine-send")
        tap("Send")
        see("Sent to Bram.")
        keep("routine-sent")
        tap("Done")
        XCTAssertTrue(starting("More: ").waitForExistence(timeout: 5))
    }

    func testARoutineOfAFriendIsTakenOver() {
        openOnline()
        tap("Settings")
        tap("Friends")
        tap(starting("Hanne sent you a routine"))
        see("Wall push")
        keep("routine-look")
        tap("Take it over")
        see("It is with your routines now.")
        keep("routine-taken")
        tap("Choose days")
        XCTAssertTrue(app.textFields.matching(NSPredicate(format: "value == 'Chest at home'")).firstMatch.waitForExistence(timeout: 5))
    }

    func testACodeIsShownAndSomebodyUsesIt() {
        openOnline()
        tap("Settings")
        tap("Friends")
        tap("Friends")
        tap("Add a friend")
        tap("Make a code")
        see("ABCDE-23456")
        XCTAssertTrue(app.images["QR code for your friend"].firstMatch.exists)
        keep("friend-code")
        see("Nora")
        // Dries stands above her.
        tap(app.buttons.matching(NSPredicate(format: "label == 'Accept'")).element(boundBy: 1))
        see("Nora is now your friend")
        keep("friend-yes")
        // A whole message that somebody pasted or typed.
        type("My code for Cadans: BCDEF-34567", into: app.textFields["friend-code"].firstMatch)
        XCTAssertTrue(button("Ask to be friends").isEnabled)
        tap("Ask to be friends")
        XCTAssertTrue(button("Add a friend").waitForExistence(timeout: 5))
    }

    func testAWeekIsSharedByChoice() {
        openOnline()
        open("health")
        tap(starting("Your week"))
        XCTAssertTrue(isOff("Week after"), "Nothing comes after this week")
        keep("week")
        tap("Week before")
        let on = XCTNSPredicateExpectation(predicate: NSPredicate(format: "isEnabled == true"), object: button("Week after"))
        XCTAssertEqual(XCTWaiter().wait(for: [on], timeout: 10), .completed)
        see("the week before")
        see("Time trained")
        keep("week-before")
        tap("Share")
        see("Choose what friends see. Your weight and what you eat are never part of it.")
        keep("week-share")
        tap("Share with friends")
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'My week,'")).firstMatch.waitForExistence(timeout: 5))
        keep("week-post")
    }

    func testAProductThatNobodyKnowsGoesToTheAdmins() {
        openOnline()
        open("food")
        tap("Add food: Breakfast")
        tap("Scan barcode")
        type("9876543210982", into: app.textFields["barcode"])
        tap("Search")
        see("This product is not in the database yet")
        tap("Create food")
        type("Oma's koekjes", into: app.textFields["Name"].firstMatch)
        type("480", into: app.textFields["Energy"].firstMatch)
        XCTAssertTrue(scroll(to: app.switches.matching(NSPredicate(format: "label BEGINSWITH 'Share this product'")).firstMatch))
        keep("product-share")
        tap("Save")
        XCTAssertTrue(app.textFields["Amount in grams"].waitForExistence(timeout: 10))
    }

    /// Nobody else sees that these pages exist.
    func testOnlyAnAdminSeesTheDeveloperPages() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-language", "en"]
        app.launch()
        XCTAssertTrue(part("today").waitForExistence(timeout: 20))
        tap("Settings")
        for _ in 0..<5 { app.swipeUp(velocity: .fast) }
        XCTAssertFalse(app.staticTexts["Developer"].exists)
        XCTAssertFalse(starting("Everybody with an account").exists)
    }

    /// Push-ups for a challenge also stand in the training of that day.
    func testOwnPushUpsStandInTheTraining() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-language", "en"]
        app.launch()
        open("training")
        find("40 × Push-ups")
        keep("training-diary")
        XCTAssertTrue(app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'For a challenge'")).firstMatch.exists)
    }

    func testANewPostCanShowAWorkout() {
        openFriends("-theme", "dark")
        tap(starting("How did it go?"))
        XCTAssertFalse(button("Post").isEnabled)
        tap("Add a workout")
        keep("post-cards")
        tap(app.buttons.matching(NSPredicate(format: "label CONTAINS %@", " sets")).firstMatch)
        keep("post-new")
        XCTAssertTrue(button("Post").isEnabled)
    }

    func testAReportAboutAStopGoesToTheMakerAfterAYes() {
        app = XCUIApplication()
        app.launchArguments = ["-sample", "-friends", "-online", "-stopped", "-language", "en"]
        app.launch()
        see("Cadans stopped unexpectedly last time")
        tap("Send")
        see("Thank you. The maker gets it now.")
        keep("stopped-sent")
        tap("Close")
    }
}
