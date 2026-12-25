import AVFoundation
import CadansCore
import CoreMotion
import PhotosUI
import SwiftUI

/// Takes or picks a photo of a plate, shows what lies on it, and gives that back once the person went through it.
struct PlateSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let meal: Meal
    let onDone: ([PlateItem]) -> Void
    @State private var picked: UIImage?
    @State private var square: UIImage?
    @State private var found: [PlateItem]?
    @State private var looking = false
    @State private var failed = false

    var body: some View {
        NavigationStack {
            if let found, let square {
                PlateResult(square: square, items: found, size: app.core.nutrition.plateSize, meal: meal, onAgain: again) { items in
                    dismiss()
                    onDone(items)
                }
            } else if let square {
                PlatePage(said: .plateLooking) {
                    Picture(square)
                    Scan()
                } buttons: { EmptyView() }
            } else if let picked {
                FitPhoto(photo: picked, failed: failed, onAgain: again) { shot, cut in look(shot) { cut } }
            } else {
                PlateCamera(failed: failed, looking: looking, onPick: { picked = $0; failed = $0 == nil }) { shot, take in look(shot, take) }
            }
        }
        .sheetLook(ground)
        #if DEBUG
        .onAppear { if picked == nil { picked = Sample.plate } }
        #endif
    }

    private func again() {
        square = nil
        picked = nil
        found = nil
    }

    private func look(_ shot: PlateShot, _ photo: @escaping () async -> UIImage?) {
        looking = true
        failed = false
        Task {
            let picture = await photo()
            withAnimation(.settle) { square = picture }
            let foods = app.core.nutrition.plateFoods()
            let items = await Task.detached(priority: .userInitiated) { picture?.cgImage.flatMap { try? PlateLooker.look($0, shot: shot, foods: foods) } ?? [] }.value
            looking = false
            if items.isEmpty {
                failed = true
                square = nil
                Feel.tap()
                AccessibilityNotification.Announcement(app.t[.plateNone]).post()
            } else {
                Feel.done()
                withAnimation(.settle) { found = items }
            }
        }
    }
}

/// The frame that all steps before the result share: the photo, what to do, and the buttons.
private struct PlatePage<Photo: View, Buttons: View>: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let said: T
    @ViewBuilder let photo: Photo
    @ViewBuilder let buttons: Buttons

    var body: some View {
        Page(title: app.t[.plateTitle]) {
            ZStack { photo }
                .frame(maxWidth: .infinity)
                .aspectRatio(1, contentMode: .fit)
                .background(ground.panel)
                .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
            Text(app.t[said]).look(.name).fixedSize(horizontal: false, vertical: true).padding(.vertical, 16)
            VStack(alignment: .leading, spacing: 12) { buttons }
            Quiet(app.t[.platePrivacy]).padding(.top, 12)
        }
        .toolbar { CloseButton() }
    }
}

private struct Picture: View {
    let square: UIImage
    init(_ square: UIImage) { self.square = square }

    var body: some View { Image(uiImage: square).resizable().scaledToFill().accessibilityHidden(true) }
}

/// How far the phone is from lying flat, in radians, and the direction on the screen in which it leans.
@MainActor
@Observable
final class Lean {
    private(set) var tilt = 0.0
    private(set) var way = Double.pi / 2
    @ObservationIgnored private let motion = CMMotionManager()

    func start() {
        guard motion.isDeviceMotionAvailable, !motion.isDeviceMotionActive else { return }
        motion.deviceMotionUpdateInterval = 1 / 15
        motion.startDeviceMotionUpdates(to: .main) { [weak self] now, _ in
            guard let pull = now?.gravity else { return }
            MainActor.assumeIsolated { self?.follow(pull) }
        }
    }

    private func follow(_ pull: CMAcceleration) {
        let screens = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let sideways = screens.first?.interfaceOrientation.isLandscape == true
        // Whether the screen looks up or, above a bed, down makes no difference.
        tilt = acos(min(1, abs(pull.z)))
        way = sideways ? atan2(pull.x, pull.y) : atan2(-pull.y, pull.x)
    }

