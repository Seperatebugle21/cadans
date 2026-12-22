import Foundation

/// The places that the app and its widgets share. Normally that is the folder of an app group. Whoever signs the app
/// with an own certificate may get that group under another name, or not at all. Then the shared part of the keychain
/// is left, which most signatures do have. The app writes to every place and the widgets read what they can reach.
enum SharedPlace {
    private static let file = "widgets.json"
    private static let own = "group.app.cadans"

    static let folders: [URL] = {
        let groups = names("com.apple.security.application-groups")
        return ([own] + groups.filter { $0 != own }).compactMap { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) }
    }()

    /// The parts of the keychain that stand in the signature. Without any, everything stays with the program itself.
    static let keys: [String] = names("keychain-access-groups")

    static var count: Int { folders.count + (keys.isEmpty ? 0 : 1) }

    static func read() -> [Data] {
        var found = folders.compactMap { try? Data(contentsOf: $0.appendingPathComponent(file)) }
        if !keys.isEmpty {
            var item: CFTypeRef?
            let query = query.merging([kSecReturnData as String: true, kSecMatchLimit as String: kSecMatchLimitOne]) { $1 }
            if SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess, let data = item as? Data { found.append(data) }
        }
        return found
    }

    /// Nothing means: take it away. Returns whether at least one place took it.
    static func write(_ data: Data?) -> Bool {
        var done = false
        for folder in folders {
            let url = folder.appendingPathComponent(file)
            if let data { done = (try? data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])) != nil || done } else { done = (try? FileManager.default.removeItem(at: url)) != nil || done }
        }
        guard !keys.isEmpty else { return done }
        guard let data else { return SecItemDelete(query as CFDictionary) == errSecSuccess || done }
        let content: [String: Any] = [kSecValueData as String: data, kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly]
        if SecItemUpdate(query as CFDictionary, content as CFDictionary) == errSecSuccess { return true }
        for key in keys {
            let item = query.merging(content) { $1 }.merging([kSecAttrAccessGroup as String: key]) { $1 }
            done = SecItemAdd(item as CFDictionary, nil) == errSecSuccess || done
        }
        return done
    }

    /// Without the name of a group iOS looks in all of them that this program may use.
    private static var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: "app.cadans.widgets", kSecAttrAccount as String: file]
    }

    // MARK: What the signature allows

    /// The program itself knows best. The profile next to it says it too, sometimes only the one of the app around the widgets.
    private static func names(_ right: String) -> [String] {
        var found: [String] = []
        let program = Bundle.main.executableURL.flatMap { try? Data(contentsOf: $0, options: .alwaysMapped) }.map(rights(inProgram:)) ?? [:]
        found += program[right] as? [String] ?? []
        let here = Bundle.main.bundleURL
        for folder in [here, here.deletingLastPathComponent().deletingLastPathComponent()] {
            guard let profile = try? Data(contentsOf: folder.appendingPathComponent("embedded.mobileprovision")) else { continue }
            // The profile only tells what is allowed. For the keychain the program has to ask for it as well.
            if right == "com.apple.security.application-groups" { found += rights(inProfile: profile)[right] as? [String] ?? [] }
        }
        return found.reduce(into: []) { if !$0.contains($1) { $0.append($1) } }
    }

    /// A provisioning profile is a property list inside a signed file.
    static func rights(inProfile data: Data) -> [String: Any] {
        guard let start = data.range(of: Data("<?xml".utf8)), let end = data.range(of: Data("</plist>".utf8), in: start.lowerBound..<data.endIndex) else { return [:] }
        return list(data[start.lowerBound..<end.upperBound])["Entitlements"] as? [String: Any] ?? [:]
    }

    /// The rights at the end of a program for one kind of processor, where its signature stands.
    static func rights(inProgram data: Data) -> [String: Any] {
        func little(_ at: Int) -> Int? { bytes(at).map { $0.reversed().reduce(0) { $0 << 8 | Int($1) } } }
        func big(_ at: Int) -> Int? { bytes(at).map { $0.reduce(0) { $0 << 8 | Int($1) } } }
        func bytes(_ at: Int) -> Data? { at >= 0 && at + 4 <= data.count ? data.subdata(in: data.startIndex + at..<data.startIndex + at + 4) : nil }

        guard little(0) == 0xFEED_FACF, let commands = little(16), commands < 10_000 else { return [:] }
        var at = 32
        for _ in 0..<commands {
            guard let kind = little(at), let size = little(at + 4), size >= 8 else { return [:] }
            defer { at += size }
            guard kind == 0x1D, let signature = little(at + 8), big(signature) == 0xFADE_0CC0, let parts = big(signature + 8), parts < 1000 else { continue }
            for part in 0..<parts {
                guard let offset = big(signature + 12 + part * 8 + 4), big(signature + offset) == 0xFADE_7171, let length = big(signature + offset + 4), length > 8 else { continue }
                let from = data.startIndex + signature + offset
                guard from + length <= data.endIndex else { continue }
                return list(data.subdata(in: from + 8..<from + length))
            }
        }
        return [:]
    }

    private static func list(_ data: Data) -> [String: Any] {
        (try? PropertyListSerialization.propertyList(from: data, format: nil)) as? [String: Any] ?? [:]
    }
}
