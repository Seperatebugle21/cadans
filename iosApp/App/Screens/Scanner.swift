import AVFoundation
import SwiftUI

/// Reads a barcode with the camera, or takes the number when there is no camera or no permission.
struct ScannerSheet: View {
    @Environment(AppModel.self) private var app
    let onCode: (String) -> Void
    @State private var allowed: Bool?
    @State private var typed = ""

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(spacing: 16) {
                switch allowed {
                case true?:
                    CameraReader(onCode: found)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                        .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(.white.opacity(0.9), lineWidth: 2).frame(width: 260, height: 130) }
                        .accessibilityLabel(t[.scanHint])
                    Quiet(t[.scanHint])
                case false?:
                    EmptyNote(text: t[.cameraDenied], action: t[.openSettings]) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    Spacer()
                default: Spacer()
                }
                HStack(spacing: 12) {
                    TextField(t[.typeBarcode], text: $typed).keyboardType(.numberPad).textFieldStyle(.roundedBorder).accessibilityIdentifier("barcode")
                    Button(t[.search]) { found(typed.trimmed) }.buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent).disabled(typed.trimmed.count < 8)
                }
            }
            .padding(16)
            .navigationTitle(t[.scanBarcode])
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { CloseButton() }
        }
        .task {
            guard AVCaptureDevice.default(for: .video) != nil else { return }
            allowed = await AVCaptureDevice.requestAccess(for: .video)
        }
    }

    private func found(_ code: String) {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        onCode(code)
    }
}

struct CloseButton: ToolbarContent {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss

    var body: some ToolbarContent {
        ToolbarItem(placement: .cancellationAction) { Button(app.t[.close]) { dismiss() } }
    }
}

/// The camera picture. Codes are read on the device and nothing is recorded.
private struct CameraReader: UIViewRepresentable {
    let onCode: (String) -> Void

    func makeCoordinator() -> Reader { Reader(onCode: onCode) }

    func makeUIView(context: Context) -> Preview {
        let view = Preview()
        view.preview.session = context.coordinator.session
        view.preview.videoGravity = .resizeAspectFill
        context.coordinator.start()
        return view
    }

    func updateUIView(_ view: Preview, context: Context) {}

    static func dismantleUIView(_ view: Preview, coordinator: Reader) { coordinator.stop() }

    final class Preview: UIView {
        override static var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var preview: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }

    final class Reader: NSObject, AVCaptureMetadataOutputObjectsDelegate {
        let session = AVCaptureSession()
        private let queue = DispatchQueue(label: "app.cadans.scanner")
        private let onCode: (String) -> Void
        private var last: String?
        private var done = false

        init(onCode: @escaping (String) -> Void) { self.onCode = onCode }

        func start() {
            queue.async { [self] in
                guard let camera = AVCaptureDevice.default(for: .video), let input = try? AVCaptureDeviceInput(device: camera), session.canAddInput(input) else { return }
                session.beginConfiguration()
                session.addInput(input)
                let output = AVCaptureMetadataOutput()
                if session.canAddOutput(output) {
                    session.addOutput(output)
                    output.setMetadataObjectsDelegate(self, queue: .main)
                    output.metadataObjectTypes = [.ean13, .ean8, .upce].filter(output.availableMetadataObjectTypes.contains)
                }
                session.commitConfiguration()
                session.startRunning()
            }
        }

        func stop() { queue.async { [self] in session.stopRunning() } }

        func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject], from connection: AVCaptureConnection) {
            guard !done, let code = (objects.first as? AVMetadataMachineReadableCodeObject)?.stringValue else { return }
            // Two equal readings in a row, because a single one is sometimes wrong.
            guard code == last else {
                last = code
                return
            }
            done = true
            onCode(code)
        }
    }
}
