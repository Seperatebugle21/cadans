import AVFoundation
import CadansCore
import CoreTransferable
import ImageIO
import PhotosUI
import SwiftUI

/// A picked photo or video that is ready to send, with a picture of it for the screen.
struct ReadyMedia {
    let file: MediaFile
    let preview: UIImage
}

/// Makes a picked photo or video small enough to send. Both are made again from their pixels, so that nothing
/// about the place, the time or the device goes along.
enum MediaPrep {
    enum Trouble: Error { case tooLong, unusable }

    static func prepare(_ item: PhotosPickerItem) async throws -> ReadyMedia {
        if item.supportedContentTypes.contains(where: { $0.conforms(to: .audiovisualContent) && !$0.conforms(to: .image) }) {
            guard let movie = try await item.loadTransferable(type: PickedMovie.self) else { throw Trouble.unusable }
            defer { try? FileManager.default.removeItem(at: movie.url) }
            return try await video(movie.url)
        }
        guard let data = try await item.loadTransferable(type: Data.self) else { throw Trouble.unusable }
        return try await Task.detached { try photo(data) }.value
    }

    static func photo(_ data: Data) throws -> ReadyMedia {
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true, kCGImageSourceCreateThumbnailWithTransform: true, kCGImageSourceThumbnailMaxPixelSize: Int(MediaFile.companion.LONGEST_SIDE),
        ]
        guard let source = CGImageSourceCreateWithData(data as CFData, nil), let picture = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { throw Trouble.unusable }
        let size = CGSize(width: picture.width, height: picture.height)
        // Drawn on white: a JPEG has no transparency.
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        format.preferredRange = .standard
        let clean = UIGraphicsImageRenderer(size: size, format: format).image { canvas in
            UIColor.white.setFill()
            canvas.fill(CGRect(origin: .zero, size: size))
            UIImage(cgImage: picture).draw(in: CGRect(origin: .zero, size: size))
        }
        guard let bytes = clean.jpegData(compressionQuality: 0.84) else { throw Trouble.unusable }
        return ReadyMedia(file: SwiftNamesKt.mediaFile(data: bytes, video: false, width: Int32(picture.width), height: Int32(picture.height)), preview: clean)
    }

    static func video(_ url: URL) async throws -> ReadyMedia {
        let original = AVURLAsset(url: url)
        let length = try await original.load(.duration)
        guard length.seconds.isFinite, length.seconds > 0 else { throw Trouble.unusable }
        if length.seconds > Double(MediaFile.companion.LONGEST_VIDEO_SECONDS) + 1 { throw Trouble.tooLong }

        // Only the picture and the sound go into the new file. What the phone wrote next to them stays behind.
        let clean = AVMutableComposition()
        let whole = CMTimeRange(start: .zero, duration: length)
        guard let picture = try await original.loadTracks(withMediaType: .video).first,
              let track = clean.addMutableTrack(withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid) else { throw Trouble.unusable }
        try track.insertTimeRange(whole, of: picture, at: .zero)
        track.preferredTransform = try await picture.load(.preferredTransform)
        if let sound = try await original.loadTracks(withMediaType: .audio).first, let track = clean.addMutableTrack(withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid) {
            let part = try await sound.load(.timeRange)
            try track.insertTimeRange(part.intersection(whole), of: sound, at: part.start)
        }

        let out = FileManager.default.temporaryDirectory.appending(path: "\(UUID().uuidString).mp4")
        defer { try? FileManager.default.removeItem(at: out) }
        guard let session = AVAssetExportSession(asset: clean, presetName: AVAssetExportPreset1280x720) else { throw Trouble.unusable }
        session.outputURL = out
        session.outputFileType = .mp4
        session.shouldOptimizeForNetworkUse = true
        session.metadata = []
        session.metadataItemFilter = .forSharing()
        await session.export()
        try Task.checkCancellation()
        guard session.status == .completed else { throw Trouble.unusable }

        let made = AVURLAsset(url: out)
        let bytes = try Data(contentsOf: out)
        guard bytes.count <= Int(MediaFile.companion.MOST_BYTES), try await !tellsWhere(made) else { throw Trouble.unusable }
        let first = try await firstFrame(made)
        return ReadyMedia(file: SwiftNamesKt.mediaFile(data: bytes, video: true, width: Int32(first.width), height: Int32(first.height)), preview: UIImage(cgImage: first))
    }

    static func tellsWhere(_ asset: AVAsset) async throws -> Bool {
        try await asset.load(.metadata).contains { $0.identifier?.rawValue.lowercased().contains("location") == true || $0.commonKey == .commonKeyLocation }
    }

    static func firstFrame(_ asset: AVAsset) async throws -> CGImage {
        let reader = AVAssetImageGenerator(asset: asset)
        reader.appliesPreferredTrackTransform = true
        return try await reader.image(at: .zero).image
    }
}

/// A copy of a picked video. The library removes its own file as soon as it was handed over.
private struct PickedMovie: Transferable {
    let url: URL

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(importedContentType: .movie) { received in
            let copy = FileManager.default.temporaryDirectory.appending(path: "\(UUID().uuidString).\(received.file.pathExtension)")
            try FileManager.default.copyItem(at: received.file, to: copy)
            return PickedMovie(url: copy)
        }
    }
}
