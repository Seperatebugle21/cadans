import CadansCore
import Darwin
import Foundation

/// Writes down where it went wrong when the app stops, so that the next start can ask whether the maker may know.
/// Nothing leaves the phone here.
///
/// There are three ways to stop. The shared code tells its own errors, iOS tells those of its own parts, and for the rest
/// there is only a signal. The first two know the most, so what they wrote down stays.
enum Stops {
    /// Where the app is, for a moment at which only plain memory can still be read.
    nonisolated(unsafe) private static let place = UnsafeMutablePointer<CChar>.allocate(capacity: 64).cleared
    nonisolated(unsafe) private static var path: UnsafeMutablePointer<CChar>?
    nonisolated(unsafe) private static var words: (signal: UnsafeMutablePointer<CChar>, place: UnsafeMutablePointer<CChar>, end: UnsafeMutablePointer<CChar>)?
    nonisolated(unsafe) private static let digits = UnsafeMutablePointer<UInt8>.allocate(capacity: 2)
    nonisolated(unsafe) private static let frames = UnsafeMutablePointer<UnsafeMutableRawPointer?>.allocate(capacity: 64)

    static var file: URL { AppModel.dataFolder().appending(path: "stopped.txt") }

    /// The version that runs, and on what.
    static let app: ThisApp = {
        let info = Bundle.main.infoDictionary
        var machine = utsname()
        uname(&machine)
        let model = withUnsafeBytes(of: &machine.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
        let system = ProcessInfo.processInfo.operatingSystemVersion
        let small = system.patchVersion > 0 ? ".\(system.patchVersion)" : ""
        return ThisApp(
            version: info?["CFBundleShortVersionString"] as? String ?? "", build: Int32(info?["CFBundleVersion"] as? String ?? "") ?? 0,
            phone: "iOS \(system.majorVersion).\(system.minorVersion)\(small), \(model)"
        )
    }()

    private static func watch() {
        prepare(file)
        StopsKt.watchStops(about: app.words, place: { String(cString: place).nonEmpty }) { keep($0) }
        NSSetUncaughtExceptionHandler { error in
            // Not the reason: that can hold what somebody typed.
            let trouble = Trouble.companion.ofFrames(what: error.name.rawValue, frames: error.callStackSymbols, place: String(cString: Stops.place).nonEmpty, about: Stops.app.words)
            Stops.keep(trouble.toJson())
        }
        for number in [SIGILL, SIGTRAP, SIGABRT, SIGBUS, SIGFPE, SIGSEGV] { signal(number, stopped) }
    }

    /// Everything that writing needs, because after a signal the app cannot ask for memory any more.
    static func prepare(_ file: URL) {
        path = strdup(file.path)
        words = (strdup("signal "), strdup("\nplace "), strdup("\n"))
        // The first time it loads a part of the system.
        _ = backtrace(frames, 64)
    }

    static func at(_ name: String) { strlcpy(place, name, 64) }

    /// The first one that writes is the closest to what happened.
    private static func keep(_ text: String) {
        guard let path, access(path, F_OK) != 0 else { return }
        try? text.write(toFile: String(cString: path), atomically: true, encoding: .utf8)
    }

    /// Only calls that are allowed after a signal: no memory, no Swift texts.
    static func note(_ number: Int32) {
        guard let path, let words else { return }
        let to = open(path, O_WRONLY | O_CREAT | O_EXCL, 0o600)
        guard to >= 0 else { return }
        digits[0] = UInt8(48 + number / 10)
        digits[1] = UInt8(48 + number % 10)
        write(to, words.signal, strlen(words.signal))
        write(to, digits, 2)
        write(to, words.place, strlen(words.place))
        write(to, place, strlen(place))
        write(to, words.end, strlen(words.end))
        backtrace_symbols_fd(frames, backtrace(frames, 64), to)
        close(to)
    }

    /// What the last time left behind, once.
    nonisolated(unsafe) private(set) static var left: String?

    /// First looks what is there, because a new one would not be written over it.
    static func start() {
        left = try? String(contentsOf: file, encoding: .utf8)
        try? FileManager.default.removeItem(at: file)
        watch()
    }
}

private func stopped(_ number: Int32) {
    Stops.note(number)
    // iOS then closes the app as always, and makes its own report.
    signal(number, SIG_DFL)
    raise(number)
}

private extension UnsafeMutablePointer<CChar> {
    var cleared: Self {
        pointee = 0
        return self
    }
}