    func stop() { motion.stopDeviceMotionUpdates() }
}

private struct PlateCamera: View {
    @Environment(AppModel.self) private var app
    let failed: Bool
    let looking: Bool
    let onPick: (UIImage?) -> Void
    let onShot: (PlateShot, @escaping () async -> UIImage?) -> Void
    @State private var camera = PhotoCamera()
    @State private var lean = Lean()
    @State private var allowed: Bool?
    @State private var item: PhotosPickerItem?

    var body: some View {
        let t = app.t
        let shot = PlateShot(size: app.core.nutrition.plateSize, tilt: lean.tilt, way: lean.way, edges: PlateEdges.companion.whole)
        PlatePage(said: failed ? .plateNone : allowed != true ? .plateOpenNote : lean.tilt > PlateShot.companion.TILTED ? .plateTilted : .plateHint) {
            switch allowed {
            case true?:
                PhotoPreview(camera: camera).accessibilityLabel(t[.plateTitle])
                PlateRing(shot: shot)
            case false?:
                EmptyNote(text: t[.labelDenied], action: t[.openSettings]) {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                }
                .padding(24)
            default: Image(systemName: "camera.fill").font(.system(size: 40, weight: .bold)).accessibilityHidden(true)
            }
        } buttons: {
            if allowed == true {
                Go(t[.labelTake], symbol: "camera.fill") { onShot(shot) { await camera.take(asShown: true).flatMap(UIImage.init)?.middle } }.disabled(looking)
            }
            PhotosPicker(selection: $item, matching: .images, preferredItemEncoding: .compatible) {
                HStack(spacing: 10) {
                    Image(systemName: "photo.fill")
                    Text(t[.labelChoose])
                }
                .frame(maxWidth: .infinity)
            }
            .soft()
            .disabled(looking)
        }
        .task {
            guard AVCaptureDevice.default(for: .video) != nil else { return }
            allowed = await AVCaptureDevice.requestAccess(for: .video)
            lean.start()
        }
        .onDisappear { lean.stop() }
        .onChange(of: item) { _, new in
            guard let new else { return }
            item = nil
            Task { onPick(try? await new.loadTransferable(type: Data.self).flatMap(UIImage.init)) }
        }
    }
}

/// A photo from the phone can show the plate anywhere, so the person puts it on the ring.
private struct FitPhoto: View {
    /// What the photo was taken from. Most people hold their phone slanted.
    private enum Angle: CaseIterable {
        case above, slanted, aside
        var text: T { switch self { case .above: .plateAbove; case .slanted: .plateSlanted; case .aside: .plateAside } }
        var tilt: Double { switch self { case .above: 0; case .slanted: 0.62; case .aside: 0.95 } }
    }

    @Environment(AppModel.self) private var app
    let photo: UIImage
    let failed: Bool
    let onAgain: () -> Void
    let onLook: (PlateShot, UIImage) -> Void
    @State private var angle = Angle.slanted
    /// How many times the smallest size that fills the square, and which point of the photo is in the middle, from 0 to 1.
    @State private var zoom = 1.0
    @State private var middle = CGPoint(x: 0.5, y: 0.5)
    @State private var before: (zoom: Double, middle: CGPoint)?

    private var short: CGFloat { min(photo.size.width, photo.size.height) }

    var body: some View {
        let t = app.t
        let edges = PlateEdges.companion.around(x: middle.x, y: middle.y, side: short / zoom, width: photo.size.width, height: photo.size.height)
        let shot = PlateShot(size: app.core.nutrition.plateSize, tilt: angle.tilt, way: .pi / 2, edges: edges)
        PlatePage(said: failed ? .plateNone : .plateFit) {
            GeometryReader { room in
                let side = room.size.width
                let scale = side * zoom / short
                Image(uiImage: photo).resizable()
                    .frame(width: photo.size.width * scale, height: photo.size.height * scale)
                    .position(x: side / 2 + (0.5 - middle.x) * photo.size.width * scale, y: side / 2 + (0.5 - middle.y) * photo.size.height * scale)
                    .accessibilityHidden(true)
                Color.clear.contentShape(Rectangle()).gesture(hands(side))
            }
            PlateRing(shot: shot)
        } buttons: {
            Quiet(t[.plateAngle])
            Choices(items: Angle.allCases, isOn: { $0 == angle }, name: { t[$0.text] }) { angle = $0 }
            Go(t[.plateLook]) { onLook(shot, photo.cut(around: middle, side: short / zoom)) }
            Button(action: onAgain) { Text(t[.plateAgain]).frame(maxWidth: .infinity) }.soft()
        }
    }

