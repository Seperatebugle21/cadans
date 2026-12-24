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
    @Environment(\.ground) private var ground
    let label: String
    @Binding var text: String
    var new = false
    @State private var shown = false

    var body: some View {
        HStack {
            Group { if shown { Words(label, text: $text) } else { SecureField(label, text: $text, prompt: Text(label).foregroundStyle(ground.quiet)).accessibilityLabel(label) } }
                .textContentType(new ? .newPassword : .password)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            Button { shown.toggle() } label: { Image(systemName: shown ? "eye.slash" : "eye").font(.system(size: 17, weight: .bold)).frame(width: 44, height: 36).contentShape(Rectangle()) }
                .buttonStyle(.plain)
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
    @Environment(\.ground) private var ground
    @State private var password = ""
    @State private var problem: String?
    @State private var busy = false

    var body: some View {
        let t = app.t
        SheetFrame(title: title, action: busy ? t[.loading] : action, enabled: !busy && password.count >= minimum, onAction: go) {
            Fields {
                Section {
                    PasswordField(label: t[.backupPassword], text: $password, new: new)
                } footer: {
                    if let problem { Text(problem).look(.note).foregroundStyle(ground.error) } else if minimum > 1 && password.count < minimum { Quiet(t.with(key: .passwordTooShort, first: minimum)) }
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
            .fileImporter(isPresented: $picking, allowedContentTypes: [.cadansBackup, .json, .data]) { result in
                guard case let .success(url) = result else { return }
                let open = url.startAccessingSecurityScopedResource()
                defer { if open { url.stopAccessingSecurityScopedResource() } }
                file = try? String(contentsOf: url, encoding: .utf8)
                if file == nil { message = t[.notABackup] } else { afterPicker { asking = true } }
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

/// iOS can forget a sheet that is asked for while the file picker still closes, and the picker does not say when it has gone.
@MainActor
private func afterPicker(_ open: @escaping () -> Void) {
    Task {
        try? await Task.sleep(for: .milliseconds(700))
        open()
    }
}

/// Off, or with the folder and the last time it worked.
private struct AutomaticBackup: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var state: AutoBackupState?
    @State private var picking = false
    @State private var picked: PickedFolder?
    @State private var asking = false
    @State private var busy = false

    var body: some View {
        let t = app.t
        Part(title: t[.autoBackup]) {
            if let state {
                if state.failing { Text(t[.autoBackupFails]).foregroundStyle(ground.error) }
                LabeledContent(t[.autoBackupFolder], value: state.folderName)
                LabeledContent(t[.autoBackupLast]) {
                    if busy { ProgressView().accessibilityLabel(t[.loading]) } else { Text(state.lastMs.map { t.relative(day: app.core.store.now.dayOf(epochMs: $0.int64Value)) } ?? "–") }
                }
                Button(t[.autoBackupNow]) { run {} }.disabled(busy)
                choose(t[.autoBackupOther])
                Button(t[.turnOff]) {
                    app.core.autoBackup.turnOff()
                    self.state = nil
                }
                .disabled(busy)
            } else { choose(t[.autoBackupChoose]) }
        } foot: { Text(state == nil ? "\(t[.autoBackupBody])\n\n\(t[.autoBackupWhere])" : t[.autoBackupBody]) }
            .onAppear { state = app.core.autoBackup.state }
    }

    private func choose(_ title: String) -> some View {
        Button(title) { picking = true }
            .disabled(busy)
            .fileImporter(isPresented: $picking, allowedContentTypes: [.folder]) { result in
                guard case let .success(url) = result else { return }
                let folder = PickedFolder(url: url)
                if state == nil {
                    picked = folder
                    afterPicker { asking = true }
                } else if let token = folder.token() { run { app.core.autoBackup.move(folder: token, folderName: url.lastPathComponent) } }
            }
            .sheet(isPresented: $asking) {
                PasswordSheet(title: app.t[.autoBackup], action: app.t[.continue_], minimum: Int(Backup.companion.MIN_PASSWORD), new: true) { password in
                    guard let folder = picked, let token = folder.token() else { return app.t[.saveFailed] }
                    do { try await app.core.autoBackup.turnOn(password: password, folder: token, folderName: folder.url.lastPathComponent) } catch { return app.t[.saveFailed] }
                    run {}
                    return nil
                }
            }
    }

    private func run(_ prepare: () -> Void) {
        prepare()
        state = app.core.autoBackup.state
        busy = true
        Task {
            await app.backUp()
            state = app.core.autoBackup.state
            busy = false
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
    /// A backup that still needs a place.
    @State private var made: String?
    @State private var message: String?
    @State private var erasing = false

    var body: some View {
        let t = app.t
        Board(title: t[.backupTitle]) {
            if let message { Text(message).look(.name) }
            Section {
                Button(t[.makeBackup]) { asking = true }
                RestoreButton(title: t[.restoreBackup])
            } footer: { Quiet(t[.backupBody]) }
            AutomaticBackup()
            Section {
                Button(t[.exportData]) {
                    let core = app.core
                    Task { save(await Task.detached { core.backup.export() }.value, "cadans-export-\(core.today.iso).json", .json) }
                }
            } footer: { Quiet(t[.exportBody]) }
            Section { Button(t[.eraseDevice], role: .destructive) { erasing = true } }
        }
        // The file picker can only open once this sheet has gone.
        .sheet(isPresented: $asking, onDismiss: place) {
            PasswordSheet(title: t[.makeBackup], action: t[.continue_], minimum: Int(Backup.companion.MIN_PASSWORD), new: true) { password in
                do {
                    let text = try await app.core.backup.create(password: password)
                    made = text
                    // Somebody can close the sheet while the app is still busy.
                    if !asking { place() }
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

    private func place() {
        guard let text = made else { return }
        made = nil
        save(text, "cadans-\(app.core.today.iso).cadans", .cadansBackup)
    }

    private func save(_ text: String, _ name: String, _ type: UTType) {
        file = TextFile(text: text)
        self.name = name
        self.type = type
        saving = true
    }
}
