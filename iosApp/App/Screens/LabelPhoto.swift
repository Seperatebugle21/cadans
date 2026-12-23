import AVFoundation
import CadansCore
import PhotosUI
import SwiftUI

/// Takes or picks a photo of a label and gives back the nutrition values that stand on it. It stays open when there are none.
struct LabelSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let onRead: (LabelReading) -> Void
    @State private var camera = PhotoCamera()
    @State private var allowed: Bool?
    @State private var item: PhotosPickerItem?
    @State private var reading = false
    @State private var failed = false

    var body: some View {
        let t = app.t
        NavigationStack {
            VStack(spacing: 14) {
                switch allowed {
                case true?:
                    PhotoPreview(camera: camera)
                        .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
                        .accessibilityLabel(t[.labelTitle])
                case false?:
                    EmptyNote(text: t[.labelDenied], action: t[.openSettings]) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    Spacer()
                default: Spacer()
                }
                Text(t[reading ? .labelReading : failed ? .labelNone : .labelHint]).look(.name).frame(maxWidth: .infinity, alignment: .leading)
                Quiet(t[.labelPrivacy]).frame(maxWidth: .infinity, alignment: .leading)
                if allowed == true {
                    Go(t[.labelTake], symbol: "camera.fill") { read { await camera.take() } }.disabled(reading)
                }
                PhotosPicker(selection: $item, matching: .images, preferredItemEncoding: .compatible) {
                    HStack(spacing: 10) {
                        Image(systemName: "photo.fill")
                        Text(t[.labelChoose])
                    }
                    .frame(maxWidth: .infinity)
                }
                .soft()
                .disabled(reading)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .smallTitle(t[.labelTitle], true)
            .toolbar { CloseButton() }
            .bar(ground.onSheet)
        }
        .sheetLook(ground)
        .task {
            guard AVCaptureDevice.default(for: .video) != nil else { return }
            allowed = await AVCaptureDevice.requestAccess(for: .video)
        }
        .onChange(of: item) { _, new in
            guard let new else { return }
            item = nil
            read { try? await new.loadTransferable(type: Data.self) }
        }
    }

    private func read(_ photo: @escaping () async -> Data?) {
        reading = true
        failed = false
        Task {
            let data = await photo()
            let found = await Task.detached(priority: .userInitiated) { data.flatMap { try? LabelReader.read($0) } }.value
            reading = false
            guard let found, found.found else {
                failed = true
                Feel.tap()
                AccessibilityNotification.Announcement(app.t[.labelNone]).post()
                return
            }
            Feel.done()
            onRead(found)
            dismiss()
        }
    }
}
