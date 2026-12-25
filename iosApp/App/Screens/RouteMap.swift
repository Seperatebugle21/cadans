import CadansCore
import CoreImage.CIFilterBuiltins
import MapKit
import SwiftUI

/// The way of an activity on a map in the colours of the place. Before somebody chose to see the map there is only the
/// way itself, because a map has to be asked from Apple, who then knows which part of the world is looked at.
struct RouteMap: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let route: [TrackPoint]
    let label: String
    @State private var picture: UIImage?
    @State private var missing = false
    @State private var grown = 0.0
    @State private var whole = false
    @State private var again = 0

    private struct Wish: Hashable {
        let size: CGSize
        let ground: Color
        let shown: Bool
        let again: Int
    }

    @State private var size = CGSize.zero

    var body: some View {
        let t = app.t
        let frame = WayFrame(route, size: size)
        VStack(alignment: .leading, spacing: 10) {
            ZStack {
                ground.panel
                if let picture, app.showsMaps { Image(uiImage: picture).resizable().transition(.opacity) }
                if size.width > 0 { drawing(frame) }
            }
            .frame(height: 320)
            .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
            .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
            .contentShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
            .onTapGesture { if app.showsMaps { whole = true } }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(label)
            .accessibilityAddTraits(app.showsMaps ? [.isImage, .isButton] : .isImage)
            if !app.showsMaps {
                Quiet(t[.mapAskApple])
                Button(t[.mapShow]) { app.showsMaps = true }.soft()
            } else if missing {
                Quiet(t[.mapMissing])
                Button(t[.retry]) { again += 1 }.soft()
            } else { Quiet(t[.mapByApple]) }
        }
        .task(id: Wish(size: size, ground: ground.field, shown: app.showsMaps, again: again)) { await look(frame) }
        .onAppear {
            guard grown == 0 else { return }
            if still { grown = 1 } else { withAnimation(.easeInOut(duration: 1.4).delay(0.25)) { grown = 1 } }
        }
        .fullScreenCover(isPresented: $whole) { WholeMap(route: route, title: label) }
    }

    @ViewBuilder
    private func drawing(_ frame: WayFrame) -> some View {
        let way = Path { $0.addLines(frame.points) }
        way.trimmedPath(from: 0, to: grown).stroke(ground.field, style: StrokeStyle(lineWidth: 10, lineCap: .round, lineJoin: .round))
        way.trimmedPath(from: 0, to: grown).stroke(ground.mark, style: StrokeStyle(lineWidth: 5.5, lineCap: .round, lineJoin: .round))
        if let first = frame.points.first, let last = frame.points.last {
            dot(ground.field, ground.mark).position(first)
            dot(ground.pop, ground.field).position(last).opacity(grown >= 1 ? 1 : 0)
        }
    }

    private func dot(_ inside: Color, _ around: Color) -> some View { Circle().fill(inside).frame(width: 12, height: 12).padding(4).background(around, in: Circle()) }

    private func look(_ frame: WayFrame) async {
        guard app.showsMaps, size.width > 10 else { return }
        missing = false
        let options = MKMapSnapshotter.Options()
        options.mapRect = frame.rect
        options.size = size
        let configuration = MKStandardMapConfiguration(elevationStyle: .flat, emphasisStyle: .muted)
        configuration.pointOfInterestFilter = .excludingAll
        options.preferredConfiguration = configuration
        // Always the light map: its light and dark parts become two colours of the place, by day and in the evening.
        options.traitCollection = UITraitCollection(userInterfaceStyle: .light)
        guard let map = try? await MKMapSnapshotter(options: options).start() else {
            if !Task.isCancelled { missing = true }
            return
        }
        let (dark, light) = ground.dark ? (UIColor(ground.quiet), UIColor(ground.panel)) : (UIColor(ground.ink), UIColor(ground.field))
        let image = map.image
        let painted = await Task.detached(priority: .userInitiated) { MapPaint.two(image, dark: dark, light: light) }.value
        if !Task.isCancelled { withAnimation(still ? nil : .easeOut(duration: 0.4)) { picture = painted } }
    }
}

