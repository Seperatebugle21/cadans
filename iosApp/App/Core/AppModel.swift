import CadansCore
import SwiftUI
import UIKit
import WidgetKit

/// Joins the Kotlin core with SwiftUI: which data is current, and the few settings that belong to this device.
@MainActor
@Observable
final class AppModel {
    let core: AppCore
    let lock: AppLock

    /// Goes up after every change in the data. Reading it makes a view follow the data.
    private(set) var revision = 0
    private(set) var syncState: SyncState?
    private(set) var social: SocialState?

    /// True while the introduction still shows its last page, although the profile is already stored.
    var introducing = false
    var tab = Tab.today
    var workoutOpen = false
    /// The scanner of Coach, which a widget can also open.
    var scanning = false
    /// Somebody touched a notification about friends.
    var wanted: [Route] = []

    /// Empty means: follow the device.
    var language: String { didSet { Self.defaults.set(language, forKey: Self.languageKey); revision += 1 } }
    var theme: String { didSet { Self.defaults.set(theme, forKey: "theme") } }
    var healthConnected: Bool { didSet { Self.defaults.set(healthConnected, forKey: "healthConnected") } }
    /// Whether an activity may show its way on a map. Apple gives that map, so somebody chooses it first.
    var showsMaps: Bool { didSet { Self.defaults.set(showsMaps, forKey: "maps") } }
    /// Nil until somebody chooses.
    private var workoutChoice: Bool? { didSet { Self.defaults.set(workoutChoice, forKey: "healthWorkouts") } }

    /// Whether a training here is one in Apple Health too. Who connects Apple Health gets this, until somebody says no.
    var keepsWorkouts: Bool {
        get { workoutChoice ?? healthConnected }
        set { workoutChoice = newValue }
    }

    enum Tab: String, CaseIterable { case today, training, coach, food, health }

    @ObservationIgnored private var subscriptions: [Subscription] = []
    @ObservationIgnored private var publishing: Task<Void, Never>?
    @ObservationIgnored private var reading: Task<Int, Error>?
    @ObservationIgnored private var healthReadAt = Date.distantPast
    /// When Apple Health was last read, also before the app was closed.
    private(set) var healthRead: Date? { didSet { Self.defaults.set(healthRead, forKey: "healthRead") } }

    nonisolated private static let languageKey = "language"
    nonisolated(unsafe) private static let defaults = UserDefaults.standard

    init(core: AppCore, lock: AppLock? = nil) {
        self.core = core
        self.lock = lock ?? AppLock()
        language = Self.defaults.string(forKey: Self.languageKey) ?? ""
        theme = Self.defaults.string(forKey: "theme") ?? ""
        healthConnected = Self.defaults.bool(forKey: "healthConnected")
        healthRead = Self.defaults.object(forKey: "healthRead") as? Date
        showsMaps = Self.defaults.bool(forKey: "maps")
        workoutChoice = Self.defaults.object(forKey: "healthWorkouts") as? Bool
        subscriptions = [
            core.observe { [weak self] in self?.changed() },
            core.observeSync { [weak self] state in self?.syncState = state },
            core.observeSocial { [weak self] state in self?.social = state },
        ]
        Sounds.shared.attach(self)
        TrainingClock.shared.attach(self)
        WorkoutRecorder.shared.attach(self)
        publish()
    }

    /// The texts in the current language. Follows a change of language at once.
    var t: Texts {
        _ = language
        return core.texts()
    }

    var locale: Locale { Locale(identifier: Self.currentLanguage()) }

    var colorScheme: ColorScheme? {
        switch theme {
        case "light": .light
        case "dark": .dark
        default: nil
        }
    }

    var hasProfile: Bool {
        _ = revision
        return core.profiles.profile() != nil
    }

    private func changed() {
        revision += 1
        publish()
    }

