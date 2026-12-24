import CadansCore
import SwiftUI

/// Runs one request at a time and keeps what went wrong for the screen to show.
@MainActor
@Observable
final class Requests {
    private(set) var busy = false
    private(set) var problem: CloudProblem?

    func run(_ action: @escaping @MainActor () async throws -> Void) { Task { await wait(for: action) } }

    /// The action stays on the main thread, so that what it found and the end of the waiting come on the screen together.
    /// Otherwise a button that came with it can stay grey.
    func wait(for action: @MainActor () async throws -> Void) async {
        guard !busy else { return }
        busy = true
        problem = nil
        defer { busy = false }
        do { try await action() } catch { problem = (error.fromKotlin as? CloudException)?.problem ?? .server }
    }
}

struct Problem: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let requests: Requests

    var body: some View {
        if let problem = requests.problem {
            Text(problem == .offline ? app.t[.socialOffline] : app.t.name(value: problem)).look(.label).foregroundStyle(ground.error).padding(.bottom, 10)
        }
    }
}
