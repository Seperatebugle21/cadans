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

    /// The place that the app and its widgets share. A tool that signs the app with somebody's own Apple ID gives it
    /// another name, because the name has to be unique at Apple. The signature that comes with the app says which.
    static let group: String = {
        let own = "group.app.cadans"
        let signed = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision").flatMap { try? Data(contentsOf: $0) }.map(groups(inProfile:)) ?? []
        let named = signed.sorted { ($0.contains(own) ? 0 : 1, $0) < ($1.contains(own) ? 0 : 1, $1) }
        return ([own] + named).first { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) != nil } ?? own
    }()

    /// The shared groups in a provisioning profile: a property list inside a signed file.
    static func groups(inProfile data: Data) -> [String] {
        guard let start = data.range(of: Data("<?xml".utf8)), let end = data.range(of: Data("</plist>".utf8), in: start.lowerBound..<data.endIndex),
              let list = try? PropertyListSerialization.propertyList(from: data[start.lowerBound..<end.upperBound], format: nil) as? [String: Any],
              let rights = list["Entitlements"] as? [String: Any] else { return [] }
        return rights["com.apple.security.application-groups"] as? [String] ?? []
    }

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