    /// Widgets and reminders follow the data, but not after every single key press.
    private func publish() {
        publishing?.cancel()
        publishing = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(400))
            guard !Task.isCancelled, let self else { return }
            let core = self.core
            // What cannot be read now stays on the widgets as it was. The page itself tells about it.
            let made = await Task.detached { Result { try Snapshot.make(core) } }.value
            if case let .success(snapshot) = made, Snapshot.write(snapshot) { WidgetCenter.shared.reloadAllTimelines() }
            await Reminders.schedule(core)
        }
    }

    /// Reads Apple Health, one time after the other. Gives back how much was new.
    func readHealth(all: Bool) async throws -> Int {
        let before = reading
        let core = core
        let task = Task.detached {
            _ = try? await before?.value
            return try await HealthReader().update(core, all: all)
        }
        reading = task
        let count = try await task.value
        healthReadAt = .now
        healthRead = healthReadAt
        return count
    }

    /// Whoever connected Apple Health does not have to ask for new data. A failure is quiet: the next time comes soon.
    /// Somebody who goes back and forth between two apps does not start it again every time.
    func refreshHealth() async {
        guard healthConnected, HealthReader.available, Date.now.timeIntervalSince(healthReadAt) > 60 else { return }
        _ = try? await readHealth(all: false)
    }

    /// As long as the app is open. It already read when it opened.
    func followHealth() async {
        while !Task.isCancelled {
            try? await Task.sleep(for: .seconds(10 * 60))
            if Task.isCancelled { return }
            await refreshHealth()
        }
    }

    /// iOS wakes the closed app for a moment. With a locked phone Apple Health gives nothing, and then the next time is soon enough.
    func refreshInBackground() async {
        await refreshHealth()
        // The widgets follow a little later than the data, and iOS stops the app as soon as this returns.
        await publishing?.value
    }

    /// For somebody who waits for an answer, such as through Siri. What came in by then counts.
    func refreshHealth(within seconds: Double) async {
        let before = healthReadAt
        guard healthConnected, HealthReader.available, Date.now.timeIntervalSince(before) > 15 * 60 else { return }
        Task { await refreshHealth() }
        let end = Date.now.addingTimeInterval(seconds)
        while healthReadAt == before, Date.now < end { try? await Task.sleep(for: .milliseconds(100)) }
    }

    nonisolated static func currentLanguage() -> String {
        defaults.string(forKey: languageKey)?.nonEmpty ?? Bundle.main.preferredLocalizations.first.map { String($0.prefix(2)) } ?? "en"
    }

    /// iOS can start the app for news alone, without a window. Both ways share one opening of the databases.
    static let opened = Task { await open() }

    /// Opens the databases, which takes a moment, away from the main thread.
    nonisolated private static func open() async -> AppModel {
        let device = await UIDevice.current.name
        let core = await Task.detached(priority: .userInitiated) {
            #if DEBUG
            if let core = Sample.requestedCore(device: device) { return core }
            #endif
            let core = platform(folder: dataFolder(), device: device).core()
            if let left = Stops.left { core.troubles.put(file: left) }
            return core
        }.value
        #if DEBUG
        return await AppModel(core: core, lock: Sample.requestedLock())
        #else
        return await AppModel(core: core)
        #endif
    }

    nonisolated static func platform(folder: URL, device: String, catalog: URL = Bundle.main.resourceURL!, secrets: SecretStore = Keychain(), cloudUrl: String? = nil, app: ThisApp = Stops.app, answers: String? = nil) -> IosPlatform {
        let info = Bundle.main.infoDictionary
        return IosPlatform(
            folder: folder.path, catalogFolder: catalog.path,
            cloudUrl: cloudUrl ?? info?["CadansCloudUrl"] as? String, cloudKey: cloudUrl == nil ? info?["CadansCloudKey"] as? String : "test",
            secrets: secrets, deviceName: device, app: app, answers: answers, currentLanguage: { currentLanguage() }
        )
    }

    /// Health data may not end up in iCloud, so the folder is left out of the backups of the phone.
    nonisolated static func dataFolder() -> URL {
        var folder = URL.applicationSupportDirectory.appending(path: "Data", directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? folder.setResourceValues(values)
        return folder
    }

    /// Opens what a widget or the lock screen points to: cadans://food and so on.
    func open(_ url: URL) {
        guard hasProfile, !introducing else { return }
        if url.host() == "workout", core.training.activeWorkout() != nil {
            workoutOpen = true
        } else if url.host() == "scan" {
            let covered = workoutOpen
            workoutOpen = false
            tab = .coach
            guard covered else { return scanning = true }
            // The workout has to be gone from the screen first.
            Task {
                try? await Task.sleep(for: .milliseconds(700))
                scanning = true
            }
        } else if url.host() == "friend" {
            // The QR code of a friend, read with the camera of the phone itself.
            workoutOpen = false
            wanted = [.friends, .addFriend(FriendCode.companion.find(text: url.absoluteString))]
        } else if let tab = Tab(rawValue: url.host() ?? "") {
            self.tab = tab
        }
    }
}

// MARK: Reading data

extension View {
    /// Reads from the core away from the main thread: when the view appears, after every change and when `key` changes.
    /// When that goes wrong the page says so, and everything else goes on.
    func reads<Value>(_ value: Binding<Value?>, key: AnyHashable = 0, _ read: @escaping (AppCore) throws -> Value) -> some View {
        modifier(Reads(value: value, key: key, read: read))
    }
}

private struct Reads<Value>: ViewModifier {
    @Environment(AppModel.self) private var app
    @Environment(Broken.self) private var broken: Broken?
    @Binding var value: Value?
    let key: AnyHashable
    let read: (AppCore) throws -> Value

    private struct Stamp: Hashable {
        let revision: Int
        let key: AnyHashable
        let turn: Int
    }

    func body(content: Content) -> some View {
        content.task(id: Stamp(revision: app.revision, key: key, turn: broken?.turn ?? 0)) {
            let core = app.core
            #if DEBUG
            let read = Sample.faulty(self.read, broken)
            #else
            let read = read
            #endif
            let result = await Task.detached(priority: .userInitiated) { Result { try read(core) } }.value
            guard !Task.isCancelled else { return }
            switch result {
            case let .success(found): value = found
            case let .failure(error): broken?.note(core, error)
            }
        }
    }
}
