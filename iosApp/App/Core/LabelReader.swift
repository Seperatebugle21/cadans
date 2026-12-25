import AVFoundation
import CadansCore
import ImageIO
import SwiftUI
import Vision

/// Reads the nutrition values on a photo of a label with the text recognition of iOS, completely on the device.
enum LabelReader {
    enum Trouble: Error { case unusable }

    /// Big enough for the small print of a label.
    private static let sharp = 2600

    static func read(_ data: Data) throws -> LabelReading {
        // The thumbnail has its right side up, whatever way the phone was held.
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true, kCGImageSourceCreateThumbnailWithTransform: true, kCGImageSourceThumbnailMaxPixelSize: sharp,
        ]
        guard let source = CGImageSourceCreateWithData(data as CFData, nil), let picture = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { throw Trouble.unusable }
        return try read(picture)
    }

    /// The table can stand sideways on a pack, and Vision wants to know which way is up.
    static func read(_ picture: CGImage) throws -> LabelReading {
        var best = FoodLabel.shared.read(pieces: try pieces(picture, .up))
        for turn in [CGImagePropertyOrientation.right, .left] where !best.sure {
            let other = FoodLabel.shared.read(pieces: try pieces(picture, turn))
            if other.sure || (other.found && !best.found) { best = other }
        }
        return best
    }

    private static func pieces(_ picture: CGImage, _ turn: CGImagePropertyOrientation) throws -> [LabelPiece] {
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .accurate
        // It would turn numbers and units into words.
        request.usesLanguageCorrection = false
        let known = (try? request.supportedRecognitionLanguages()) ?? []
        request.recognitionLanguages = ["en-US", "fr-FR", "de-DE", "nl-NL", "it-IT", "es-ES"].filter(known.contains)
        try VNImageRequestHandler(cgImage: picture, orientation: turn).perform([request])
        let sideways = turn != .up
        let width = Double(sideways ? picture.height : picture.width)
        let height = Double(sideways ? picture.width : picture.height)
        return (request.results ?? []).compactMap { line in
            guard let text = line.topCandidates(1).first?.string else { return nil }
            // Vision counts from the bottom of the picture, and the reader from the top.
            func middle(_ a: CGPoint, _ b: CGPoint) -> CGPoint { CGPoint(x: (a.x + b.x) / 2 * width, y: (1 - (a.y + b.y) / 2) * height) }
            let left = middle(line.topLeft, line.bottomLeft)
            let right = middle(line.topRight, line.bottomRight)
            let tall = hypot((line.topLeft.x - line.bottomLeft.x) * width, (line.topLeft.y - line.bottomLeft.y) * height)
            return LabelPiece(text: text, leftX: left.x, leftY: left.y, rightX: right.x, rightY: right.y, height: tall)
        }
    }
}

/// A camera that takes one photo at a time. The photo stays in the memory of the app.
final class PhotoCamera: NSObject, AVCapturePhotoCaptureDelegate {
    let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "app.cadans.label")
    private let output = AVCapturePhotoOutput()
    private var upright: AVCaptureDevice.RotationCoordinator?
    private var waiting: CheckedContinuation<Data?, Never>?
    private weak var preview: AVCaptureVideoPreviewLayer?

    func start(preview: AVCaptureVideoPreviewLayer) {
        self.preview = preview
        // The newer cameras go over to the lens for close by when the pack is near.
        guard let camera = AVCaptureDevice.default(.builtInTripleCamera, for: .video, position: .back) ?? .default(.builtInDualWideCamera, for: .video, position: .back) ?? .default(for: .video) else { return }
        let upright = AVCaptureDevice.RotationCoordinator(device: camera, previewLayer: preview)
        queue.async { [self] in
            guard session.inputs.isEmpty, let input = try? AVCaptureDeviceInput(device: camera) else { return }
            self.upright = upright
            session.beginConfiguration()
            session.sessionPreset = .photo
            if session.canAddInput(input) { session.addInput(input) }
            if session.canAddOutput(output) { session.addOutput(output) }
            session.commitConfiguration()
            // These cameras begin with the widest lens. This is the normal picture.
            if let normal = camera.virtualDeviceSwitchOverVideoZoomFactors.first, (try? camera.lockForConfiguration()) != nil {
                camera.videoZoomFactor = CGFloat(truncating: normal)
                camera.unlockForConfiguration()
            }
            session.startRunning()
        }
    }

    func stop() { queue.async { [self] in session.stopRunning() } }

    /// The photo as a file, or nil when the camera could not take one. A phone that lies flat cannot tell which way is up, and then
    /// `asShown` turns the photo the way the screen shows it.
    @MainActor func take(asShown: Bool = false) async -> Data? {
        let shown = asShown ? preview?.connection?.videoRotationAngle : nil
        return await withCheckedContinuation { next in
            queue.async { [self] in
                guard waiting == nil, session.isRunning, let connection = output.connection(with: .video), connection.isActive else { return next.resume(returning: nil) }
                if let angle = shown ?? upright?.videoRotationAngleForHorizonLevelCapture, connection.isVideoRotationAngleSupported(angle) { connection.videoRotationAngle = angle }
                waiting = next
                output.capturePhoto(with: AVCapturePhotoSettings(), delegate: self)
            }
        }
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let data = error == nil ? photo.fileDataRepresentation() : nil
        queue.async { [self] in
            waiting?.resume(returning: data)
            waiting = nil
        }
    }
}

struct PhotoPreview: UIViewRepresentable {
    let camera: PhotoCamera

    func makeCoordinator() -> PhotoCamera { camera }

    func makeUIView(context: Context) -> CameraPreview {
        let view = CameraPreview()
        view.preview.session = camera.session
        view.preview.videoGravity = .resizeAspectFill
        camera.start(preview: view.preview)
        return view
    }

    func updateUIView(_ view: CameraPreview, context: Context) {}

    static func dismantleUIView(_ view: CameraPreview, coordinator: PhotoCamera) { coordinator.stop() }
}
