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

    /// What there is to do on a day, or why there is nothing.
    struct Glance: Codable, Equatable {
        struct Line: Codable, Equatable {
            var symbol: String
            var text: String
        }

        var day: Date
        var title: String
        var lines: [Line]
        /// The training after that.
        var next: String?
    }

    var day: Date
    var food: Food
    var training: Training
    /// Today and the days after it, because a widget cannot ask the app what a new day brings. An older version of the app did not write them.
    var days: [Glance]?

    static func read() -> Snapshot? {
        SharedPlace.read().compactMap { try? JSONDecoder().decode(Kept.self, from: $0) }.max { $0.at < $1.at }?.snapshot
    }

    /// Returns false when nothing changed or when the app was signed without anything to share.
    static func write(_ snapshot: Snapshot?) -> Bool {
        let there = SharedPlace.read().compactMap { try? JSONDecoder().decode(Kept.self, from: $0) }
        guard let snapshot else { return SharedPlace.write(nil) && !there.isEmpty }
        guard there.count < SharedPlace.count || there.contains(where: { $0.snapshot != snapshot }) else { return false }
        guard let data = try? JSONEncoder().encode(Kept(at: .now, snapshot: snapshot)) else { return false }
        return SharedPlace.write(data)
    }

    /// With the moment, because one of the places can be left over from an earlier signature.
    private struct Kept: Codable {
        var at: Date
        var snapshot: Snapshot
    }
}
