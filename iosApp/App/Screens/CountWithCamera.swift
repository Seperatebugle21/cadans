import AudioToolbox
import AVFoundation
import CadansCore
import SwiftUI

/// Counts a set through the camera. The person always has the last word about the number.
struct CountSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let name: String
    let joint: CountedJoint
    let onUse: (Int) -> Void

    @State private var counter: RepCounter?
    @State private var reps = 0
    @State private var state = CountState.notvisible
    @State private var allowed: Bool?
    @State private var front = true
    @ScaledMetric(relativeTo: .largeTitle) private var figure = 124.0

    static var available: Bool {
        #if DEBUG
        if Sample.simulatesPerson { return true }
        #endif
        return AVCaptureDevice.default(for: .video) != nil
    }

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(alignment: .leading, spacing: 12) {
                picture
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(ground.panel)
                    .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
                HStack {
                    IconButton(symbol: "minus", label: "\(t[.reps]) −1") { correct(-1) }
                    // Has to be readable from a few metres away.
                    Text("\(reps)").font(.custom(Look.Weight.heavy.rawValue, fixedSize: min(figure, 170))).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                        .contentTransition(.numericText(value: Double(reps)))
                        .frame(maxWidth: .infinity)
                        .accessibilityLabel("\(reps) \(t[.reps])")
                        .accessibilityAddTraits(.updatesFrequently)
                    IconButton(symbol: "plus", label: "\(t[.reps]) +1") { correct(1) }
                }
                Text(t[status]).look(.title)
                Quiet("\(t[joint == .shoulder ? .countPlaceShoulder : .countPlaceSide]) \(t[.countPrivacy])")
                Go(t.with(key: .countUse, first: reps.boxed), symbol: "checkmark") { onUse(reps) }.disabled(reps == 0)
            }
            .padding(16)
            .background(ground.field.ignoresSafeArea())
            .smallTitle(name, true)
            .bar(ground)
            .toolbar {
                CloseButton()
                ToolbarItem(placement: .primaryAction) { Button(t[.otherCamera], systemImage: "arrow.triangle.2.circlepath.camera") { front.toggle() } }
            }
        }
        .tint(ground.ink)
        .task {
            counter = RepCounter(joint: joint)
            #if DEBUG
            if Sample.simulatesPerson { return }
            #endif
            allowed = await AVCaptureDevice.requestAccess(for: .video)
        }
    }

    @ViewBuilder
    private var picture: some View {
        #if DEBUG
        if Sample.simulatesPerson { SimulatedPerson(joint: joint, see: see) } else { camera }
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

    private var status: T {
        switch state {
        case .holdstill: .countHoldStill
        case .counting: .countGoing
        default: .countStepIntoView
        }
    }

    private func see(_ ms: Int64, _ left: BodySide?, _ right: BodySide?) {
        guard let counter else { return }
        // Starting the sound can take a moment, and the pictures have to go on.
        if counter.see(ms: ms, left: left, right: right) { DispatchQueue.global(qos: .userInteractive).async { AudioServicesPlaySystemSound(1057) } }
        if state != counter.state { state = counter.state }
        if reps != Int(counter.reps) { withAnimation(.snappy) { reps = Int(counter.reps) } }
    }

    private func correct(_ by: Int32) {
        counter?.correct(by: by)
        reps = Int(counter?.reps ?? 0)
    }
}
