import AVKit
import CadansCore
import PhotosUI
import SwiftUI

/// A photo or video that somebody picks to go with a post or as proof.
@MainActor
@Observable
final class Picked {
    var ready: ReadyMedia?
    private(set) var working = false
    private(set) var problem: T?

    func take(_ item: PhotosPickerItem) async {
        working = true
        problem = nil
        defer { working = false }
        do { ready = try await MediaPrep.prepare(item) } catch MediaPrep.Trouble.tooLong { problem = .videoTooLong } catch { problem = .mediaUnusable }
    }
}

/// Shows what was picked, or the button to pick something. The app itself never sees the other photos on the phone.
struct PickMedia: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var item: PhotosPickerItem?
    let picked: Picked
    let label: String
    var rule = ProofRule.any

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            if let ready = picked.ready {
                MediaFrame(picture: ready.preview, width: Int(ready.file.width), height: Int(ready.file.height), video: ready.file.video)
                    .overlay(alignment: .topTrailing) { IconButton(symbol: "xmark", label: t[.remove], strong: true) { withAnimation(.settle) { picked.ready = nil } }.padding(10) }
            } else {
                PhotosPicker(selection: $item, matching: kinds, preferredItemEncoding: .compatible) {
                    HStack(spacing: 10) {
                        if picked.working { ProgressView() } else { Image(systemName: "photo.fill") }
                        Text(picked.working ? t[.loading] : label)
                    }
                }
                .soft()
                .disabled(picked.working)
            }
            if let problem = picked.problem { Text(t[problem]).look(.label).foregroundStyle(ground.error) }
            Quiet(t[.postPhotoBody])
        }
        .onChange(of: item) { _, new in
            guard let new else { return }
            item = nil
            Task { await picked.take(new) }
        }
    }

    private var kinds: PHPickerFilter {
        switch rule {
        case .photo: .images
        case .video: .videos
        default: .any(of: [.images, .videos])
        }
    }
}

/// The shape is known before the picture is there, so that nothing jumps. Extremely tall or wide pictures are cut.
struct MediaFrame: View {
    @Environment(\.ground) private var ground
    let picture: UIImage?
    let width: Int?
    let height: Int?
    let video: Bool

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
        Color.clear
            .aspectRatio(ratio, contentMode: .fit)
            .overlay { if let picture { Image(uiImage: picture).resizable().scaledToFill().transition(.opacity) } }
            .background(ground.panel)
            .overlay {
                if video {
                    Image(systemName: "play.fill").font(.system(size: 24, weight: .bold)).foregroundStyle(.white)
                        .frame(width: 64, height: 64).background(Ground.night, in: Circle())
                }
            }
            .clipShape(shape)
            .contentShape(shape)
            .animation(.settle, value: picture == nil)
    }

    private var ratio: CGFloat {
        guard let width, let height, width > 0, height > 0 else { return 1 }
        return min(max(CGFloat(width) / CGFloat(height), 0.75), 1.9)
    }
}

/// A photo or video from the server. Touching it opens it on the whole screen.
struct MediaView: View {
    let book: SocialBook
    let media: String
    let video: Bool
    let width: Int?
    let height: Int?
    let label: String
    @State private var picture: UIImage?
    @State private var address: URL?
    @State private var open = false

    var body: some View {
        Button { open = true } label: { MediaFrame(picture: picture, width: width, height: height, video: video) }
            .pressable()
            .accessibilityLabel(label)
            .task(id: media) { await load() }
            .fullScreenCover(isPresented: $open) { WholeMedia(picture: picture, video: video ? address : nil) }
    }

    /// Without a connection the place stays empty. The screen itself already tells that there is none.
    private func load() async {
        guard picture == nil else { return }
        if video {
            guard let text = try? await book.videoAddress(media: media), let url = URL(string: text) else { return }
            address = url
            picture = (try? await MediaPrep.firstFrame(AVURLAsset(url: url))).map { UIImage(cgImage: $0) }
        } else if let data = try? await book.photoData(media: media) {
            picture = await UIImage(data: data)?.byPreparingForDisplay()
        }
    }
}

private struct WholeMedia: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var player: AVPlayer?
    @State private var scale: CGFloat = 1
    @State private var place = CGSize.zero
    @GestureState private var pinch: CGFloat = 1
    @GestureState private var drag = CGSize.zero
    let picture: UIImage?
    let video: URL?

    var body: some View {
        ZStack(alignment: .topLeading) {
            Color.black.ignoresSafeArea()
            Group {
                if let player { VideoPlayer(player: player) } else if video == nil, let picture { photo(picture) } else { ProgressView().tint(.white) }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            Button { dismiss() } label: {
                Image(systemName: "xmark").font(.system(size: 18, weight: .bold)).foregroundStyle(.white).frame(width: 48, height: 48).background(Ground.night, in: Circle())
            }
            .pressable()
            .accessibilityLabel(app.t[.close])
            .padding(16)
        }
        .onAppear {
            guard let video, player == nil else { return }
            player = AVPlayer(url: video)
            player?.play()
        }
        .onDisappear { player?.pause() }
    }

    private func photo(_ picture: UIImage) -> some View {
        Image(uiImage: picture).resizable().scaledToFit()
            .scaleEffect(max(scale * pinch, 1))
            .offset(x: place.width + drag.width, y: place.height + drag.height)
            .gesture(
                MagnifyGesture().updating($pinch) { value, state, _ in state = value.magnification }
                    .onEnded { value in withAnimation(.settle) { set(scale * value.magnification) } }
                    .simultaneously(with: DragGesture().updating($drag) { value, state, _ in if scale > 1 { state = value.translation } }
                        .onEnded { value in if scale > 1 { place = CGSize(width: place.width + value.translation.width, height: place.height + value.translation.height) } })
            )
            .onTapGesture(count: 2) { withAnimation(.settle) { set(scale > 1 ? 1 : 2.5) } }
            .accessibilityHidden(true)
    }

    private func set(_ new: CGFloat) {
        scale = min(max(new, 1), 5)
        if scale == 1 { place = .zero }
    }
}
