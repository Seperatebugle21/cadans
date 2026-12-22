#if DEBUG
import CadansCore
import SwiftUI

extension Sample {
    /// A simulator has no camera. With -person the counter sees somebody who does five repetitions.
    static var simulatesPerson: Bool { ProcessInfo.processInfo.arguments.contains("-person") }
}

struct SimulatedPerson: View {
    let joint: CountedJoint
    let see: PoseCamera.See

    var body: some View {
        Color.clear.task {
            var ms: Int64 = 0
            func show(_ degrees: Double) async {
                ms += 50
                see(ms, nil, side(degrees * .pi / 180))
                try? await Task.sleep(for: .milliseconds(12))
            }
            let (rest, end) = joint == .shoulder ? (15.0, 90.0) : (170.0, 80.0)
            for _ in 0..<40 { await show(rest) }
            for _ in 0..<5 {
                for step in 0...20 { await show(rest + (end - rest) * Double(step) / 20) }
                for step in 0...20 { await show(end + (rest - end) * Double(step) / 20) }
            }
            while !Task.isCancelled { await show(rest) }
        }
    }

    /// Every joint has the same angle, so it works for each exercise.
    private func side(_ angle: Double) -> BodySide {
        func point(_ x: Double, _ y: Double) -> BodyPoint { BodyPoint(x: x, y: y, confidence: 0.9) }
        func end(from middle: (Double, Double), _ base: Double) -> BodyPoint { point(middle.0 + 0.3 * sin(base), middle.1 - 0.3 * cos(base)) }
        switch joint {
        case .knee: return BodySide(shoulder: point(0, 0), elbow: point(0, 0), wrist: point(0, 0), hip: point(0.5, 0.2), knee: point(0.5, 0.5), ankle: end(from: (0.5, 0.5), angle))
        case .hip: return BodySide(shoulder: point(0.5, 0.2), elbow: point(0, 0), wrist: point(0, 0), hip: point(0.5, 0.5), knee: end(from: (0.5, 0.5), angle), ankle: point(0, 0))
        case .elbow: return BodySide(shoulder: point(0.5, 0.2), elbow: point(0.5, 0.5), wrist: end(from: (0.5, 0.5), angle), hip: point(0, 0), knee: point(0, 0), ankle: point(0, 0))
        default: return BodySide(shoulder: point(0.5, 0.5), elbow: end(from: (0.5, 0.5), angle), wrist: point(0, 0), hip: point(0.5, 0.2), knee: point(0, 0), ankle: point(0, 0))
        }
    }
}
#endif
