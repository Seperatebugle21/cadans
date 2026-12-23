import AVFoundation
import CadansCore
import SwiftUI

/// A whole screen with the picture of the camera, and what the app says about it below.
struct WatchFrame<Content: View>: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let name: String
    /// What somebody in a simulator does. Nil is a plank.
    let move: CountedMove?
    var falls: () -> Bool = { false }
    let see: PoseCamera.See
    @ViewBuilder let below: Content

    @State private var allowed: Bool?
    @State private var front = true
    /// A workout below this one already keeps the screen on.
    @State private var awake = false

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(alignment: .leading, spacing: 12) {
                picture
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(ground.panel)
                    .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
                below
            }
            .padding(16)
            .background(ground.field.ignoresSafeArea())
            .smallTitle(name, true)
            .bar(ground)
            .toolbar {
                CloseButton()
                ToolbarItemGroup(placement: .primaryAction) {
                    SoundButton()
                    Button(t[.otherCamera], systemImage: "arrow.triangle.2.circlepath.camera") { front.toggle() }
                }
            }
        }
        .tint(ground.ink)
        // Nobody touches the screen during an exercise.
        .onAppear {
            awake = UIApplication.shared.isIdleTimerDisabled
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear { UIApplication.shared.isIdleTimerDisabled = awake }
        .task {
            #if DEBUG
            if Sample.simulatesPerson { return }
            #endif
            allowed = await AVCaptureDevice.requestAccess(for: .video)
        }
    }

    @ViewBuilder
    private var picture: some View {
        #if DEBUG
        if Sample.simulatesPerson { SimulatedPerson(move: move, falls: falls, see: see) } else { camera }
        #else
        camera
        #endif
    }

    @ViewBuilder
    private var camera: some View {
        switch allowed {
        case true?: PoseCamera(front: front, see: see).accessibilityHidden(true)
        case false?:
            EmptyNote(text: app.t[.countCameraDenied], action: app.t[.openSettings]) {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            .padding(16)
        default: Color.clear
        }
    }
}

/// The number below the picture. It has to be readable from a few metres away.
struct Counted: View {
    let value: Int
    let text: String
    let unit: String
    let onChange: ((Int32) -> Void)?
    @ScaledMetric(relativeTo: .largeTitle) private var figure = 124.0

    var body: some View {
        HStack {
            if let onChange { IconButton(symbol: "minus", label: "\(unit) −1") { onChange(-1) } }
            Text(text).font(.custom(Look.Weight.heavy.rawValue, fixedSize: min(figure, 170))).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                .contentTransition(.numericText(value: Double(value)))
                .frame(maxWidth: .infinity)
                .accessibilityLabel("\(text) \(unit)")
                .accessibilityAddTraits(.updatesFrequently)
            if let onChange { IconButton(symbol: "plus", label: "\(unit) +1") { onChange(1) } }
        }
    }
}

/// Counts a set through the camera. The person always has the last word about the number.
struct CountSheet: View {
    @Environment(AppModel.self) private var app
    let name: String
    let move: CountedMove
    let onUse: (Int) -> Void

    @State private var counter: RepCounter?
    @State private var reps = 0
    @State private var state = CountState.notvisible

    static var available: Bool {
        #if DEBUG
        if Sample.simulatesPerson { return true }
        #endif
        return AVCaptureDevice.default(for: .video) != nil
    }

    var body: some View {
        let t = app.t
        WatchFrame(name: name, move: move, see: see) {
            Counted(value: reps, text: "\(reps)", unit: t[.reps]) { correct($0) }
            Text(t[status]).look(.title)
            Quiet("\(t[place]) \(t[.countPrivacy])")
            Go(t.with(key: .countUse, first: reps.boxed), symbol: "checkmark") { onUse(reps) }.disabled(reps == 0)
        }
        .task { counter = RepCounter(move: move) }
    }

    private var status: T {
        switch state {
        case .getready: .countGetReady
        case .counting: .countGoing
        case .tooshallow: .countTooShallow
        default: .countStepIntoView
        }
    }

    /// Where the phone has to stand to see this well.
    private var place: T {
        switch move {
        case .pushup, .squat: .countPlaceBody
        case .shoulder: .countPlaceShoulder
        default: .countPlaceSide
        }
    }

    private func see(_ ms: Int64, _ left: BodySide?, _ right: BodySide?) {
        guard let counter else { return }
        switch counter.see(ms: ms, left: left, right: right) {
        case .repetition: Sounds.shared.play(.rep)
        case .shallow: Sounds.shared.play(.miss)
        default: break
        }
        if counter.speaks { Voice.shared.say(app.t[.countSayShallow], language: app.t.language) }
        if state != counter.state { state = counter.state }
        if reps != Int(counter.reps) { withAnimation(.snappy) { reps = Int(counter.reps) } }
    }

    private func correct(_ by: Int32) {
        counter?.correct(by: by)
        reps = Int(counter?.reps ?? 0)
    }
}
