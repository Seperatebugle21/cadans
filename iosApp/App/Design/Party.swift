import CadansCore
import SwiftUI

/// A broken record is worth a moment: a banner, paper in the air, a sound and a tap. It takes no touch away from the page.
@MainActor
@Observable
final class Party {
    struct Cheer: Equatable {
        let id = UUID()
        let text: String
    }

    fileprivate(set) var cheer: Cheer?

    /// The text says which record it is.
    func begin(_ text: String) {
        cheer = Cheer(text: text)
        Feel.done()
        Sounds.shared.play(.done)
    }
}

extension View {
    /// Where the party shows, on top of everything else of a page.
    func celebrates(_ party: Party) -> some View { overlay { Celebration(party: party) } }
}

private struct Celebration: View {
    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var flying = false
    let party: Party

    var body: some View {
        ZStack(alignment: .top) {
            Color.clear
            if let cheer = party.cheer {
                if flying { Confetti().id(cheer.id).ignoresSafeArea().accessibilityHidden(true) }
                Banner(text: cheer.text)
                    .padding(.horizontal, 16).padding(.top, 8)
                    .transition(still ? .opacity : .move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(still ? .easeOut(duration: 0.2) : .bounce, value: party.cheer)
        .allowsHitTesting(false)
        .task(id: party.cheer?.id) {
            guard let cheer = party.cheer else { return }
            flying = !still
            AccessibilityNotification.Announcement("\(app.t[.bestNew]) \(cheer.text)").post()
            try? await Task.sleep(for: .seconds(Confetti.flight))
            guard !Task.isCancelled else { return }
            flying = false
            try? await Task.sleep(for: .seconds(1.9))
            guard !Task.isCancelled else { return }
            party.cheer = nil
        }
    }
}

private struct Banner: View {
    @Environment(\.evening) private var evening
    @Environment(AppModel.self) private var app
    let text: String

    var body: some View {
        let night = Hue.night.ground(evening: evening)
        HStack(spacing: 14) {
            Image(systemName: "trophy.fill").font(.system(size: 22, weight: .bold)).foregroundStyle(night.onPop)
                .frame(width: 48, height: 48).background(night.pop, in: Circle()).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(app.t[.bestNew]).look(.title)
                Text(text).look(.body).fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(18)
        .frame(maxWidth: 520)
        .background(night.field, in: RoundedRectangle(cornerRadius: 30, style: .continuous))
        .painted(.night)
        .accessibilityElement(children: .combine)
    }
}

/// Pieces of paper that jump up from below and fall down again, in the colours of the app.
private struct Confetti: View {
    private struct Piece {
        let angle = Double.random(in: 1.18...1.82) * .pi
        let speed = Double.random(in: 0.55...1.3)
        let turns = Double.random(in: -3...3)
        let sway = Double.random(in: 0...6)
        let wide = Double.random(in: 7...13)
        let tall = Double.random(in: 11...20)
        let color: Color
    }

    static let flight = 2.6
    @State private var began = Date.now
    @State private var pieces: [Piece] = {
        let places: [Hue] = [.training, .food, .health, .sky, .blush, .friends]
        let colors = places.map { $0.ground(evening: false).field }
        return (0..<70).map { Piece(color: colors[$0 % colors.count]) }
    }()

    var body: some View {
        TimelineView(.animation) { now in
            Canvas { context, size in
                let time = now.date.timeIntervalSince(began) / Self.flight
                guard time > 0, time < 1 else { return }
                for piece in pieces { draw(piece, at: time, in: size, context) }
            }
        }
    }

    /// Up with its own speed, and down with the same weight for all.
    private func draw(_ piece: Piece, at time: Double, in size: CGSize, _ context: GraphicsContext) {
        let aside: Double = cos(piece.angle) * piece.speed * 0.95 * time
        let up: Double = sin(piece.angle) * piece.speed * 1.9 * time
        let down: Double = 1.75 * time * time
        let sway: Double = sin(time * 9 + piece.sway) * 10
        let x: Double = size.width * (0.5 + aside) + sway
        let y: Double = size.height * (0.92 + up + down)
        let tall: Double = piece.tall * (0.35 + 0.65 * abs(cos(time * 11 + piece.sway)))
        var own = context
        own.opacity = min(1, (1 - time) * 4)
        own.translateBy(x: x, y: y)
        own.rotate(by: .degrees(360 * piece.turns * time))
        own.fill(Path(roundedRect: CGRect(x: -piece.wide / 2, y: -tall / 2, width: piece.wide, height: tall), cornerRadius: 2), with: .color(piece.color))
    }
}
