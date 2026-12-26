import CadansCore
import SwiftUI

struct SettingsScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(Router.self) private var router
    @State private var newer: [Version]?

    var body: some View {
        @Bindable var app = app
        let t = app.t
        Board(title: t[.settings]) {
            if let version = newer?.first { Section { UpdateCard(version: version) { router.open(.updates) }.plainRow() } }
            Section {
                link(.profile, .profileAndGoals, "person")
                link(.permissions, .coachPermissions, "lightbulb")
                link(.avoid, .avoidTitle, "leaf")
                link(.reminders, .reminders, "bell")
                link(.healthData, .healthData, "heart.text.square")
            }
            Section {
                OneOf(title: t[.languageLabel], symbol: "globe", value: $app.language, options: languages)
                    .padding(.vertical, 6)
                OneOf(title: t[.appearance], symbol: "circle.lefthalf.filled", value: $app.theme, options: themes)
                    .padding(.vertical, 6)
            }
            Section {
                Toggle(isOn: Binding { app.lock.on && app.lock.available } set: { on in
                    if on { Task { await app.lock.turnOn(t[.appLock]) } } else { app.lock.on = false }
                }) { Label(t[.appLock], systemImage: "lock").look(.name) }
                    .padding(.vertical, 6)
                    .disabled(!app.lock.available)
                if app.lock.on && app.lock.available {
                    Toggle(isOn: Bindable(app.lock).siriAnswers) { Label(t[.appLockSiri], systemImage: "waveform").look(.name) }
                        .padding(.vertical, 6)
                }
            } footer: { Quiet([t[app.lock.available ? .appLockBody : .appLockNoCode], app.lock.on && app.lock.available ? t[.appLockSiriBody] : nil].compactMap { $0 }.joined(separator: " ")) }
            Section {
                link(.account, .account, "icloud")
                if app.core.social != nil { link(.friends, .friends, "person.2") }
                link(.backup, .backupTitle, "externaldrive")
                if app.core.autoBackup.state?.failing == true { Text(t[.autoBackupFailsShort]).look(.note).foregroundStyle(ground.error) }
                link(.trash, .trash, "trash")
            }
            Section {
                link(.feedback, .feedbackTitle, "bubble.left")
                SettingLink(route: .updates, title: .updates, symbol: "arrow.triangle.2.circlepath", note: newer?.first.map { t.with(key: .updateReady, first: $0.name) })
                link(.about, .about, "info.circle")
            }
            DeveloperPart(title: t[.developer])
        }
        .reads($newer) { [$0.updates.newer()].compactMap { $0 } }
        .task(id: app.social?.moderator) {
            // For somebody who never opened the part with friends. The pages themselves say what is wrong.
            try? await app.core.social?.look()
        }
    }

    private var languages: [(value: String, name: String)] {
        [(value: "", name: app.t[.languageSystem])] + Texts.companion.SUPPORTED.map { (value: $0, name: Texts.companion.ownNames[$0] ?? $0) }
    }

    private var themes: [(value: String, name: String)] {
        let t = app.t
        return [(value: "", name: t[.themeSystem]), (value: "light", name: t[.themeLight]), (value: "dark", name: t[.themeDark])]
    }

    private func link(_ route: Route, _ title: T, _ symbol: String) -> some View { SettingLink(route: route, title: title, symbol: symbol) }
}

/// A row of the settings that opens a page.
struct SettingLink: View {
    @Environment(AppModel.self) private var app
    let route: Route
    let title: T
    let symbol: String
    var note: String?

    var body: some View {
        NavigationLink(value: route) {
            Label {
                VStack(alignment: .leading, spacing: 2) {
                    Text(app.t[title]).look(.name)
                    if let note { Quiet(note) }
                }
            } icon: { Image(systemName: symbol).look(.name) }
        }
        .padding(.vertical, 6)
    }
}

struct ProfileScreen: View {
    @Environment(AppModel.self) private var app
    @State private var profile: Profile?
    @State private var height = ""

    var body: some View {
        Board(title: app.t[.profileAndGoals]) { if let profile { content(profile) } }
            .onAppear {
                guard profile == nil else { return }
                profile = app.core.profiles.profile()
                height = profile?.heightCm.map { app.t.number(value: $0.doubleValue, decimals: 1) } ?? ""
            }
    }

    private func save(_ new: Profile) {
        profile = new
        app.core.profiles.save(profile: new)
    }

