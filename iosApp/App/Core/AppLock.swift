import CadansCore
import LocalAuthentication
import SwiftUI
import UIKit

/// Decides when the app asks for the owner of the phone again. The phone itself does the asking.
/// The cover is a window of its own, because a sheet or the workout screen would lie on top of an ordinary view.
@MainActor
@Observable
final class AppLock {
    nonisolated static let away = Duration.seconds(60)

    private(set) var locked: Bool
    var on: Bool {
        didSet { defaults.set(on, forKey: Self.key) }
    }

    /// Whether Siri also answers while the lock is on. The phone itself has to be unlocked for that in any case.
    var siriAnswers: Bool {
        didSet { defaults.set(!siriAnswers, forKey: Self.silent) }
    }

    var silencesSiri: Bool { on && available && !siriAnswers }

    @ObservationIgnored private let defaults: UserDefaults
    @ObservationIgnored private let hasCode: () -> Bool
    @ObservationIgnored private let prove: (String) async -> Bool
    @ObservationIgnored private var leftAt: ContinuousClock.Instant?
    @ObservationIgnored private var cover: UIWindow?

    private static let key = "locks"
    private static let silent = "locksSiri"

    init(defaults: UserDefaults = .standard, hasCode: @escaping () -> Bool = AppLock.phoneHasCode, prove: @escaping (String) async -> Bool = AppLock.askPhone) {
        self.defaults = defaults
        self.hasCode = hasCode
        self.prove = prove
        let stored = defaults.bool(forKey: Self.key)
        on = stored
        siriAnswers = !defaults.bool(forKey: Self.silent)
        locked = stored && hasCode()
    }

    /// Without a code on the phone nobody could open the app again, so then there is no lock.
    var available: Bool { hasCode() }

    func left(at now: ContinuousClock.Instant = .now) { leftAt = now }

    /// Tells whether the app has to ask now. Only a real absence counts: the question itself also takes the app to the side for a moment.
    func returned(duringWorkout: Bool, at now: ContinuousClock.Instant = .now) -> Bool {
        guard let since = leftAt else { return false }
        leftAt = nil
        if on, !duringWorkout, now - since >= Self.away { locked = true }
        if !available { locked = false }
        return locked
    }

    func unlock(_ reason: String) async {
        if await prove(reason) { locked = false }
    }

    /// Turning the lock on asks for the owner first, which also shows that it works on this phone.
    func turnOn(_ reason: String) async {
        if await prove(reason) { on = true }
    }

    // MARK: The phone

    nonisolated static func phoneHasCode() -> Bool { LAContext().canEvaluatePolicy(.deviceOwnerAuthentication, error: nil) }

    nonisolated static func askPhone(_ reason: String) async -> Bool {
        (try? await LAContext().evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason)) ?? false
    }

    // MARK: The cover

    /// Called before the first screen shows and after every change of the scene.
    func follow(_ phase: ScenePhase, _ app: AppModel) {
        if phase == .background { left() }
        let ask = phase == .active && returned(duringWorkout: app.core.training.activeWorkout() != nil)
        show(locked || (on && phase != .active), app)
        if ask { Task { await self.ask(app) } }
    }

    func ask(_ app: AppModel) async {
        await unlock(app.t[.unlockTitle])
        show(locked, app)
    }

    private func show(_ visible: Bool, _ app: AppModel) {
        guard visible else {
            cover?.isHidden = true
            cover = nil
            return
        }
        guard cover == nil, let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first else { return }
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        let window = UIWindow(windowScene: scene)
        window.windowLevel = .alert + 1
        window.rootViewController = UIHostingController(rootView: LockCover().environment(app).environment(\.locale, app.locale))
        window.overrideUserInterfaceStyle = app.theme == "dark" ? .dark : app.theme == "light" ? .light : .unspecified
        window.isHidden = false
        cover = window
    }
}

/// Plain in the overview of open apps, and with a button when the app is really locked.
private struct LockCover: View {
    @Environment(AppModel.self) private var app
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let t = app.t
        let ground = Hue.training.ground(evening: scheme == .dark)
        ZStack {
            if app.lock.locked {
                ground.field.ignoresSafeArea()
                VStack(alignment: .leading, spacing: 24) {
                    Spacer()
                    Image(systemName: "lock.fill").font(.system(size: 56, weight: .bold)).accessibilityHidden(true)
                    Headline(t[.lockedTitle], .lead)
                    Spacer()
                    Go(t[.unlock], symbol: "lock.open.fill") { Task { await app.lock.ask(app) } }
                }
                .padding(24)
                .frame(maxWidth: pageWidth)
            } else {
                Color("Paper").ignoresSafeArea()
                Image("LaunchLogo").accessibilityHidden(true)
            }
        }
        .standing(on: ground)
    }
}
