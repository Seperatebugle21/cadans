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
}
