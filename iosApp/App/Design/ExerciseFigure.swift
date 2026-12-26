import CadansCore
import SwiftUI

/// How an exercise is done, as a figure that moves. For somebody who prefers no movement the first and the last pose
/// stand next to each other. With `pose` it is only that last pose.
struct ExerciseFigure: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.resting) private var covered
    @State private var began = Date.now
    @State private var stopped: Date?
    @State private var seen = true
    let drawing: Drawing
    var pose = false

    var body: some View {
        let inks = Inks(ground)
        // Drawing it time after time where nobody sees it only costs battery.
        let rests = covered || !seen
        TimelineView(.animation(paused: still || pose || !drawing.moves || rests)) { time in
            Canvas { context, size in
                if pose { paint(drawing.end(), in: CGRect(origin: .zero, size: size), context, inks) } else if still && drawing.moves {
                    let half = CGSize(width: (size.width - 16) / 2, height: size.height)
                    paint(drawing.start(), in: CGRect(origin: .zero, size: half), context, inks)
                    paint(drawing.end(), in: CGRect(origin: CGPoint(x: half.width + 16, y: 0), size: half), context, inks)
                } else {
                    let now = drawing.at(time: time.date.timeIntervalSince(began))
                    var context = context
                    context.opacity = now.opacity
                    paint(now.shapes, in: CGRect(origin: .zero, size: size), context, inks)
                }
            }
        }
        .onGeometryChange(for: Bool.self) { proxy in
            proxy.bounds(of: .scrollView).map { $0.intersects(CGRect(origin: .zero, size: proxy.size)) } ?? true
        } action: { seen = $0 }
        .onChange(of: rests) { _, rests in
            // It goes on from the pose in which it stopped.
            if !rests, let stopped { began += Date.now.timeIntervalSince(stopped) }
            stopped = rests ? .now : nil
        }
    }

    private func paint(_ shapes: [FigureShape], in room: CGRect, _ context: GraphicsContext, _ inks: Inks) {
        // Somebody who lies down does not become larger than somebody who stands.
        let scale = min(room.width / max(drawing.width, 1.1), room.height / max(drawing.height, 1.1))
        let middle = drawing.left + drawing.width / 2
        let low = drawing.floor ? room.maxY : room.midY + drawing.height * scale / 2
        func place(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: room.midX + (x - middle) * scale, y: low - (y - drawing.bottom) * scale) }
        if drawing.floor {
            let y = min(place(0, 0).y, room.maxY - 1)
            context.stroke(Path { $0.move(to: CGPoint(x: room.minX, y: y)); $0.addLine(to: CGPoint(x: room.maxX, y: y)) }, with: .color(inks[.prop]), lineWidth: 2)
        }
        for shape in shapes {
            let numbers = shape.points.map(\.doubleValue)
            let points = stride(from: 0, to: numbers.count - 1, by: 2).map { place(numbers[$0], numbers[$0 + 1]) }
            guard let first = points.first else { continue }
            let color = GraphicsContext.Shading.color(inks[shape.ink])
            let wide = shape.width * scale
            let circle = Path(ellipseIn: CGRect(x: first.x - wide, y: first.y - wide, width: 2 * wide, height: 2 * wide))
            let round = StrokeStyle(lineWidth: wide, lineCap: .round, lineJoin: .round)
            switch shape.kind {
            case .dot: context.fill(circle, with: color)
            case .ring: context.stroke(circle, with: color, lineWidth: max(0.035 * scale, 1.5))
            case .area:
                let path = Path { $0.addLines(points); $0.closeSubpath() }
                context.fill(path, with: color)
                context.stroke(path, with: color, style: round)
            default: context.stroke(Path { $0.addLines(points) }, with: color, style: round)
            }
        }
    }

    /// The colours on one ground. The muscles that work have a colour that nothing else in the drawing has.
    struct Inks {
        static func muscle(_ ground: Ground) -> Color { Color(hex: ground.dark ? 0xF0441A : 0xFFC62E) }

        private let far, body, gap, gear, prop, muscle: Color

        init(_ ground: Ground) {
            far = ground.ink.toward(ground.field, 0.52)
            body = ground.ink
            gap = ground.field
            gear = Color(hex: ground.dark ? 0xFFC62E : 0xFFFFFF)
            prop = ground.ink.toward(ground.field, 0.78)
            muscle = Self.muscle(ground)
        }

        subscript(_ ink: Ink) -> Color {
            switch ink {
            case .far: far
            case .gap: gap
            case .gear: gear
            case .prop: prop
            case .muscle: muscle
            default: body
            }
        }
    }
}

/// The figure on the page of an exercise, with the muscles below it in the colour that they have in the drawing.
struct ExercisePicture: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var width: CGFloat = 340
    let exercise: Exercise
    let drawing: Drawing

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 12) {
            ExerciseFigure(drawing: drawing)
                .frame(maxWidth: .infinity)
                .frame(height: min(280, max(120, width * drawing.height / max(drawing.width, 1.1))))
                .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
                .accessibilityElement()
                .accessibilityLabel(t.with(key: .exerciseDrawing, first: exercise.name))
                .accessibilityAddTraits(.isImage)
                .accessibilityIdentifier("drawing")
            HStack(spacing: 8) {
                Circle().fill(ExerciseFigure.Inks.muscle(ground)).frame(width: 12, height: 12)
                Text(exercise.primary.map { t.name(value: $0) }.joined(separator: ", ")).look(.label)
            }
            .accessibilityHidden(true)
        }
        .padding(.top, 8).padding(.bottom, 20)
    }
}

/// The figure on a small tile in the colour of the place, next to the name of an exercise.
struct ExerciseTile: View {
    @Environment(\.evening) private var evening
    let drawing: Drawing

    var body: some View {
        let ground = Hue.training.ground(evening: evening)
        ExerciseFigure(drawing: drawing)
            .padding(10)
            .frame(width: 104, height: 104)
            .background(ground.field, in: RoundedRectangle(cornerRadius: 28, style: .continuous))
            .environment(\.ground, ground)
            .accessibilityHidden(true)
    }
}

private extension Color {
    /// Somewhere between two colours that do not depend on the appearance of the phone.
    func toward(_ other: Color, _ share: CGFloat) -> Color {
        var a = (CGFloat(0), CGFloat(0), CGFloat(0), CGFloat(0))
        var b = a
        UIColor(self).getRed(&a.0, green: &a.1, blue: &a.2, alpha: &a.3)
        UIColor(other).getRed(&b.0, green: &b.1, blue: &b.2, alpha: &b.3)
        return Color(red: a.0 + (b.0 - a.0) * share, green: a.1 + (b.1 - a.1) * share, blue: a.2 + (b.2 - a.2) * share)
    }
}
