import CadansCore
import SwiftUI

/// Holding a plank in front of the camera, which sees when it is over.
struct PlankSheet: View {
    @Environment(AppModel.self) private var app
    let name: String
    let onUse: (Int) -> Void

    @State private var plank = PlankTimer()
    @State private var phase = PlankPhase.ready
    @State private var seconds = 0
    @State private var message = T.plankReady

    var body: some View {
        let t = app.t
        let over = phase == .over
        WatchFrame(name: name, move: nil, falls: { phase == .holding && seconds >= 6 }, see: { ms, left, right in show(plank.see(ms: ms, left: left, right: right)) }) {
            Counted(value: seconds, text: seconds < 120 ? "\(seconds)" : t.clock(seconds: Int32(seconds)), unit: t[.seconds], onChange: over ? { correct($0) } : nil)
            Text(t[message]).look(.title)
            switch phase {
            case .ready:
                Quiet("\(t[.plankPlace]) \(t[.countPrivacy])")
                Go(t[.begin], symbol: "play.fill") {
                    plank.start(ms: now)
                    show(.tick)
                }
            case .over:
                Button(t[.retry]) {
                    plank.again()
                    show()
                }
                .soft()
                Go(t.with(key: .bestSave, first: t.held(seconds: Int32(seconds))), symbol: "checkmark") { onUse(seconds) }.disabled(seconds < 1)
            default:
                Go(t[.holdStop], symbol: "stop.fill") {
                    plank.stop()
                    show()
                }
            }
        }
        .task(id: phase) {
            while phase == .countdown, !Task.isCancelled {
                show(plank.tick(ms: now))
                try? await Task.sleep(for: .milliseconds(50))
            }
        }
    }

    private var now: Int64 { Int64(ProcessInfo.processInfo.systemUptime * 1000) }

    private func correct(_ by: Int32) {
        plank.correct(by: by)
        show()
    }

    private func show(_ cue: PlankCue = .nothing) {
        if phase != plank.phase { phase = plank.phase }
        if message != plank.message { message = plank.message }
        if seconds != Int(plank.seconds) { withAnimation(.snappy) { seconds = Int(plank.seconds) } }
        switch cue {
        case .tick: Sounds.shared.play(.tick)
        case .go: Sounds.shared.play(.go)
        case .slip: Sounds.shared.play(.miss)
        case .over:
            Sounds.shared.play(.done)
            Feel.done()
            // Who is on the floor does not see the screen.
            Voice.shared.say("\(app.t[plank.message]). \(app.t.with(key: .secondsCount, first: plank.seconds)).", language: app.t.language)
        default: break
        }
    }
}
