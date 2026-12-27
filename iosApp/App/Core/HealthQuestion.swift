import CadansCore
import Observation

/// What happens behind every button that reads Apple Health: ask what may be read, read it, and tell how that went.
///
/// Apple Health sometimes never answers. The button then says so after a while and can be used again. An answer that comes
/// later still counts, because somebody may also take a long time on the page where Apple Health asks for permission.
@MainActor
@Observable
final class HealthQuestion {
    private(set) var busy = false
    private(set) var message: String?
    private var turn = 0
    private let patience: Double
    private let ask: () async throws -> Void
    private let load: @MainActor (AppModel, Bool) async throws -> Int

    init(
        patience: Double = 30, ask: @escaping () async throws -> Void = { try await HealthReader().ask() },
        load: @escaping @MainActor (AppModel, Bool) async throws -> Int = { app, all in try await app.readHealth(all: all) }
    ) {
        (self.patience, self.ask, self.load) = (patience, ask, load)
    }

    /// `done` gets how much was new, and gives back what to say about it.
    func read(_ app: AppModel, all: Bool, done: @MainActor (Int) async -> String?) async {
        turn += 1
        let mine = turn
        show(nil, busy: true)
        // Whether this phone has Apple Health is known already, so this is about the moment or the signature.
        let failed = app.t[.healthFailed]
        let waiting = Task {
            try? await Task.sleep(for: .seconds(patience))
            if !Task.isCancelled && turn == mine { show(failed, busy: false) }
        }
        do {
            try await ask()
            waiting.cancel()
            // Somebody pressed again in the meantime, and that one goes on.
            guard turn == mine else { return }
            show(nil, busy: true)
            app.healthConnected = true
            // Has an end by itself: every question to Apple Health gets its own time.
            let count = try await load(app, all)
            let result = await done(count)
            if turn == mine { show(result, busy: false) }
        } catch {
            waiting.cancel()
            if turn == mine { show(failed, busy: false) }
        }
    }

    private func show(_ message: String?, busy: Bool) {
        (self.message, self.busy) = (message, busy)
    }
}
