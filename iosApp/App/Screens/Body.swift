import CadansCore
import SwiftUI

private let loud = Color(hex: 0xFFC62E)

extension Ground {
    /// The more a muscle has to recover, the more it stands out. That also works without seeing the colours.
    func of(_ readiness: Readiness?) -> Color {
        switch readiness {
        case .tired?: loud
        case .recovering?: ink.opacity(0.62)
        default: ink.opacity(0.2)
        }
    }

    /// The same for how much a muscle did.
    func of(_ level: WorkLevel?) -> Color {
        switch level {
        case .heavy?: loud
        case .solid?: ink.opacity(0.72)
        case .light?: ink.opacity(0.42)
        default: ink.opacity(0.14)
        }
    }
}

/// The lines of the body, made once.
@MainActor
private enum BodyLines {
    static let whole = BodyMap.shared.outline.map { path([$0]) }
    static let front = muscles(BodyMap.shared.front)
    static let back = muscles(BodyMap.shared.back)

    private static func muscles(_ parts: [BodyPart]) -> [(muscle: Muscle, path: Path)] {
        Muscle.entries.compactMap { muscle in
            let own = parts.filter { $0.muscle == muscle }
            return own.isEmpty ? nil : (muscle, path(own))
        }
    }

    private static func path(_ parts: [BodyPart]) -> Path {
        Path { path in
            for part in parts {
                let c = part.curve.map(\.doubleValue)
                func point(_ i: Int) -> CGPoint { CGPoint(x: c[i], y: c[i + 1]) }
                path.move(to: point(0))
                for i in stride(from: 2, to: c.count - 5, by: 6) { path.addCurve(to: point(i + 4), control1: point(i), control2: point(i + 2)) }
                path.closeSubpath()
            }
        }
    }
}

/// The front and the back of the body next to each other. `color` says how a muscle looks and `chosen` which ones have a line around them.
/// With `spoken` a screen reader can choose every muscle by its name, else a list below has to do that.
struct Bodies: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let color: (Muscle) -> Color
    var chosen: Set<Muscle> = []
    var spoken: String?
    var onPick: ((Muscle) -> Void)?

    var body: some View {
        let both = HStack(spacing: 20) {
            side(behind: false)
            side(behind: true)
        }
        if let spoken, let onPick {
            both.accessibilityElement(children: .ignore)
                .accessibilityLabel(spoken)
                .accessibilityValue(Muscle.entries.filter(chosen.contains).map { app.t.name(value: $0) }.joined(separator: ", "))
                .accessibilityActions { ForEach(Muscle.entries, id: \.self) { muscle in Button(app.t.name(value: muscle)) { onPick(muscle) } } }
        } else { both.accessibilityHidden(true) }
    }

    @ViewBuilder
    private func side(behind: Bool) -> some View {
        let wide = BodyMap.shared.WIDTH
        GeometryReader { room in
            let scale = room.size.width / wide
            let canvas = Canvas { context, _ in
                context.scaleBy(x: scale, y: scale)
                for path in BodyLines.whole { context.fill(path, with: .color(ground.panel)) }
                for (muscle, path) in behind ? BodyLines.back : BodyLines.front {
                    context.fill(path, with: .color(color(muscle)))
                    if chosen.contains(muscle) { context.stroke(path, with: .color(ground.ink), lineWidth: 1.4) }
                }
            }
            if let onPick {
                canvas.contentShape(Rectangle()).gesture(SpatialTapGesture().onEnded { tap in
                    guard let muscle = BodyMap.shared.at(x: tap.location.x / scale, y: tap.location.y / scale, back: behind) else { return }
                    Feel.tick()
                    onPick(muscle)
                })
            } else { canvas }
        }
        .aspectRatio(wide / BodyMap.shared.HEIGHT, contentMode: .fit)
    }
}

/// How tired every muscle is.
struct TiredBodies: View {
    @Environment(\.ground) private var ground
    let states: [MuscleState]
    var chosen: Muscle?
    var onPick: ((Muscle) -> Void)?

    var body: some View {
        let by = Dictionary(states.map { ($0.muscle, $0.readiness) }, uniquingKeysWith: { first, _ in first })
        Bodies(color: { ground.of(by[$0]) }, chosen: chosen.map { [$0] } ?? [], onPick: onPick)
    }
}

/// Which side is which, below the two bodies.
struct Sides: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        HStack(spacing: 20) {
            Quiet(app.t[.bodyFront]).frame(maxWidth: .infinity)
            Quiet(app.t[.bodyBack]).frame(maxWidth: .infinity)
        }
        .accessibilityHidden(true)
    }
}

/// What the colours mean.
struct Legend: View {
    let items: [(name: String, color: Color)]

    var body: some View {
        Flow(spacing: 14) {
            ForEach(items, id: \.name) { item in
                HStack(spacing: 8) {
                    Circle().fill(item.color).frame(width: 12, height: 12)
                    Quiet(item.name)
                }
            }
        }
    }
}

struct TiredLegend: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    var body: some View { Legend(items: Readiness.entries.map { (app.t.name(value: $0), ground.of($0)) }) }
}

struct WorkLegend: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    var body: some View { Legend(items: WorkLevel.entries.map { (app.t.name(value: $0), ground.of($0)) }) }
}

/// A muscle in the list below the map, with the colour that it has there.
struct MuscleRow: View {
    let name: String
    let note: String
    let color: Color
    let on: Bool
    let onPick: () -> Void

    var body: some View {
        Button(action: onPick) {
            HStack(spacing: 14) {
                Circle().fill(color).frame(width: 16, height: 16)
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).look(.name)
                    Quiet(note)
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.vertical, 10).frame(minHeight: 64).contentShape(Rectangle())
        }
        .pressable()
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// The muscle map on the page about health. It opens the page with everything about it.
struct BodyCard: View {
    @Environment(AppModel.self) private var app
    let states: [MuscleState]

    var body: some View {
        let t = app.t
        Panel {
            Text(t[.muscleMap]).look(.title)
            TiredBodies(states: states).frame(maxWidth: 420).frame(maxWidth: .infinity).padding(.vertical, 8)
            ForEach(t.tired(states: states), id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) }
            TiredLegend().padding(.top, 4)
        }
        .multilineTextAlignment(.leading)
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }
}
