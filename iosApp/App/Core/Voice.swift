import AVFoundation

/// Says a short sentence with the voice that the phone already has, for somebody who cannot see the screen during an
/// exercise. It works without a connection, and it follows the same button as the small sounds.
@MainActor
final class Voice {
    static let shared = Voice()
    private let speaker = AVSpeechSynthesizer()

    func say(_ text: String, language: String) {
        guard Sounds.shared.on, let voice = AVSpeechSynthesisVoice(language: language) else { return }
        speaker.stopSpeaking(at: .immediate)
        let sentence = AVSpeechUtterance(string: text)
        sentence.voice = voice
        speaker.speak(sentence)
    }

    /// Stops in the middle of a sentence.
    func hush() { speaker.stopSpeaking(at: .immediate) }
}
