import CadansCore
import SwiftUI

struct SettingsScreen: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        @Bindable var app = app
        let t = app.t
        Form {
            Section {
                link(.profile, .profileAndGoals, "person")
                link(.permissions, .coachPermissions, "lightbulb")
                link(.reminders, .reminders, "bell")
                link(.healthData, .healthData, "heart.text.square")
            }
            Section {
                Picker(selection: $app.language) {
                    Text(t[.languageSystem]).tag("")
                    ForEach(Texts.companion.SUPPORTED, id: \.self) { Text(Texts.companion.ownNames[$0] ?? $0).tag($0) }
                } label: { Label(t[.languageLabel], systemImage: "globe") }
                Picker(selection: $app.theme) {
                    Text(t[.themeSystem]).tag("")
                    Text(t[.themeLight]).tag("light")
                    Text(t[.themeDark]).tag("dark")
                } label: { Label(t[.appearance], systemImage: "circle.lefthalf.filled") }
            }
            Section {
                Toggle(isOn: Binding { app.lock.on && app.lock.available } set: { on in
                    if on { Task { await app.lock.turnOn(t[.appLock]) } } else { app.lock.on = false }
                }) { Label(t[.appLock], systemImage: "lock") }
                    .disabled(!app.lock.available)
            } footer: { Text(t[app.lock.available ? .appLockBody : .appLockNoCode]) }
            Section {
                link(.account, .account, "icloud")
                if app.core.social != nil { link(.friends, .friends, "person.2") }
                link(.backup, .backupTitle, "externaldrive")
                if app.core.autoBackup.state?.failing == true { Text(t[.autoBackupFailsShort]).font(.subheadline).foregroundStyle(Palette.danger) }
                link(.trash, .trash, "trash")
            }
            Section {
                link(.feedback, .feedbackTitle, "bubble.left")
                link(.about, .about, "info.circle")
            }
        }
        .navigationTitle(t[.settings])
        .navigationBarTitleDisplayMode(.inline)
    }

    private func link(_ route: Route, _ title: T, _ symbol: String) -> some View {
        NavigationLink(value: route) { Label(app.t[title], systemImage: symbol) }
    }
}

struct ProfileScreen: View {
    @Environment(AppModel.self) private var app
    @State private var profile: Profile?
    @State private var height = ""

    var body: some View {
        Form { if let profile { content(profile) } }
            .scrollDismissesKeyboard(.interactively)
            .navigationTitle(app.t[.profileAndGoals])
            .navigationBarTitleDisplayMode(.inline)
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
        TextField("\(t[.nameLabel]) (\(t[.optional]))", text: Binding { p.displayName } set: { save(p.with(displayName: String($0.prefix(40)))) })
        Section {
            ForEach(GoalType.entries.filter { $0 != .losefat || !minor }, id: \.self) { goal in
                let rank = p.goals.firstIndex { $0.type == goal }
                Pick(title: t.name(value: goal), on: rank != nil, mark: rank.map { "\($0 + 1)" }) {
                    let next = rank == nil ? p.goals + [SwiftNamesKt.goal(type: goal)] : p.goals.filter { $0.type != goal }
                    if !next.isEmpty { save(p.with(goals: next)) }
                }
            }
        } header: { Text(t[.goalsTitle]).textCase(nil) } footer: { Text(t[.goalsBody]) }
        section(.scheduleTitle) {
            CountStepper(title: t[.daysPerWeek], value: Int(p.trainingDaysPerWeek), range: 1...6) { save(p.with(trainingDays: $0)) }
            CountStepper(title: t[.minutesPerSession], value: Int(p.sessionMinutes), range: 20...120, step: 10) { save(p.with(sessionMinutes: $0)) }
        }
        section(.experienceTitle) {
            ForEach(Experience.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.experience == value) { save(p.with(experience: value)) } }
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
            ForEach(EnergySex.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.energySex == value) { save(p.with(energySex: value)) } }
        }
        section(.activityLevelLabel) {
            ForEach(ActivityLevel.entries, id: \.self) { value in Pick(title: t.name(value: value), on: p.activityLevel == value) { save(p.with(activityLevel: value)) } }
        }
        Section { Toggle(t[.pregnantLabel], isOn: Binding { p.pregnantOrNursing } set: { save(p.with(pregnantOrNursing: $0)) }) }
    }

    private func section(_ title: T, @ViewBuilder _ content: () -> some View) -> some View {
        Section { content() } header: { Text(app.t[title]).textCase(nil) }
    }
}

struct PermissionsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var granted: Set<CoachPermission>?

    var body: some View {
        let t = app.t
        Form {
            Section {
                if let granted {
                    ForEach(CoachPermission.entries, id: \.self) { permission in
                        PermissionToggle(permission: permission, on: granted.contains(permission)) { app.core.profiles.setPermission(permission: permission, granted: $0) }
                    }
                }
            } header: { Text(t[.coachBody]).textCase(nil).padding(.bottom, 8) }
        }
        .navigationTitle(t[.coachPermissions])
        .navigationBarTitleDisplayMode(.inline)
        .reads($granted) { $0.profiles.consents().granted }
    }
}

