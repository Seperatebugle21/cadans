#if DEBUG
import CadansCore
import SwiftUI

extension Sample {
    /// A simulator has no camera. With -person the counter sees somebody who does five repetitions, or holds a plank.
    static var simulatesPerson: Bool { ProcessInfo.processInfo.arguments.contains("-person") }
}

struct SimulatedPerson: View {
    /// Nil is a plank, until it [falls].
    let move: CountedMove?
    let falls: () -> Bool
    let see: PoseCamera.See

    var body: some View {
        Color.clear.task {
            var ms: Int64 = 0
            func show(_ side: BodySide) async {
                ms += 50
                see(ms, nil, side)
                try? await Task.sleep(for: .milliseconds(12))
            }
            guard let move else {
                while !Task.isCancelled, !falls() { await show(Self.pushUp(0)) }
                while !Task.isCancelled { await show(Self.pushUp(1)) }
                return
            }
            for _ in 0..<40 { await show(Self.side(move, 0)) }
            for _ in 0..<5 {
                for step in 0...20 { await show(Self.side(move, Double(step) / 20)) }
                for step in 0...20 { await show(Self.side(move, 1 - Double(step) / 20)) }
            }
            while !Task.isCancelled { await show(Self.side(move, 0)) }
        }
    }

    private static func point(_ x: Double, _ y: Double) -> BodyPoint { BodyPoint(x: x, y: y, confidence: 0.9) }

    /// From beside, on straight arms at 0 and with the chest on the floor at 1.
    private static func pushUp(_ down: Double) -> BodySide {
        let high = 0.55 - 0.42 * down
        let out = max(0, 0.28 * 0.28 - high * high / 4).squareRoot()
        return BodySide(
            shoulder: point(0, 1 - high), elbow: point(-out, 1 - high / 2), wrist: point(0, 1),
            hip: point(0.5, 1 - high * 0.75), knee: point(0.95, 1 - high * 0.4), ankle: point(1.35, 1 - high * 0.1)
        )
    }

    /// From beside, straight at 0 and with the knees at 80 degrees at 1.
    private static func squat(_ down: Double) -> BodySide {
        let half = (176 - 96 * down) * .pi / 360
        let hip = point(-0.35 * down * cos(half), 1 - 0.9 * sin(half))
        return BodySide(
            shoulder: point(hip.x + 0.15 * down, hip.y - 0.5), elbow: point(hip.x + 0.2, hip.y - 0.3), wrist: point(hip.x + 0.3, hip.y - 0.4),
            hip: hip, knee: point(0.45 * cos(half), 1 - 0.45 * sin(half)), ankle: point(0, 1)
        )
    }

    private static func side(_ move: CountedMove, _ down: Double) -> BodySide {
        if move == .pushup { return pushUp(down) }
        if move == .squat { return squat(down) }
        let angle = (move == .shoulder ? 15 + 75 * down : 170 - 90 * down) * .pi / 180
        let none = point(0, 0)
        let end = point(0.5 + 0.3 * sin(angle), 0.5 - 0.3 * cos(angle))
        switch move {
        case .knee: return BodySide(shoulder: none, elbow: none, wrist: none, hip: point(0.5, 0.2), knee: point(0.5, 0.5), ankle: end)
        case .hip: return BodySide(shoulder: point(0.5, 0.2), elbow: none, wrist: none, hip: point(0.5, 0.5), knee: end, ankle: none)
        case .elbow: return BodySide(shoulder: point(0.5, 0.2), elbow: point(0.5, 0.5), wrist: end, hip: none, knee: none, ankle: none)
        default: return BodySide(shoulder: point(0.5, 0.5), elbow: end, wrist: none, hip: point(0.5, 0.2), knee: none, ankle: none)
        }
    }
}
#endif
