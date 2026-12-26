import CadansCore
import SwiftUI

private extension Ground {
    /// The more a muscle has to recover, the more it stands out. That also works without seeing the colours.
    func of(_ readiness: Readiness?) -> Color {
        switch readiness {
        case .tired?: Color(hex: 0xFFC62E)
        case .recovering?: ink.opacity(0.62)
        default: ink.opacity(0.2)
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

/// The front and the back of the body next to each other, with the state of every muscle.
private struct Bodies: View {
    @Environment(\.ground) private var ground
    let states: [MuscleState]
    var chosen: Muscle?
    var onPick: ((Muscle) -> Void)?

    var body: some View {
        HStack(spacing: 20) {
            side(behind: false)
            side(behind: true)
        }
        .accessibilityHidden(true)
    }

    @ViewBuilder
    private func side(behind: Bool) -> some View {
        let by = Dictionary(states.map { ($0.muscle, $0.readiness) }, uniquingKeysWith: { first, _ in first })
        let wide = BodyMap.shared.WIDTH
        GeometryReader { room in
            let scale = room.size.width / wide
            let canvas = Canvas { context, _ in
                context.scaleBy(x: scale, y: scale)
                for path in BodyLines.whole { context.fill(path, with: .color(ground.panel)) }
                for (muscle, path) in behind ? BodyLines.back : BodyLines.front {
                    context.fill(path, with: .color(ground.of(by[muscle])))
                    if muscle == chosen { context.stroke(path, with: .color(ground.ink), lineWidth: 1.4) }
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

private struct Legend: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground

    var body: some View {
        Flow(spacing: 14) {
            ForEach(Readiness.entries, id: \.self) { readiness in
                HStack(spacing: 8) {
                    Circle().fill(ground.of(readiness)).frame(width: 12, height: 12)
                    Quiet(app.t.name(value: readiness))
                }
            }
        }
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
            Bodies(states: states).frame(maxWidth: 420).frame(maxWidth: .infinity).padding(.vertical, 8)
            ForEach(t.tired(states: states), id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) }
            Legend().padding(.top, 4)
        }
        .multilineTextAlignment(.leading)
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }
}

struct BodyScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var states: [MuscleState]?
    @State private var chosen: Muscle?

    var body: some View {
        let t = app.t
        Page(title: t[.muscleMap]) {
            if let states {
                VStack(alignment: .leading, spacing: 14) {
                    VStack(spacing: 8) {
                        Bodies(states: states, chosen: chosen) { pick($0) }.frame(maxWidth: 520).frame(maxWidth: .infinity)
                        HStack(spacing: 20) {
                            Quiet(t[.bodyFront]).frame(maxWidth: .infinity)
                            Quiet(t[.bodyBack]).frame(maxWidth: .infinity)
                        }
                        .accessibilityHidden(true)
                    }
                    Legend()
                    Panel {
                        if let state = states.first(where: { $0.muscle == chosen }) {
                            Text("\(t.name(value: state.muscle)): \(t.name(value: state.readiness).lowercasedFirst)").look(.name)
                            Quiet(t.about(state: state))
                        } else { Text(t[.bodyTap]).fixedSize(horizontal: false, vertical: true) }
                    }
                }
                .padding(.vertical, 8)
                Rows(states.sorted { $0.tired > $1.tired }, id: \.muscle) { state in
                    Button { pick(state.muscle) } label: {
                        HStack(spacing: 14) {
                            Circle().fill(ground.of(state.readiness)).frame(width: 16, height: 16)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(t.name(value: state.muscle)).look(.name)
                                Quiet("\(t.name(value: state.readiness)) · \(t.about(state: state))")
                            }
                            .multilineTextAlignment(.leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(.vertical, 10).frame(minHeight: 64).contentShape(Rectangle())
                    }
                    .pressable()
                    .accessibilityAddTraits(state.muscle == chosen ? .isSelected : [])
                }
                Quiet(t[.bodyHow]).padding(.vertical, 16)
            }
        }
        .reads($states) { try $0.training.muscles() }
    }

    private func pick(_ muscle: Muscle) { chosen = chosen == muscle ? nil : muscle }
}
