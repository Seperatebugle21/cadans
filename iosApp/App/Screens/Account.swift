import AuthenticationServices
import CadansCore
import SwiftUI
import UniformTypeIdentifiers

struct AccountScreen: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        Board(title: app.t[.account]) { AccountContent() }
    }
}

/// Sign-up, sign-in and the signed-in state. Each step says what is still needed.
struct AccountContent: View {
    @Environment(AppModel.self) private var app
    var signInOnly = false

    var body: some View {
        if let account = app.core.account { AccountSteps(account: account, signInOnly: signInOnly) } else {
            EmptyNote(title: app.t[.noCloudTitle], text: app.t[.noCloudBody])
        }
    }
}

private struct AccountSteps: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.webAuthenticationSession) private var browser
    let account: AccountBook
    let signInOnly: Bool
    @State private var step: AccountStep?
    @State private var busy = false
    @State private var problem: String?
    @State private var email = ""
    @State private var password = ""
    @State private var code = ""
    @State private var mail = ""
    /// The other companies that the server lets people sign in with.
    @State private var ways: [SignInWay] = []

    var body: some View {
        let t = app.t
        Group {
            if let problem { Text(problem).look(.name).foregroundStyle(ground.error) }
            content
        }
        .disabled(busy)
        .task {
            email = account.email ?? email
            if account.signedIn { await run { try await account.proceed() } }
        }
        .overlay { if busy { ProgressView().accessibilityLabel(t[.loading]) } }
    }

    private func start(_ action: @escaping () async throws -> AccountStep?) { Task { await run(action) } }

    private func run(_ action: () async throws -> AccountStep?) async {
        busy = true
        problem = nil
        defer { busy = false }
        do { step = try await action() } catch {
            switch error.fromKotlin {
            case let cloud as CloudException: problem = app.t.name(value: cloud.problem)
            case is WrongSecretException: problem = app.t[.wrongCode]
            default: problem = app.t.name(value: CloudProblem.server)
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        let t = app.t
        switch step {
        case let save as AccountStepSaveRecoveryCode:
            explain(.recoveryCodeTitle, .recoveryCodeBody)
            RecoveryCode(code: save.code)
            Button(t[.savedMyCode]) {
                start {
                    try await account.sync()
                    return AccountStepReady.shared
                }
            }
        case let sent as AccountStepEnterMailCode:
            Section {
                Text(t[.enterMailTitle]).look(.title)
                if let problem = sent.problem { Text(t.name(value: problem)).foregroundStyle(ground.error) } else { Text(t.with(key: .enterMailBody, first: sent.email)) }
            }
            Section {
                mailCode
                Button(t[.continue_]) { start { try await account.openWithMailCode(code: mail) } }.disabled(mail.isEmpty)
                Button(t[.sendAgain]) { start { try await account.sendCodeAgain() } }
                Button(t[.useRecoveryCode]) { step = AccountStepEnterRecoveryCode.shared }
                Button(t[.signOut]) {
                    start {
                        try await account.signOut(everywhere: false)
                        return nil
                    }
                }
            }
        case is AccountStepEnterRecoveryCode:
            explain(.enterCodeTitle, .enterCodeBody)
            Words(t[.enterCodeTitle], text: $code).textInputAutocapitalization(.characters).autocorrectionDisabled().monospaced()
            Button(t[.continue_]) { start { try await account.unlock(recoveryCode: code) } }.disabled(code.trimmed.isEmpty)
        case is AccountStepOtherAccountsData:
            explain(.otherAccountTitle, .otherAccountBody)
            Button(t[.eraseAndContinue], role: .destructive) { start { try await account.replaceOtherAccountsData() } }
            Button(t[.cancel]) {
                start {
                    try await account.signOut(everywhere: false)
                    return nil
                }
            }
        case is AccountStepConfirmEmail:
            Section {
                Text(t[.confirmEmailTitle]).look(.title)
                Text(t.with(key: .confirmEmailBody, first: email))
            }
            Section {
                mailCode
                Button(t[.confirm]) { start { try await account.confirmEmail(email: email, code: mail) } }.disabled(mail.isEmpty)
                Button(t[.sendAgain]) { start { try await account.sendConfirmationAgain(email: email) } }
                Button(t[.cancel]) { step = nil }
            }
        case is AccountStepNewPassword:
            Section {
                Text(t[.theNewPassword]).look(.title)
                Text(t.with(key: .resetSent, first: email))
            }
            Section {
                mailCode
                PasswordField(label: t[.theNewPassword], text: $password)
                Button(t[.save]) { start { try await account.choosePassword(email: email, code: mail, password: password) } }.disabled(mail.isEmpty || password.isEmpty)
                Button(t[.cancel]) { step = nil }
            }
        default:
            if account.signedIn { SignedIn(account: account, start: start) } else { signIn }
        }
    }

    private var mailCode: some View {
        Words(app.t[.emailCode], text: $mail).textContentType(.oneTimeCode).keyboardType(.numberPad)
    }

    private func explain(_ title: T, _ text: T) -> some View {
        Section {
            Text(app.t[title]).look(.title)
            Text(app.t[text])
        }
    }

    /// The page of the other company opens in a browser of the system. The app never sees that password.
    private func open(_ way: SignInWay) async {
        await run {
            guard let page = URL(string: try await account.signInPage(way: way)) else { return nil }
            // Closing the page is a choice, not a fault.
            guard let back = try? await browser.authenticate(using: page, callbackURLScheme: "cadans") else { return nil }
            return try await account.finishSignIn(address: back.absoluteString, onlyExisting: signInOnly)
        }
    }

    @ViewBuilder
    private var signIn: some View {
        let t = app.t
        let filled = email.contains("@") && !password.isEmpty
        if !signInOnly && !account.oldEnough(countryCode: Locale.current.region?.identifier) { Text(t[.tooYoungForAccount]) } else {
            if !ways.isEmpty {
                Section {
                    ForEach(ways, id: \.self) { way in Button(t.with(key: .continueWith, first: way.label)) { Task { await open(way) } } }
                } header: { Quiet(t[.accountBody]).textCase(nil).padding(.bottom, 8) } footer: { Quiet(t[.signInWaysBody]) }
            }
            Section {
                Words(t[.email], text: $email).textContentType(.username).keyboardType(.emailAddress).textInputAutocapitalization(.never).autocorrectionDisabled()
                PasswordField(label: t[.password], text: $password)
            } header: {
                if ways.isEmpty { Quiet(t[.accountBody]).textCase(nil).padding(.bottom, 8) } else { Text(t[.orWithEmail]).look(.name).textCase(nil).padding(.bottom, 4) }
            }
            .task { ways = (try? await account.signInWays()) ?? [] }
            Section {
                Button(t[.signIn]) { start { try await account.signIn(email: email.trimmed, password: password) } }.disabled(!filled)
                if !signInOnly { Button(t[.signUp]) { start { try await account.signUp(email: email.trimmed, password: password) } }.disabled(!filled) }
            }
            Section {
                Button(t[.forgotPassword]) {
                    start {
                        password = ""
                        return try await account.requestPasswordReset(email: email.trimmed)
                    }
                }
                .disabled(!email.contains("@"))
            }
        }
    }
}

private struct RecoveryCode: View {
    @Environment(AppModel.self) private var app
    let code: String
    @State private var copied = false

    var body: some View {
        Text(code).font(.title3.monospaced()).textSelection(.enabled)
        Button(app.t[copied ? .copied : .theCopyCode]) {
            // Stays on this device, and leaves the clipboard after ten minutes.
            UIPasteboard.general.setItems([[UTType.plainText.identifier: code]], options: [.localOnly: true, .expirationDate: Date(timeIntervalSinceNow: 600)])
            copied = true
        }
    }
}

private struct SignedIn: View {
    @Environment(AppModel.self) private var app
    let account: AccountBook
    let start: (@escaping () async throws -> AccountStep?) -> Void
    @State private var devices: [CloudDevice] = []
    @State private var showCode = false
    @State private var byMail = false
    @State private var leaving = false
    @State private var everywhere = false
    @State private var deleting = false

    var body: some View {
        let t = app.t
        Section {
            LabeledContent {
                Text(status).multilineTextAlignment(.trailing)
            } label: { Text(account.email ?? "") }
            Button(t[.syncNow]) {
                start {
                    try await account.sync()
                    return AccountStepReady.shared
                }
            }
            .disabled(app.syncState is SyncStateRunning)
            if !account.canMail { recoveryCode }
        }
        if account.canMail {
            Section {
                Toggle(t[.codeByMail], isOn: Binding { byMail } set: { on in
                    start {
                        try await account.setCodeByMail(on: on)
                        withAnimation(.settle) {
                            byMail = on
                            showCode = !on
                        }
                        return AccountStepReady.shared
                    }
                })
                recoveryCode
            } footer: { Quiet(t[byMail ? .codeByMailOn : .codeByMailOff]) }
                .onAppear { byMail = account.codeByMail?.boolValue ?? false }
        }
        Part(t[.devices]) {
            ForEach(devices, id: \.id) { device in
                LabeledContent {
                    if device.id == account.thisDeviceId { Text(t[.thisDevice]) }
                } label: {
                    Text(device.name)
                    if let seen = device.lastSeenDay(core: app.core) { Text(t.with(key: .lastSeen, first: t.relative(day: seen))) }
                }
            }
        }
        .task { if let list = try? await account.devices() { devices = list } }
        Section {
            Button(t[.signOut]) { leave(false) }
            Button(t[.signOutEverywhere]) { leave(true) }
        }
        .confirm(t[everywhere ? .signOutEverywhere : .signOut], t[.signOutNote], action: t[.signOut], shown: $leaving) {
            start {
                try await account.signOut(everywhere: everywhere)
                return nil
            }
        }
        Section { Button(t[.deleteAccount], role: .destructive) { deleting = true } }
            .confirm(t[.deleteAccount], t[.deleteAccountBody], action: t[.deleteAccount], shown: $deleting) {
                start {
                    try await account.deleteAccount()
                    return nil
                }
            }
    }

    @ViewBuilder
    private var recoveryCode: some View {
        Button(app.t[.showRecoveryCode]) { withAnimation(.settle) { showCode.toggle() } }
        if showCode, let code = account.recoveryCode { RecoveryCode(code: code) }
    }

    private func leave(_ all: Bool) {
        everywhere = all
        leaving = true
    }

    private var status: String {
        let t = app.t
        switch app.syncState {
        case is SyncStateRunning: return t[.syncRunning]
        case is SyncStateLocked: return t[.syncLocked]
        case let done as SyncStateDone: return t.with(key: .syncDone, first: t.time(epochMs: done.atMs))
        case let failed as SyncStateFailed: return t.name(value: failed.problem)
        default: return account.waitingChanges > 0 ? t.with(key: .syncWaiting, first: account.waitingChanges) : ""
        }
    }
}
