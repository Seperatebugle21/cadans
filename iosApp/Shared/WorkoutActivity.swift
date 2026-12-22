import ActivityKit
import AppIntents
import Foundation

/// The running workout on the lock screen and in the Dynamic Island.
struct WorkoutAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        var done: Int
        var all: Int
        /// "7 of 18 sets", in the user's language.
        var progress: String
        var restStarts: Date?
        var restEnds: Date?
        var next: String?
    }

    var name: String
    var started: Date
    var restLabel: String
    var skipLabel: String
    var moreLabel: String
    var restOverLabel: String
}

/// The buttons run in the app's process, which puts its own actions here when it starts.
@MainActor
enum RestCommands {
    static var skip: () -> Void = {}
    static var more: () -> Void = {}
}

struct SkipRestIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Skip rest"
    static let isDiscoverable = false

    func perform() async throws -> some IntentResult {
        await RestCommands.skip()
        return .result()
    }
}

struct MoreRestIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "30 seconds more rest"
    static let isDiscoverable = false

    func perform() async throws -> some IntentResult {
        await RestCommands.more()
        return .result()
    }
}