    @ViewBuilder
    private func content(_ p: Profile) -> some View {
        let t = app.t
        let minor = p.ageBandOn(day: app.core.today).isMinor
        Words("\(t[.nameLabel]) (\(t[.optional]))", text: Binding { p.displayName } set: { save(p.with(displayName: String($0.prefix(40)))) })
        Part(title: t[.goalsTitle]) {
            ForEach(GoalType.entries.filter { $0 != .losefat || !minor }, id: \.self) { goal in
                let rank = p.goals.firstIndex { $0.type == goal }
                Pick(title: t.name(value: goal), on: rank != nil, mark: rank.map { "\($0 + 1)" }) {
                    let next = rank == nil ? p.goals + [SwiftNamesKt.goal(type: goal)] : p.goals.filter { $0.type != goal }
                    if !next.isEmpty { save(p.with(goals: next)) }
                }
            }
            .plainRow()
        } foot: { Text(t[.goalsBody]) }
        section(.scheduleTitle) {
            CountStepper(title: t[.daysPerWeek], value: Int(p.trainingDaysPerWeek), range: 1...6) { save(p.with(trainingDays: $0)) }
            CountStepper(title: t[.minutesPerSession], value: Int(p.sessionMinutes), range: 20...120, step: 10) { save(p.with(sessionMinutes: $0)) }
        }
        section(.experienceTitle) {
            ForEach(Experience.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.experience == value) { save(p.with(experience: value)) } }.plainRow()
        }
        section(.equipmentTitle) {
            Choices(items: Equipment.entries, isOn: { p.equipment.contains($0) }, name: { t.name(value: $0) }) { save(p.with(equipment: p.equipment.symmetricDifference([$0]))) }
        }
        section(.activitiesTitle) {
            Choices(items: ActivityType.entries.filter { $0 != .other }, isOn: { p.activities.contains($0) }, name: { t.name(value: $0) }) { type in
                save(p.with(activities: p.activities.contains(type) ? p.activities.filter { $0 != type } : p.activities + [type]))
            }
        }
        if !minor { bodySections(p) }
    }

    @ViewBuilder
    private func bodySections(_ p: Profile) -> some View {
        let t = app.t
        let value = t.parse(text: height)?.doubleValue
        section(.bodyTitle) {
            NumberField(label: t[.height], text: $height, unit: "cm", problem: value.map((100...250).contains) == false ? t[.checkNumber] : nil)
                .onChange(of: height) { _, new in
                    if let cm = t.parse(text: new)?.doubleValue.inside(100...250), cm != p.heightCm?.doubleValue { save(p.with(heightCm: .some(cm))) }
                }
        }
        section(.energySexLabel) {
            ForEach(EnergySex.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.energySex == value) { save(p.with(energySex: value)) } }.plainRow()
        }
        section(.activityLevelLabel) {
            ForEach(ActivityLevel.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.activityLevel == value) { save(p.with(activityLevel: value)) } }.plainRow()
        }
        Section { Toggle(t[.pregnantLabel], isOn: Binding { p.pregnantOrNursing } set: { save(p.with(pregnantOrNursing: $0)) }) }
    }

    private func section(_ title: T, @ViewBuilder _ content: () -> some View) -> some View {
        Part(app.t[title], content: content)
    }
}

struct PermissionsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var granted: Set<CoachPermission>?
    @State private var online = false

    var body: some View {
        let t = app.t
        Board(title: t[.coachPermissions]) {
            Section {
                if let granted {
                    let all = granted.count == CoachPermission.entries.count
                    Button(t[all ? .allOff : .allOn]) {
                        Feel.tap()
                        app.core.profiles.setPermissions(granted: !all)
                    }
                    ForEach(CoachPermission.entries, id: \.self) { permission in
                        PermissionToggle(permission: permission, on: granted.contains(permission)) { app.core.profiles.setPermission(permission: permission, granted: $0) }
                    }
                }
            } header: { Quiet(t[.coachBody]).textCase(nil).padding(.bottom, 8) }
            Section {
                Toggle(t[.productOnlineSwitch], isOn: Binding { online } set: { on in
                    app.core.products.online = on
                    online = on
                })
            } footer: { Quiet(t[.productOnlineBody]) }
        }
        .onAppear { online = app.core.products.online }
        .reads($granted) { $0.profiles.consents().granted }
    }
}

struct RemindersScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var times: [Reminder: Int] = [:]
    @State private var allowed = true

    var body: some View {
        let t = app.t
        Board(title: t[.reminders]) {
            Section {
                ForEach(Reminder.entries, id: \.self) { kind in
                    Toggle(t.name(value: kind), isOn: Binding { times[kind] != nil } set: { set(kind, $0 ? Int(app.core.reminders.suggested(kind: kind)) : nil) })
                    if let time = times[kind] {
                        DatePicker(t[.timeLabel], selection: Binding { Date.at(minuteOfDay: time) } set: { set(kind, $0.minuteOfDay) }, displayedComponents: .hourAndMinute)
                    }
                }
            } header: { Quiet(t[.remindersBody]).textCase(nil).padding(.bottom, 8) }
            if !allowed && !times.isEmpty {
                Section {
                    Text(t[.notificationsOff]).foregroundStyle(ground.error)
                    Button(t[.openSettings]) { if let url = URL(string: UIApplication.openNotificationSettingsURLString) { UIApplication.shared.open(url) } }
                }
            }
        }
        .task {
            for kind in Reminder.entries { times[kind] = app.core.reminders.time(kind: kind)?.intValue }
            allowed = await Reminders.allowed()
        }
    }

    private func set(_ kind: Reminder, _ minute: Int?) {
        times[kind] = minute
        Task {
            await Reminders.set(kind, minute, app.core)
            allowed = await Reminders.allowed()
        }
    }
}

