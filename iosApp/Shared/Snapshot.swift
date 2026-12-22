import Foundation

/// What the widgets show. The app writes it after every change, already in the user's language,
/// so the widgets never have to open the database.
struct Snapshot: Codable, Equatable {
    struct Food: Codable, Equatable {
        var title: String
        var energy: Int
        var goal: Int?
        /// "1 240", "/ 2 300 kcal" and "Protein 84 / 140 g", formatted by the app.
        var energyText: String
        var goalText: String
        var proteinText: String
        /// The same two lines for a day on which nothing is logged yet.
        var freshEnergyText: String
        var freshProteinText: String
    }

    struct Training: Codable, Equatable {
        var title: String
        var name: String
        var weekStart: Date
        /// Minutes for Monday to Sunday.
        var minutes: [Double]
        var letters: [String]
        var spoken: String
    }

    var day: Date
    var food: Food
    var training: Training

    static let group = "group.app.cadans"
    private static var url: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?.appendingPathComponent("widgets.json")
    }

    static func read() -> Snapshot? {
        guard let url, let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(Snapshot.self, from: data)
    }

    /// Returns false when nothing changed or when the app was signed without its app group.
    static func write(_ snapshot: Snapshot?) -> Bool {
        guard let url, snapshot != read() else { return false }
        guard let snapshot else { return (try? FileManager.default.removeItem(at: url)) != nil }
        guard let data = try? JSONEncoder().encode(snapshot) else { return false }
        return (try? data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])) != nil
    }
}
