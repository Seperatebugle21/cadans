import CadansCore
import SwiftUI
import UniformTypeIdentifiers

extension UTType {
    static let cadansBackup = UTType(exportedAs: "app.cadans.backup", conformingTo: .json)
}

/// Text that the system file picker saves.
struct TextFile: FileDocument {
    static let readableContentTypes: [UTType] = [.json, .cadansBackup, .commaSeparatedText]
    var text: String

    init(text: String) { self.text = text }

    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents, let text = String(data: data, encoding: .utf8) else { throw CocoaError(.fileReadCorruptFile) }
        self.text = text
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper { FileWrapper(regularFileWithContents: Data(text.utf8)) }
}

extension Error {
    /// The exception behind an error that came out of the Kotlin core.
    var fromKotlin: Any? { (self as NSError).userInfo["KotlinException"] }
}

/// A password that can be made visible. SwiftUI has no single field for both.
struct PasswordField: View {
    @Environment(AppModel.self) private var app
    let label: String
    @Binding var text: String
    var new = false
    @State private var shown = false

    var body: some View {
        HStack {
            Group { if shown { TextField(label, text: $text) } else { SecureField(label, text: $text) } }
                .textContentType(new ? .newPassword : .password)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            Button { shown.toggle() } label: { Image(systemName: shown ? "eye.slash" : "eye").frame(width: 44, height: 36) }
                .buttonStyle(.borderless)
                .accessibilityLabel(app.t[.showPassword])
                .accessibilityAddTraits(shown ? .isSelected : [])
        }
    }
}

private struct PasswordSheet: View {
    @Environment(AppModel.self) private var app
    let title: String
    let action: String
    let minimum: Int
    let new: Bool
    /// Returns what went wrong, or nil when the sheet can close.
    let onDone: (String) async -> String?
    @Environment(\.dismiss) private var dismiss
    @State private var password = ""
    @State private var problem: String?
    @State private var busy = false

    var body: some View {
        let t = app.t
        SheetFrame(title: title, action: busy ? t[.loading] : action, enabled: !busy && password.count >= minimum, onAction: go) {
            Form {
                Section {
                    PasswordField(label: t[.backupPassword], text: $password, new: new)
                } footer: {
                    if let problem { Text(problem).foregroundStyle(Palette.danger) } else if minimum > 1 && password.count < minimum { Text(t.with(key: .passwordTooShort, first: minimum)) }
                }
            }
        }
        .presentationDetents([.medium])
        .interactiveDismissDisabled(busy)
    }

    private func go() {
        busy = true
        Task {
            problem = await onDone(password)
            busy = false
            if problem == nil { dismiss() }
        }
    }
}

/// Picks a backup file, asks the password and shows what was restored.
struct RestoreButton: View {
    @Environment(AppModel.self) private var app
    let title: String
    @State private var picking = false
    @State private var file: String?
    @State private var asking = false
    @State private var message: String?

    var body: some View {
        let t = app.t
        Button(title) { picking = true }
            .buttonStyle(.borderless)
            .fileImporter(isPresented: $picking, allowedContentTypes: [.cadansBackup, .json, .data]) { result in
                guard case let .success(url) = result else { return }
                let open = url.startAccessingSecurityScopedResource()
                defer { if open { url.stopAccessingSecurityScopedResource() } }
                file = try? String(contentsOf: url, encoding: .utf8)
                if file == nil { message = t[.notABackup] } else { asking = true }
            }
            .sheet(isPresented: $asking) { PasswordSheet(title: t[.restoreBackup], action: t[.restore], minimum: 1, new: false, onDone: restore) }
        if let message { Quiet(message) }
    }

    private func restore(_ password: String) async -> String? {
        let t = app.t
        guard let file else { return t[.notABackup] }
        do {
            let done = try await app.core.backup.restore(file: file, password: password)
            message = t.with(key: .restoreDone, first: done.added, second: done.alreadyThere, third: done.keptNewer)
            return nil
        } catch {
            return t[error.fromKotlin is WrongSecretException ? .wrongPassword : .notABackup]
        }
    }
}

struct BackupScreen: View {
    @Environment(AppModel.self) private var app
    @State private var asking = false
    @State private var file: TextFile?
    @State private var name = ""
    @State private var type = UTType.cadansBackup
    @State private var saving = false
    @State private var message: String?
    @State private var erasing = false

    var body: some View {
        let t = app.t
        Form {
            if let message { Text(message).font(.headline).foregroundStyle(Palette.accent) }
            Section {
                Button(t[.makeBackup]) { asking = true }
                RestoreButton(title: t[.restoreBackup])
            } footer: { Text(t[.backupBody]) }
            Section {
                Button(t[.exportData]) {
                    let core = app.core
                    Task { save(await Task.detached { core.backup.export() }.value, "cadans-export-\(core.today.iso).json", .json) }
                }
            } footer: { Text(t[.exportBody]) }
            Section { Button(t[.eraseDevice], role: .destructive) { erasing = true }.foregroundStyle(Palette.danger) }
        }
        .navigationTitle(t[.backupTitle])
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $asking) {
            PasswordSheet(title: t[.makeBackup], action: t[.continue_], minimum: Int(Backup.companion.MIN_PASSWORD), new: true) { password in
                do {
                    let text = try await app.core.backup.create(password: password)
                    // The file picker can only open once this sheet has gone.
                    Task {
                        try? await Task.sleep(for: .milliseconds(500))
                        save(text, "cadans-\(app.core.today.iso).cadans", .cadansBackup)
                    }
                    return nil
                } catch { return t[.saveFailed] }
            }
        }
        .fileExporter(isPresented: $saving, document: file, contentType: type, defaultFilename: name) { result in
            if case .success = result { message = t[.saved] } else { message = t[.saveFailed] }
            file = nil
        }
        .confirm(t[.eraseDevice], t[.eraseDeviceBody], action: t[.erase], shown: $erasing) { app.core.eraseThisDevice() }
    }

    private func save(_ text: String, _ name: String, _ type: UTType) {
        file = TextFile(text: text)
        self.name = name
        self.type = type
        saving = true
    }
}
