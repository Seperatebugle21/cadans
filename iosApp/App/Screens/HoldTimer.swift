import CadansCore
import SwiftUI

/// Counts the seconds of something that is held. It goes on after the goal, until somebody stops it.
struct HoldSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let name: String
    var goal: Int?
    let onUse: (Int) -> Void

    @State private var second = -HoldSheet.lead
    @ScaledMetric(relativeTo: .largeTitle) private var figure = 140.0
    /// The seconds that somebody gets to go from the phone to the floor.
    private static let lead = 5

    private var aim: Int? { goal.flatMap { $0 > 0 ? $0 : nil } }

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(spacing: 12) {
                Spacer(minLength: 0)
                Text(second < 0 ? t[.holdReady] : aim.map { t.with(key: .holdGoal, first: t.held(seconds: Int32($0))) } ?? "").look(.title)
                // Has to be readable from the floor.
                Text(second < 0 ? "\(-second)" : second < 120 ? "\(second)" : t.clock(seconds: Int32(second)))
                    .font(.custom(Look.Weight.heavy.rawValue, fixedSize: min(figure, 190))).monospacedDigit().lineLimit(1).minimumScaleFactor(0.4)
                    .contentTransition(.numericText(value: Double(second)))
                    .accessibilityAddTraits(.updatesFrequently)
                if let aim { Meter(value: Double(min(max(second, 0), aim)), goal: Double(aim), label: t[.seconds]) }
                Spacer(minLength: 0)
                Go(t[.holdStop], symbol: "checkmark") { onUse(second) }.disabled(second < 1)
            }
            .frame(maxWidth: .infinity)
            .padding(16)
            .background(ground.field.ignoresSafeArea())
            .smallTitle(name, true)
            .bar(ground)
            .toolbar {
                CloseButton()
                ToolbarItem(placement: .primaryAction) { SoundButton() }
            }
        }
        .tint(ground.ink)
        .task { await count() }
    }

    private func count() async {
        let start = Date.now.addingTimeInterval(Double(Self.lead))
        while !Task.isCancelled {
            let now = Int(Date.now.timeIntervalSince(start).rounded(.down))
            if now != second {
                withAnimation(.snappy) { second = now }
                if now == aim { Feel.done() }
                if now == aim { Sounds.shared.play(.done) } else if now == 0 { Sounds.shared.play(.go) } else if (-3 ..< 0).contains(now) { Sounds.shared.play(.tick) }
            }
            try? await Task.sleep(for: .milliseconds(50))
        }
    }
}