    private func hands(_ side: CGFloat) -> some Gesture {
        MagnifyGesture().simultaneously(with: DragGesture(minimumDistance: 1))
            .onChanged { now in
                let start = before ?? (zoom, middle)
                before = start
                // Below 1 there is room around the photo, for a plate that was cut off.
                zoom = min(6, max(0.6, start.zoom * (now.first?.magnification ?? 1)))
                let scale = side * zoom / short
                let moved = now.second?.translation ?? .zero
                middle = CGPoint(x: keep(start.middle.x - moved.width / scale / photo.size.width, photo.size.width), y: keep(start.middle.y - moved.height / scale / photo.size.height, photo.size.height))
            }
            .onEnded { _ in before = nil }
    }

    /// The photo stays in the square.
    private func keep(_ place: CGFloat, _ length: CGFloat) -> CGFloat {
        let half = short / length / zoom / 2
        return half >= 0.5 ? 0.5 : min(1 - half, max(half, place))
    }
}

/// Darkens what is not on the plate and draws where its edge has to be.
private struct PlateRing: View {
    let shot: PlateShot

    var body: some View {
        Canvas { canvas, size in
            let wide = size.width * PlateShot.companion.RING
            let tall = wide * shot.flatness
            // The direction in which it is flatter is the height of the oval.
            let turn = CGAffineTransform(translationX: size.width / 2, y: size.height / 2).rotated(by: shot.way - .pi / 2)
            let oval = Path(ellipseIn: CGRect(x: -wide / 2, y: -tall / 2, width: wide, height: tall)).applying(turn)
            var around = Path(CGRect(origin: .zero, size: size))
            around.addPath(oval)
            canvas.fill(around, with: .color(.black.opacity(0.45)), style: FillStyle(eoFill: true))
            canvas.stroke(oval, with: .color(.white), lineWidth: 3)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A light that goes over the photo while the model looks at it.
private struct Scan: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var down = false

    var body: some View {
        GeometryReader { room in
            Color.black.opacity(0.25)
            if !still {
                Capsule().fill(ground.action).frame(height: 6)
                    .offset(y: down ? room.size.height - 6 : 0)
                    .animation(.linear(duration: 1.1).repeatForever(autoreverses: true), value: down)
            }
        }
        .onAppear { down = true }
        .accessibilityHidden(true)
    }
}

private struct PlateResult: View {
    private enum Way: Identifiable {
        case amount(PlateItem), other(PlateItem), add
        var id: String {
            switch self {
            case let .amount(item): "amount\(item.id)"
            case let .other(item): "other\(item.id)"
            case .add: "add"
            }
        }
    }

    @Environment(AppModel.self) private var app
    let square: UIImage
    @State var items: [PlateItem]
    @State var size: PlateSize
    let meal: Meal
    let onAgain: () -> Void
    let onDone: ([PlateItem]) -> Void
    @State private var way: Way?
    @State private var next: Way?

    var body: some View {
        let t = app.t
        Page(title: t[.plateFound]) {
            Picture(square)
                .frame(maxWidth: .infinity)
                .aspectRatio(1, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
                .overlay { GeometryReader { room in marks(room.size) } }
            VStack(alignment: .leading, spacing: 4) {
                Rolling(t.kcal(value: OnPlate.shared.kcal(items: items)), .large)
                Quiet(t[.plateCheck])
            }
            .padding(.vertical, 16)
            VStack(spacing: 0) {
                ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                    if index > 0 { RuleLine() }
                    row(index + 1, item)
                }
            }
            Button { way = .add } label: { Label(t[.plateMore], systemImage: "plus") }.soft().padding(.top, 12)
            Heading(title: t[.plateSize])
            Choices(items: PlateSize.entries, isOn: { $0 == size }, name: { t.name(value: $0) }) { chosen in
                withAnimation(.settle) { items = OnPlate.shared.resized(items: items, from: size, to: chosen) }
                size = chosen
                app.core.nutrition.plateSize = chosen
            }
            VStack(spacing: 12) {
                Go(t.with(key: .plateAdd, first: t.name(value: meal)), symbol: "checkmark") { onDone(items) }.disabled(items.isEmpty)
                Button(action: onAgain) { Text(t[.plateAgain]).frame(maxWidth: .infinity) }.soft()
            }
            .padding(.top, 20)
        }
        .toolbar { CloseButton() }
        .sheet(item: $way, onDismiss: { way = next; next = nil }) { way in
            switch way {
            case let .amount(item):
                PortionSheet(food: item.food, initial: item.grams, action: t[.save], onDelete: { withAnimation(.settle) { items.removeAll { $0.id == item.id } } }, onOther: {
                    next = .other(item)
                    self.way = nil
                }) { grams in change(item.id) { $0.weighing(grams: grams) } }
            case let .other(item):
                FoodSearch(title: item.food.name, action: t[.add], ideas: nil, onPick: { food, grams in items = OnPlate.shared.replaced(items: items, id: item.id, food: food, grams: grams) }) { _ in EmptyView() }
            case .add:
                FoodSearch(title: t[.plateMore], action: t[.add], ideas: nil, onPick: { food, grams in items = OnPlate.shared.added(items: items, food: food, grams: grams) }) { _ in EmptyView() }
            }
        }
    }

    /// The numbers on the photo belong to the rows, so a screen reader needs only those.
    private func marks(_ room: CGSize) -> some View {
        ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
            if let x = item.x?.doubleValue, let y = item.y?.doubleValue {
                Button { way = .amount(item) } label: { Mark(number: index + 1).frame(width: 48, height: 48).contentShape(Circle()) }
                    .pressable()
                    .position(x: room.width * x, y: room.height * y)
                    .accessibilityHidden(true)
            }
        }
    }

    private func row(_ number: Int, _ item: PlateItem) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Button { way = .amount(item) } label: {
                    HStack(spacing: 12) {
                        Mark(number: number)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(item.food.name).look(.name).fixedSize(horizontal: false, vertical: true)
                            Quiet(t.about(item: item))
                        }
                        .multilineTextAlignment(.leading)
                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                    .accessibilityElement(children: .combine)
                }
                .pressable()
                IconButton(symbol: "minus", label: t.with(key: .plateLess, first: item.food.name)) { step(item, false) }
                IconButton(symbol: "plus", label: t.with(key: .platePlus, first: item.food.name)) { step(item, true) }
            }
            if !item.sure, !item.others.isEmpty {
                VStack(alignment: .leading, spacing: 4) {
                    Quiet(t[.plateMaybe])
                    Flow(spacing: 8) {
                        ForEach(item.others, id: \.food.code) { guess in
                            Choice(name: guess.food.name, on: false) { change(item.id) { $0.swap(guess: guess) } }
                        }
                    }
                }
                .padding(.leading, 40)
            }
        }
        .padding(.vertical, 10)
        .frame(minHeight: 72)
    }

    private func step(_ item: PlateItem, _ up: Bool) {
        Feel.tick()
        change(item.id) { $0.step(up: up) }
    }

    private func change(_ id: Int32, _ by: (PlateItem) -> PlateItem) {
        withAnimation(.settle) { items = items.map { $0.id == id ? by($0) : $0 } }
    }
}

private struct Mark: View {
    @Environment(\.ground) private var ground
    let number: Int

    var body: some View {
        Text("\(number)").look(.label).foregroundStyle(ground.onAction)
            .frame(width: 28, height: 28).background(ground.action, in: Circle()).accessibilityHidden(true)
    }
}
