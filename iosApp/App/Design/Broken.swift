import CadansCore
import SwiftUI

/// What could not be read on one page.
@MainActor
@Observable
final class Broken {
    @ObservationIgnored fileprivate(set) var place: String
    private(set) var trouble: Trouble?
    /// Another number makes every part of the page read again.
    private(set) var turn = 0

    init(_ place: String) { self.place = place }

    func note(_ core: AppCore, _ error: Error) {
        trouble = core.troubles.broke(error: error.fromKotlin as? KotlinThrowable ?? KotlinThrowable(message: nil), place: place)
    }

    func again() {
        trouble = nil
        turn += 1
    }
}

extension View {
    /// A page on which something can go wrong while the rest of the app goes on. `place` is its name, for the people behind
    /// the app. A sheet has the name of the page under it.
    func forgiving(_ place: String? = nil) -> some View { modifier(Forgiving(place: place)) }
}

extension Route {
    /// Only which page it is, not of whom or of what.
    var place: String { String(String(describing: self).prefix { $0.isLetter }) }
}

private struct Forgiving: ViewModifier {
    @Environment(Broken.self) private var under: Broken?
    @Environment(\.barRoom) private var barRoom
    @State private var broken: Broken
    @State private var telling = false
    private let place: String?

    init(place: String?) {
        self.place = place
        _broken = State(initialValue: Broken(place ?? ""))
    }

    func body(content: Content) -> some View {
        content
            .environment(broken)
            .overlay(alignment: .bottom) {
                if broken.trouble != nil {
                    BrokenNote(again: broken.again) { telling = true }
                        .padding(.horizontal, 16).padding(.bottom, place == nil ? 16 : max(barRoom - 24, 16))
                        .transition(.opacity)
                }
            }
            .onAppear {
                if place == nil, let under { broken.place = "\(under.place) sheet" }
                Stops.at(broken.place)
            }
            .onDisappear { if place == nil, let under { Stops.at(under.place) } }
            .sheet(isPresented: $telling) { if let trouble = broken.trouble { TroubleSheet(trouble: trouble) } }
    }
}

private struct BrokenNote: View {
    @Environment(AppModel.self) private var app
    let again: () -> Void
    let tell: () -> Void

    var body: some View {
        let t = app.t
        Panel {
            Text(t[.brokenTitle]).look(.name)
            Quiet(t[.brokenBody])
            Flow(spacing: 8) {
                Button(t[.retry], action: again).filled()
                Button(t[.brokenTell], action: tell).soft()
            }
            .padding(.top, 6)
        }
        .frame(maxWidth: pageWidth)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("broken")
        .onAppear { AccessibilityNotification.Announcement(t[.brokenTitle]).post() }
    }
}

/// Shows what would be sent, and sends it only after a yes.
struct TroubleSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var requests = Requests()
    @State private var looking = false
    @State private var sent = false
    let trouble: Trouble

    var body: some View {
        let t = app.t
        let troubles = app.core.troubles
        let words = "\(trouble.about)\n\n\(trouble.message)"
        Drawer {
            Text(t[trouble.stopped ? .stoppedTitle : .troubleTitle]).look(.title).fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
            if sent {
                Text(t[.troubleSent]).look(.body)
                Button(t[.close]) { dismiss() }.soft()
            } else {
                if trouble.stopped { Text(t[.stoppedBody]).look(.body).fixedSize(horizontal: false, vertical: true) }
                Quiet(t[.troubleBody])
                if !troubles.canSend { Quiet(t[.troubleShare]) }
                if looking {
                    Text(words).font(.system(.footnote, design: .monospaced)).fixedSize(horizontal: false, vertical: true)
                } else {
                    Button(t[.troubleLook]) { looking = true }.flush()
                }
                Problem(requests: requests)
                Flow(spacing: 8) {
                    if troubles.canSend {
                        Button(t[.send]) {
                            requests.run {
                                try await troubles.send(trouble: trouble)
                                sent = true
                            }
                        }
                        .filled().disabled(requests.busy)
                    } else {
                        ShareLink(item: words) { Text(t[.share]) }.filled()
                            .simultaneousGesture(TapGesture().onEnded { troubles.settle(trouble: trouble) })
                    }
                    Button(t[.troubleNot]) {
                        troubles.settle(trouble: trouble)
                        dismiss()
                    }
                    .soft()
                }
            }
        }
    }
}

/// What the app has to say when it opens: that it stopped the last time, or what is new after an update.
struct FirstWords: ViewModifier {
    @Environment(AppModel.self) private var app
    @State private var words: Words?
    @State private var said = false

    private enum Words: Identifiable {
        case stopped(Trouble), news(Version)
        var id: Int { if case .stopped = self { 0 } else { 1 } }
    }

    func body(content: Content) -> some View {
        content
            .task(id: app.lock.locked) {
                guard !app.lock.locked, !said else { return }
                said = true
                if let trouble = app.core.troubles.waiting { words = .stopped(trouble) } else if let version = app.core.updates.news() { words = .news(version) }
            }
            .sheet(item: $words) { words in
                switch words {
                case let .stopped(trouble): TroubleSheet(trouble: trouble)
                case let .news(version): NewsSheet(version: version)
                }
            }
    }
}

private struct NewsSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let version: Version

    var body: some View {
        Drawer {
            Text(app.t.with(key: .updateNewsIn, first: version.name)).look(.title).accessibilityAddTraits(.isHeader)
            NewsList(news: version.news)
            Button(app.t[.close]) { dismiss() }.soft()
        }
        .onDisappear { app.core.updates.seen() }
    }
}

/// What is new in a version, one sentence under the other.
struct NewsList: View {
    let news: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(news, id: \.self) { Text($0).look(.body).fixedSize(horizontal: false, vertical: true) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
