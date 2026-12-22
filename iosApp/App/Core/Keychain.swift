import CadansCore
import Foundation
import Security

/// Keeps the sync key and the session. The items never leave this device, not even in a backup of it.
final class Keychain: SecretStore {
    private let service: String

    init(service: String = "app.cadans") { self.service = service }

    private func query(_ name: String) -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: name]
    }

    func read(name: String) -> String? {
        var query = query(name)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess, let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func write(name: String, value: String?) {
        let query = query(name)
        guard let value else {
            SecItemDelete(query as CFDictionary)
            return
        }
        let content: [String: Any] = [
            kSecValueData as String: Data(value.utf8),
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ]
        if SecItemUpdate(query as CFDictionary, content as CFDictionary) == errSecItemNotFound {
            SecItemAdd(query.merging(content) { $1 } as CFDictionary, nil)
        }
    }
}
