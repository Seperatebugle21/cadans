import CadansCore
import Foundation

/// A folder that the user picked in Files: on the phone, in iCloud Drive or in another app.
/// iOS remembers the permission in a bookmark, which is kept as text.
final class PickedFolder: BackupFolder {
    let url: URL
    /// Set when the folder moved and iOS wants a new bookmark.
    private(set) var newToken: String?

    init(url: URL) { self.url = url }

    init?(token: String) {
        var stale = false
        guard let data = Data(base64Encoded: token), let url = try? URL(resolvingBookmarkData: data, bookmarkDataIsStale: &stale) else { return nil }
        self.url = url
        if stale { newToken = self.token() }
    }

    func token() -> String? { inside { try $0.bookmarkData().base64EncodedString() } }

    func names() -> [String]? {
        inside { folder in
            try FileManager.default.contentsOfDirectory(atPath: folder.path).map { name in
                // iCloud Drive names a file that is only in the cloud ".name.icloud".
                name.hasPrefix(".") && name.hasSuffix(".icloud") ? String(name.dropFirst().dropLast(7)) : name
            }
        }
    }

    func write(name: String, text: String) -> Bool {
        let data = Data(text.utf8)
        return change(name, .forReplacing) { file in
            try data.write(to: file, options: .atomic)
            return try Data(contentsOf: file) == data
        }
    }

    func delete(name: String) -> Bool {
        change(name, .forDeleting) { file in
            try FileManager.default.removeItem(at: file)
            return true
        }
    }

    /// The coordinator keeps iCloud and other apps from touching the file at the same moment.
    private func change(_ name: String, _ options: NSFileCoordinator.WritingOptions, _ action: (URL) throws -> Bool) -> Bool {
        inside { folder in
            var done = false
            var problem: NSError?
            NSFileCoordinator().coordinate(writingItemAt: folder.appending(path: name), options: options, error: &problem) { done = (try? action($0)) ?? false }
            return done
        } ?? false
    }

    private func inside<Result>(_ action: (URL) throws -> Result) -> Result? {
        let open = url.startAccessingSecurityScopedResource()
        defer { if open { url.stopAccessingSecurityScopedResource() } }
        return try? action(url)
    }
}

extension AppModel {
    /// Tells whether it worked. The core also remembers it, so that the settings can say so.
    @discardableResult
    func backUp() async -> Bool {
        let auto = core.autoBackup
        guard let state = auto.state else { return false }
        let folder = PickedFolder(token: state.folder)
        if let token = folder?.newToken { auto.move(folder: token, folderName: state.folderName) }
        return (try? await auto.run(folder: folder ?? PickedFolder(url: URL(filePath: "/nowhere"))).boolValue) ?? false
    }

    func backUpWhenDue() async {
        let auto = core.autoBackup
        if await Task.detached(operation: { auto.due() }).value { await backUp() }
    }
}
