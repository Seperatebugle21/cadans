import AVFoundation
import SwiftUI

/// Reads a barcode with the camera, or takes the number when there is no camera or no permission. With `square` it reads the code of a friend.
struct ScannerSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    var square = false
    let onCode: (String) -> Void
    @State private var allowed: Bool?
    @State private var typed = ""

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(spacing: 16) {
                switch allowed {
                case true?:
                    CameraReader(square: square, onCode: found)
                        .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
                        .overlay { RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(.white, lineWidth: 4).frame(width: 260, height: square ? 260 : 140) }
                        .accessibilityLabel(t[square ? .friendScanHint : .scanHint])
                    Quiet(t[square ? .friendScanHint : .scanHint])
                case false?:
                    EmptyNote(text: t[.cameraDenied], action: t[.openSettings]) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    Spacer()
                default: Spacer()
                }
                // The code of a friend is typed on the page itself.
                if !square {
                    HStack(spacing: 12) {
                        Words(t[.typeBarcode], text: $typed).keyboardType(.numberPad).accessibilityIdentifier("barcode").framed()
                        Button(t[.search]) { found(typed.trimmed) }.filled().disabled(typed.trimmed.count < 8)
                    }
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .smallTitle(t[square ? .friendScan : .scanBarcode], true)
            .toolbar { CloseButton() }
            .bar(ground.onSheet)
        }
        .sheetLook(ground)
        .task {
            guard AVCaptureDevice.default(for: .video) != nil else { return }
            allowed = await AVCaptureDevice.requestAccess(for: .video)
        }
    }

    private func found(_ code: String) {
        Feel.done()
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
    let square: Bool
    let onCode: (String) -> Void

    func makeCoordinator() -> Reader { Reader(square: square, onCode: onCode) }

    func makeUIView(context: Context) -> CameraPreview {
        let view = CameraPreview()
        view.preview.session = context.coordinator.session
        view.preview.videoGravity = .resizeAspectFill
        context.coordinator.start()
        return view
    }

    func updateUIView(_ view: CameraPreview, context: Context) {}

    static func dismantleUIView(_ view: CameraPreview, coordinator: Reader) { coordinator.stop() }

    final class Reader: NSObject, AVCaptureMetadataOutputObjectsDelegate {
        let session = AVCaptureSession()
        private let queue = DispatchQueue(label: "app.cadans.scanner")
        private let kinds: [AVMetadataObject.ObjectType]
        private let onCode: (String) -> Void
        private var last: String?
        private var done = false

        init(square: Bool, onCode: @escaping (String) -> Void) {
            kinds = square ? [.qr] : [.ean13, .ean8, .upce]
            self.onCode = onCode
        }

        func start() {
            queue.async { [self] in
                guard let camera = AVCaptureDevice.default(for: .video), let input = try? AVCaptureDeviceInput(device: camera), session.canAddInput(input) else { return }
                session.beginConfiguration()
                session.addInput(input)
                let output = AVCaptureMetadataOutput()
                if session.canAddOutput(output) {
                    session.addOutput(output)
                    output.setMetadataObjectsDelegate(self, queue: .main)
                    output.metadataObjectTypes = kinds.filter(output.availableMetadataObjectTypes.contains)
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
