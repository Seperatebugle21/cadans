import AVFoundation
import CadansCore
import SwiftUI
import UserNotifications

/// The small sounds of a training. They play along with music. On a phone that is on silent they stay away, unless
/// headphones are connected: then nobody else hears them.
@MainActor
@Observable
final class Sounds {
    static let shared = Sounds()

    enum Cue: String, CaseIterable {
        /// The last seconds before something starts.
        case tick
        /// Begin: the rest is over, or the seconds start to run.
        case go
        /// The goal is reached.
        case done
        /// One more repetition.
        case rep
        /// Seen, but not counted.
        case miss
    }

    private(set) var on = true
    @ObservationIgnored private var book: TrainingBook?
    @ObservationIgnored private let speaker = Speaker()

    func attach(_ app: AppModel) {
        book = app.core.training
        on = app.core.training.hasSounds
    }

    func toggle() {
        on.toggle()
        book?.hasSounds = on
        play(.tick)
        // The sound of a rest that ends later is already planned.
        TrainingClock.shared.plan()
    }

    func play(_ cue: Cue) { if on { speaker.play(cue) } }

    /// A sound that still has to be read comes too late.
    func prepare() { speaker.prepare() }

    /// For a rest that ends while the app is not on the screen.
    var alert: UNNotificationSound? { on ? UNNotificationSound(named: UNNotificationSoundName("\(Cue.go.rawValue).wav")) : nil }

    /// Works away from the main thread: starting a sound can take a moment, and counting has to go on.
    private final class Speaker: @unchecked Sendable {
        private let queue = DispatchQueue(label: "app.cadans.sounds", qos: .userInteractive)
        private var players: [Cue: AVAudioPlayer] = [:]

        func prepare() { queue.async { [self] in Cue.allCases.forEach { player($0)?.prepareToPlay() } } }

        func play(_ cue: Cue) {
            queue.async { [self] in
                let session = AVAudioSession.sharedInstance()
                let alone = session.currentRoute.outputs.contains { [.headphones, .bluetoothA2DP, .bluetoothLE, .bluetoothHFP].contains($0.portType) }
                let category: AVAudioSession.Category = alone ? .playback : .ambient
                if session.category != category { try? session.setCategory(category, options: alone ? .mixWithOthers : []) }
                guard let player = player(cue) else { return }
                player.currentTime = 0
                player.play()
            }
        }

        private func player(_ cue: Cue) -> AVAudioPlayer? {
            if let ready = players[cue] { return ready }
            let made = Bundle.main.url(forResource: cue.rawValue, withExtension: "wav").flatMap { try? AVAudioPlayer(contentsOf: $0) }
            players[cue] = made
            return made
        }
    }
}

/// Turns the small sounds of a training off and on. The choice is remembered.
struct SoundButton: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        let on = Sounds.shared.on
        Button(app.t[on ? .soundOff : .soundOn], systemImage: on ? "speaker.wave.2.fill" : "speaker.slash.fill") { Sounds.shared.toggle() }
            .contentTransition(.symbolEffect(.replace))
            .onAppear { Sounds.shared.prepare() }
    }
}