struct RemindersScreen: View {
    @Environment(AppModel.self) private var app
    @State private var times: [Reminder: Int] = [:]
    @State private var allowed = true

    var body: some View {
        let t = app.t
        Form {
            Section {
                ForEach(Reminder.entries, id: \.self) { kind in
                    Toggle(t.name(value: kind), isOn: Binding { times[kind] != nil } set: { set(kind, $0 ? Int(kind.defaultMinute) : nil) })
                    if let time = times[kind] {
                        DatePicker(t[.timeLabel], selection: Binding { Date.at(minuteOfDay: time) } set: { set(kind, $0.minuteOfDay) }, displayedComponents: .hourAndMinute)
                    }
                }
            } header: { Text(t[.remindersBody]).textCase(nil).padding(.bottom, 8) }
            if !allowed && !times.isEmpty {
                Section {
                    Text(t[.notificationsOff]).foregroundStyle(Palette.danger)
                    Button(t[.openSettings]) { if let url = URL(string: UIApplication.openNotificationSettingsURLString) { UIApplication.shared.open(url) } }
                }
            }
        }
        .navigationTitle(t[.reminders])
        .navigationBarTitleDisplayMode(.inline)
        .task {
            for kind in Reminder.entries { times[kind] = app.core.reminders.time(kind: kind)?.intValue }
            allowed = await Reminders.allowed()
        }
    }

    private func set(_ kind: Reminder, _ minute: Int?) {
        app.core.reminders.set(kind: kind, minuteOfDay: minute?.boxed)
        times[kind] = minute
        Task {
            if minute != nil {
                _ = await Reminders.ask()
                allowed = await Reminders.allowed()
            }
            await Reminders.schedule(app.core)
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
        if HealthReader.available {
            Button { Task { await read() } } label: {
                Label(t[busy ? .loading : app.healthConnected ? .healthImportNow : .connectAppleHealth], systemImage: "heart.fill")
            }
            .disabled(busy)
        } else { Quiet(t[.healthUnavailable]) }
        if let message { Text(message) }
        Quiet(t[.healthReadOnly])
    }

    private func read() async {
        let t = app.t
        let core = app.core
        busy = true
        defer { busy = false }
        do {
            let reader = HealthReader()
            try await reader.ask()
            app.healthConnected = true
            let data = try await reader.read(core)
            let count = await Task.detached { core.health.import(data: data) }.value
            message = count == 0 ? t[.healthNothingNew] : t.with(key: .healthImported, first: count)
        } catch {
            message = t[.healthUnavailable]
        }
    }
}

struct HealthDataScreen: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        Form { AppleHealthButton() }.navigationTitle(app.t[.healthData]).navigationBarTitleDisplayMode(.inline)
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
                Quiet(t[items.isEmpty ? .trashEmpty : .trashBody]).padding(.vertical, 8).listRowSeparator(.hidden)
                ForEach(items, id: \.self) { item in
                    HStack {
                        Entry(title: item.title, note: "\(item.kind) · \(t.relative(day: app.core.dayOf(epochMs: item.deletedAtMs)))")
                        Button(t[.restore]) { app.core.trash.restore(item: item) }.buttonStyle(.bordered).accessibilityLabel("\(t[.restore]): \(item.title)")
                    }
                }
            }
        }
        .reads($items) { $0.trash.items() }
    }
}

struct AboutScreen: View {
    @Environment(AppModel.self) private var app

    private let sources: [(name: String, licence: String, url: String)] = [
        ("Open Food Facts", "ODbL 1.0", "https://world.openfoodfacts.org/"),
        ("USDA FoodData Central", "CC0 1.0", "https://fdc.nal.usda.gov/"),
        ("Free Exercise DB", "Unlicense", "https://github.com/yuhonas/free-exercise-db"),
        ("Roboto Flex", "SIL OFL 1.1", "https://github.com/googlefonts/roboto-flex"),
        ("Kotlin, Ktor, SQLDelight", "Apache 2.0", "https://github.com/Seperatebugle21/Cadans"),
    ]

    var body: some View {
        let t = app.t
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        Form {
            Section {
                Text(t.with(key: .versionLabel, first: version))
                Text(t[.notMedical])
            }
            Section(t[.dataAndPrivacy]) { Text(t[.privacyBody]) }
            Section {
                ForEach(sources, id: \.name) { source in
                    if let url = URL(string: source.url) { SwiftUI.Link(destination: url) { LabeledContent(source.name, value: source.licence) } }
                }
            } header: { Text(t[.sourcesAndLicences]) } footer: { Text(t[.foodAttribution]) }
        }
        .navigationTitle(t[.about])
        .navigationBarTitleDisplayMode(.inline)
    }
}