// MARK: Apple Health

/// Asks permission and reads what was allowed. Shows the result in place.
struct AppleHealthButton: View {
    @Environment(AppModel.self) private var app
    @State private var busy = false
    @State private var message: String?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 12) {
            if HealthReader.available {
                Button { Task { await read() } } label: {
                    Label(t[busy ? .loading : app.healthConnected ? .healthImportNow : .connectAppleHealth], systemImage: "heart.fill")
                }
                .filled()
                .disabled(busy)
            } else { Quiet(t[.healthUnavailable]) }
            if let message { Text(message).look(.name) }
            if app.healthConnected {
                Quiet("\(t[.healthByItself]) \(t[.healthNowAndThen])")
                if let read = app.healthRead { Quiet(t.lastRead(epochMs: read.ms)) }
            }
            Quiet(t[.healthReadsMost])
        }
    }

    private func read() async {
        let t = app.t
        busy = true
        message = nil
        defer { busy = false }
        do {
            try await HealthReader().ask()
            app.healthConnected = true
            // Somebody who asks for it gets everything, also what was only allowed later.
            let count = try await app.readHealth(all: true)
            message = count == 0 ? t[.healthNothingNew] : t.with(key: .healthImported, first: count)
        } catch {
            // Whether this phone has Apple Health is known already, so this is about the moment or the signature.
            message = t[.healthFailed]
        }
    }
}

struct HealthDataScreen: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        let t = app.t
        Page(title: t[.healthData]) {
            AppleHealthButton()
            if HealthReader.available {
                VStack(alignment: .leading, spacing: 8) {
                    Toggle(isOn: Binding { app.keepsWorkouts } set: { on in
                        app.keepsWorkouts = on
                        if on { Task { try? await HealthReader().ask() } }
                    }) { Text(t[.healthWorkouts]).look(.name) }
                    Quiet(t[.healthWorkoutsBody])
                }
                .padding(.top, 28)
            }
            VStack(alignment: .leading, spacing: 8) {
                Toggle(isOn: Bindable(app).showsMaps) { Text(t[.mapSetting]).look(.name) }
                Quiet(t[.mapAskApple])
            }
            .padding(.top, 28)
        }
    }
}

// MARK: Trash and about

struct TrashScreen: View {
    @Environment(AppModel.self) private var app
    @State private var items: [TrashItem]?

    var body: some View {
        let t = app.t
        Page(title: t[.trash]) {
            if let items {
                Quiet(t[items.isEmpty ? .trashEmpty : .trashBody]).padding(.vertical, 8)
                Rows(items, id: \.self) { item in
                    HStack(spacing: 12) {
                        Entry(title: item.title, note: "\(item.kind) · \(t.relative(day: app.core.dayOf(epochMs: item.deletedAtMs)))", leads: false)
                        Button(t[.restore]) { app.core.trash.restore(item: item) }.soft().accessibilityLabel("\(t[.restore]): \(item.title)")
                    }
                }
            }
        }
        .reads($items) { try $0.trash.items() }
    }
}

struct AboutScreen: View {
    @Environment(AppModel.self) private var app

    private let sources: [(name: String, licence: String, url: String)] = [
        ("Open Food Facts", "ODbL 1.0", "https://world.openfoodfacts.org/"),
        ("USDA FoodData Central", "CC0 1.0", "https://fdc.nal.usda.gov/"),
        ("Free Exercise DB", "Unlicense", "https://github.com/yuhonas/free-exercise-db"),
        ("Funnel Display", "SIL OFL 1.1", "https://github.com/Dicotype/Funnel"),
        ("SigLIP 2", "Apache 2.0", "https://github.com/google-research/big_vision"),
        ("Nutrition5k", "CC BY 4.0", "https://github.com/google-research-datasets/Nutrition5k"),
        ("Open Images", "CC BY 4.0, CC BY 2.0", "https://storage.googleapis.com/openimages/web/index.html"),
        ("Kotlin, Ktor, SQLDelight", "Apache 2.0", "https://github.com/Seperatebugle21/Cadans"),
    ]

    var body: some View {
        let t = app.t
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        Board(title: t[.about]) {
            Section {
                Text(t.with(key: .versionLabel, first: version))
                Text(t[.notMedical])
            }
            Part(t[.dataAndPrivacy]) { Text(t[.privacyBody]) }
            Part(title: t[.sourcesAndLicences]) {
                ForEach(sources, id: \.name) { source in
                    if let url = URL(string: source.url) { SwiftUI.Link(destination: url) { LabeledContent(source.name, value: source.licence) } }
                }
            } foot: { Text(t[.foodAttribution]) }
        }
    }
}