/// Which part of the world fits around a way, and where the way is in it.
struct WayFrame {
    let rect: MKMapRect
    let points: [CGPoint]

    init(_ route: [TrackPoint], size: CGSize) {
        let places = route.map { MKMapPoint(CLLocationCoordinate2D(latitude: $0.latitude, longitude: $0.longitude)) }
        guard size.width > 0, size.height > 0, let first = places.first else {
            rect = .world
            points = []
            return
        }
        let (west, east) = (places.map(\.x).min() ?? first.x, places.map(\.x).max() ?? first.x)
        let (north, south) = (places.map(\.y).min() ?? first.y, places.map(\.y).max() ?? first.y)
        // Someone who ran around a field still wants to see a street.
        let least = 250 * MKMapPointsPerMeterAtLatitude(first.coordinate.latitude)
        let each = max(max((east - west) * 1.3, least) / size.width, max((south - north) * 1.3, least) / size.height)
        let around = MKMapRect(x: (west + east) / 2 - each * size.width / 2, y: (north + south) / 2 - each * size.height / 2, width: each * size.width, height: each * size.height)
        rect = around
        points = places.map { CGPoint(x: ($0.x - around.minX) / each, y: ($0.y - around.minY) / each) }
    }
}

enum MapPaint {
    /// Land and streets are nearly white on a quiet map, so the light end gets most of the room. Otherwise nothing would stand out.
    static func two(_ image: UIImage, dark: UIColor, light: UIColor) -> UIImage {
        guard let map = CIImage(image: image) else { return image }
        let grey = CIFilter.colorControls()
        grey.inputImage = map
        grey.saturation = 0
        let curve = CIFilter.toneCurve()
        curve.inputImage = grey.outputImage
        curve.point0 = CGPoint(x: 0, y: 0.25)
        curve.point1 = CGPoint(x: 0.5, y: 0.45)
        curve.point2 = CGPoint(x: 0.8, y: 0.68)
        curve.point3 = CGPoint(x: 0.94, y: 0.86)
        curve.point4 = CGPoint(x: 1, y: 1)
        let two = CIFilter.falseColor()
        two.inputImage = curve.outputImage
        two.color0 = CIColor(color: dark)
        two.color1 = CIColor(color: light)
        guard let result = two.outputImage, let drawn = CIContext().createCGImage(result, from: map.extent) else { return image }
        return UIImage(cgImage: drawn, scale: image.scale, orientation: .up)
    }
}

/// The same way on a map that can be moved and enlarged.
private struct WholeMap: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let route: [TrackPoint]
    let title: String

    var body: some View {
        let way = route.map { CLLocationCoordinate2D(latitude: $0.latitude, longitude: $0.longitude) }
        Map {
            MapPolyline(coordinates: way).stroke(ground.field, style: StrokeStyle(lineWidth: 11, lineCap: .round, lineJoin: .round))
            MapPolyline(coordinates: way).stroke(ground.accent, style: StrokeStyle(lineWidth: 6, lineCap: .round, lineJoin: .round))
            if let first = way.first, let last = way.last {
                Annotation(app.t[.mapStart], coordinate: first) { Circle().fill(ground.field).frame(width: 14, height: 14).padding(4).background(ground.accent, in: Circle()) }
                Annotation(app.t[.mapFinish], coordinate: last) { Circle().fill(ground.pop).frame(width: 14, height: 14).padding(4).background(ground.ink, in: Circle()) }
            }
        }
        .mapStyle(.standard(elevation: .flat, emphasis: .muted, pointsOfInterest: .excludingAll))
        .ignoresSafeArea()
        .accessibilityLabel(title)
        .overlay(alignment: .topLeading) { IconButton(symbol: "xmark", label: app.t[.close]) { dismiss() }.background(ground.field, in: Circle()).padding(16) }
    }
}
