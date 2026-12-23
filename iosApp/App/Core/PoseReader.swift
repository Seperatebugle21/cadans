import AVFoundation
import CadansCore
import SwiftUI
import Vision

/// Finds the joints of one person with the body detection that is part of iOS, completely on the device.
enum PoseReader {
    struct Body {
        let left: BodySide
        let right: BodySide
    }

    /// The person who takes up most of the picture, or nil when nobody is there.
    static func read(_ handler: VNImageRequestHandler, width: Int, height: Int) throws -> Body? {
        let request = VNDetectHumanBodyPoseRequest()
        try handler.perform([request])
        let people = (request.results ?? []).compactMap { try? $0.recognizedPoints(.all) }
        guard let points = people.max(by: { size($0) < size($1) }) else { return nil }
        func joint(_ name: VNHumanBodyPoseObservation.JointName) -> BodyPoint {
            let found = points[name]
            // Vision is careful with its scores: from about 0.3 a joint is usable, where the counter expects 0.5. It
            // counts from the bottom of the picture, and the counter from the top.
            return BodyPoint(x: (found?.x ?? 0) * Double(width), y: (1 - (found?.y ?? 0)) * Double(height), confidence: min(1, Double(found?.confidence ?? 0) / 0.6))
        }
        return Body(
            left: BodySide(shoulder: joint(.leftShoulder), elbow: joint(.leftElbow), wrist: joint(.leftWrist), hip: joint(.leftHip), knee: joint(.leftKnee), ankle: joint(.leftAnkle)),
            right: BodySide(shoulder: joint(.rightShoulder), elbow: joint(.rightElbow), wrist: joint(.rightWrist), hip: joint(.rightHip), knee: joint(.rightKnee), ankle: joint(.rightAnkle))
        )
    }

    private static func size(_ points: [VNHumanBodyPoseObservation.JointName: VNRecognizedPoint]) -> Double {
        let seen = points.values.filter { $0.confidence > 0.1 }
        guard let left = seen.map(\.x).min(), let right = seen.map(\.x).max(), let low = seen.map(\.y).min(), let high = seen.map(\.y).max() else { return 0 }
        return (right - left) * (high - low)
    }
}

/// The camera picture for counting. Every picture is looked at once and then forgotten.
struct PoseCamera: UIViewRepresentable {
    typealias See = (Int64, BodySide?, BodySide?) -> Void
    let front: Bool
    let see: See

    func makeCoordinator() -> Eyes { Eyes(see: see) }

    func makeUIView(context: Context) -> CameraPreview {
        let view = CameraPreview()
        view.preview.session = context.coordinator.session
        view.preview.videoGravity = .resizeAspectFill
        context.coordinator.use(front: front, preview: view.preview)
        return view
    }

    func updateUIView(_ view: CameraPreview, context: Context) { context.coordinator.use(front: front, preview: view.preview) }

    static func dismantleUIView(_ view: CameraPreview, coordinator: Eyes) { coordinator.stop() }

    final class Eyes: NSObject, AVCaptureVideoDataOutputSampleBufferDelegate {
        let session = AVCaptureSession()
        private let queue = DispatchQueue(label: "app.cadans.pose")
        private let output = AVCaptureVideoDataOutput()
        private let see: See
        private var front: Bool?
        private var upright: AVCaptureDevice.RotationCoordinator?

        init(see: @escaping See) { self.see = see }

        func use(front: Bool, preview: AVCaptureVideoPreviewLayer) {
            guard front != self.front else { return }
            self.front = front
            guard let camera = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: front ? .front : .back) ?? .default(for: .video) else { return }
            let upright = AVCaptureDevice.RotationCoordinator(device: camera, previewLayer: preview)
            queue.async { [self] in
                guard let input = try? AVCaptureDeviceInput(device: camera) else { return }
                self.upright = upright
                session.beginConfiguration()
                session.sessionPreset = .vga640x480
                session.inputs.forEach(session.removeInput)
                if session.canAddInput(input) { session.addInput(input) }
                if session.outputs.isEmpty, session.canAddOutput(output) {
                    session.addOutput(output)
                    output.alwaysDiscardsLateVideoFrames = true
                    output.setSampleBufferDelegate(self, queue: queue)
                }
                session.commitConfiguration()
                if !session.isRunning { session.startRunning() }
            }
        }

        func stop() { queue.async { [self] in session.stopRunning() } }

        func captureOutput(_ output: AVCaptureOutput, didOutput buffer: CMSampleBuffer, from connection: AVCaptureConnection) {
            // The phone may lie on its side, so the pictures turn along with it.
            if let angle = upright?.videoRotationAngleForHorizonLevelCapture, connection.videoRotationAngle != angle, connection.isVideoRotationAngleSupported(angle) {
                connection.videoRotationAngle = angle
            }
            guard let pixels = CMSampleBufferGetImageBuffer(buffer) else { return }
            let ms = Int64(CMSampleBufferGetPresentationTimeStamp(buffer).seconds * 1000)
            let body = try? PoseReader.read(VNImageRequestHandler(cvPixelBuffer: pixels), width: CVPixelBufferGetWidth(pixels), height: CVPixelBufferGetHeight(pixels))
            DispatchQueue.main.async { [see] in see(ms, body?.left, body?.right) }
        }
    }
}

final class CameraPreview: UIView {
    override static var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
    var preview: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
}
