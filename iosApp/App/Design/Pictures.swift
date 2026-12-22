import CadansCore
import SwiftUI

// Every picture shows something real: the plates that are on the bar, how full the day's plate is, how high the water stands.

private func disc(_ middle: CGPoint, _ radius: CGFloat) -> Path {
    let r = max(radius, 0)
    return Path(ellipseIn: CGRect(x: middle.x - r, y: middle.y - r, width: r * 2, height: r * 2))
}

private func arc(_ middle: CGPoint, _ radius: CGFloat, from: CGFloat, by: CGFloat) -> Path {
    Path { $0.addArc(center: middle, radius: radius, startAngle: .degrees(Double(from)), endAngle: .degrees(Double(from + by)), clockwise: false) }
}

private func block(_ rect: CGRect, _ corner: CGFloat) -> Path { Path(roundedRect: rect, cornerRadius: min(corner, min(rect.width, rect.height) / 2)) }

/// A bar with these plates on each side, slid on one after the other.
struct Barbell: View {
    @Environment(\.ground) private var ground
    let plates: [Double]

    private static let sizes: [Double: CGFloat] = [25: 1, 20: 0.96, 15: 0.82, 10: 0.68, 5: 0.52, 2.5: 0.42, 1.25: 0.34]

    var body: some View {
        let ink = ground.ink
        Alive { context, size, grown, _, _ in
            let middle = size.height / 2
            let thick = size.width * 0.07
            context.fill(block(CGRect(x: 0, y: middle - size.height * 0.03, width: size.width, height: size.height * 0.06), 99), with: .color(ink))
            for (index, kg) in plates.prefix(5).enumerated() {
                let tall = size.height * (Self.sizes[kg] ?? 0.5)
                for side in [-1, 1] as [CGFloat] {
                    let rest = size.width / 2 + side * (size.width * 0.23 + CGFloat(index) * thick * 1.18)
                    let x = rest + side * (1 - grown) * size.width * (0.2 + CGFloat(index) * 0.08)
                    context.fill(block(CGRect(x: x - thick / 2, y: middle - tall / 2, width: thick, height: tall), thick / 2), with: .color(ink))
                }
            }
        }
        .aspectRatio(2, contentMode: .fit)
        .id(plates)
    }
}

/// How far along something is, as a thick line around what stands inside.
struct Ring<Inside: View>: View {
    @Environment(\.ground) private var ground
    let share: Double
    var line: CGFloat = 26
    var track: Color?
    @ViewBuilder let inside: Inside

    var body: some View {
        let (track, mark, line) = (track ?? ground.panel, ground.mark, line)
        ZStack {
            Alive(share: share) { context, size, grown, share, _ in
                let middle = CGPoint(x: size.width / 2, y: size.height / 2)
                let radius = (min(size.width, size.height) - line) / 2
                context.stroke(disc(middle, radius), with: .color(track), lineWidth: line)
                guard share > 0.001 else { return }
                context.stroke(arc(middle, radius, from: -90, by: min(max(360 * share * grown, 0.1), 360)), with: .color(mark), style: StrokeStyle(lineWidth: line, lineCap: .round))
            }
            inside
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// Food on a plate. The edge of the plate shows how much of the day has been eaten.
struct FoodPlate: View {
    @Environment(\.ground) private var ground
    let share: Double

    var body: some View {
        let ground = ground
        Alive(share: share) { context, size, grown, share, _ in
            let r = min(size.width, size.height) / 2
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            context.fill(disc(c, r * grown), with: .color(ground.dark ? ground.panel : .white))
            context.fill(disc(CGPoint(x: c.x - r * 0.32, y: c.y - r * 0.28), r * 0.36 * grown), with: .color(Color(hex: 0xFF6540)))
            context.fill(disc(CGPoint(x: c.x - r * 0.12, y: c.y + r * 0.42), r * 0.2 * grown), with: .color(Color(hex: 0x2FBF71)))
            var half = arc(CGPoint(x: c.x + r * 0.39, y: c.y + r * 0.07), r * 0.37, from: 150, by: 180 * min(grown, 1))
            half.closeSubpath()
            context.fill(half, with: .color(ground.ink))
            guard share > 0.001 else { return }
            context.stroke(arc(c, r * 0.94, from: -90, by: min(360 * share * grown, 360)), with: .color(ground.mark), style: StrokeStyle(lineWidth: r * 0.12, lineCap: .round))
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// The moon stands as high as the night was long.
struct Moon: View {
    @Environment(\.ground) private var ground
    let share: Double

    var body: some View {
        let ground = ground
        Alive(share: share, drifts: 9) { context, size, grown, share, drift in
            let r = size.height * 0.3
            let sea = size.height * 0.72
            let y = sea + r - (r * 2.2 + (sea - r * 2.2) * 0.2) * (0.35 + 0.65 * share) * grown
            context.fill(disc(CGPoint(x: size.width * 0.56, y: y), r), with: .color(ground.pop))
            context.fill(Water.body(size, level: sea, high: size.height * 0.05, drift: drift), with: .color(ground.field))
            context.stroke(Water.crest(size.width, level: sea, high: size.height * 0.05, drift: drift), with: .color(ground.ink), style: StrokeStyle(lineWidth: size.height * 0.055, lineCap: .round))
        }
        .aspectRatio(1.3, contentMode: .fit)
    }
}

/// Two people, and how far each of them is.
struct Together: View {
    @Environment(\.ground) private var ground
    let mine: Double
    let theirs: Double

    var body: some View {
        let other = ground.dark ? ground.pop : Color.white
        ZStack {
            person(mine, side: -1, ground.ink)
            person(theirs, side: 1, other)
        }
        .aspectRatio(1.62, contentMode: .fit)
    }

    private func person(_ share: Double, side: CGFloat, _ color: Color) -> some View {
        Alive(share: share) { context, size, grown, share, _ in
            let r = size.height / 2
            let c = CGPoint(x: size.width / 2 + side * r * 0.62 * grown, y: r)
            context.fill(disc(c, r), with: .color(color.opacity(0.28)))
            context.fill(disc(c, r * (0.3 + 0.7 * share)), with: .color(color.opacity(0.88)))
        }
    }
}

/// A face that smiles as much as the mood of the day, from 1 to 5.
struct Face: View {
    @Environment(\.ground) private var ground
    let mood: Int

    var body: some View {
        let (back, ink) = (ground.pop, ground.dark ? ground.onPop : ground.ink)
        Alive(share: Double(mood - 1) / 4) { context, size, grown, smile, _ in
            let r = min(size.width, size.height) / 2
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            context.fill(disc(c, r * min(grown, 1)), with: .color(back))
            for side in [-1, 1] as [CGFloat] { context.fill(disc(CGPoint(x: c.x + side * r * 0.34, y: c.y - r * 0.2), r * 0.1), with: .color(ink)) }
            let bend = (smile - 0.3) * r * 0.96 * grown
            let mouth = Path {
                $0.move(to: CGPoint(x: c.x - r * 0.42, y: c.y + r * 0.28))
                $0.addQuadCurve(to: CGPoint(x: c.x + r * 0.42, y: c.y + r * 0.28), control: CGPoint(x: c.x, y: c.y + r * 0.28 + bend))
            }
            context.stroke(mouth, with: .color(ink), style: StrokeStyle(lineWidth: r * 0.13, lineCap: .round))
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// A few days next to each other, without numbers. The last one stands out.
struct Bars: View {
    @Environment(\.ground) private var ground
    let values: [Double]

    var body: some View {
        let (mark, pop) = (ground.mark, ground.pop)
        let top = values.max() ?? 0
        Alive { context, size, grown, _, _ in
            guard top > 0 else { return }
            let step = size.width / CGFloat(values.count)
            for (index, value) in values.enumerated() {
                let tall = max(size.height * CGFloat(value / top) * min(grown, 1), step * 0.3)
                context.fill(block(CGRect(x: CGFloat(index) * step + step * 0.13, y: size.height - tall, width: step * 0.74, height: tall), 99), with: .color(index == values.count - 1 ? pop : mark))
            }
        }
        .aspectRatio(1.3, contentMode: .fit)
    }
}

/// A small line that draws itself, without numbers.
struct Spark: View {
    @Environment(\.ground) private var ground
    let values: [Double]
    var color: Color?

    var body: some View {
        let color = color ?? ground.mark
        let low = values.min() ?? 0
        let span = max((values.max() ?? 0) - low, 0.0001)
        if values.count > 1 {
            Alive { context, size, grown, _, _ in
                let inset: CGFloat = 6
                let points = values.enumerated().map { index, value in
                    CGPoint(x: inset + (size.width - 2 * inset) * CGFloat(index) / CGFloat(values.count - 1), y: inset + (size.height - 2 * inset) * CGFloat(1 - (value - low) / span))
                }
                context.stroke(Path.smooth(points).trimmedPath(from: 0, to: min(max(grown, 0), 1)), with: .color(color), style: StrokeStyle(lineWidth: 6, lineCap: .round, lineJoin: .round))
            }
        }
    }
}

extension Path {
    /// Curves that never go beyond the points themselves, so the line shows no value that was not there.
    static func smooth(_ points: [CGPoint]) -> Path {
        Path { path in
            guard let first = points.first else { return }
            path.move(to: first)
            for (a, b) in zip(points, points.dropFirst()) {
                let half = (b.x - a.x) / 2
                path.addCurve(to: b, control1: CGPoint(x: a.x + half, y: a.y), control2: CGPoint(x: b.x - half, y: b.y))
            }
        }
    }
}

// MARK: Water

private enum Water {
    static func crest(_ width: CGFloat, level: CGFloat, high: CGFloat, drift: CGFloat) -> Path {
        Path { path in
            for step in 0...40 {
                let part = CGFloat(step) / 40
                let point = CGPoint(x: width * part, y: level + sin((part * 1.5 + drift) * 2 * .pi) * high)
                if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
            }
        }
    }

    static func body(_ size: CGSize, level: CGFloat, high: CGFloat, drift: CGFloat) -> Path {
        var path = crest(size.width, level: level, high: high, drift: drift)
        path.addLine(to: CGPoint(x: size.width, y: size.height))
        path.addLine(to: CGPoint(x: 0, y: size.height))
        path.closeSubpath()
        return path
    }
}

/// Colour that rises from below like water, up to `share` of the height.
struct Rising: View {
    let share: Double
    let color: Color

    var body: some View {
        Alive(share: share, drifts: 5.2) { context, size, grown, share, drift in
            let level = share * grown
            guard level > 0.001 else { return }
            // Full means full: the crest leaves the top when everything is done.
            context.fill(Water.body(size, level: size.height * (1 - level) - 10 * (2 * level - 1), high: 10, drift: drift), with: .color(color))
        }
    }
}

// MARK: Amounts

struct Tube: Identifiable {
    let name: String
    let amount: String
    var goal: String?
    var share: Double?
    let spoken: String
    var id: String { name }
}

/// One upright glass for each amount. They fill up from below.
struct Tubes: View {
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    let items: [Tube]

    var body: some View {
        let layout = size.isAccessibilitySize ? AnyLayout(VStackLayout(spacing: 10)) : AnyLayout(HStackLayout(spacing: 10))
        layout { ForEach(Array(items.enumerated()), id: \.element.id) { index, tube in glass(tube, index) } }
    }

    private func glass(_ tube: Tube, _ index: Int) -> some View {
        let ink = ground.dark ? ground.onPop : Color(hex: 0x210600)
        let share = tube.share ?? 0
        let pop = ground.pop
        return VStack(alignment: .leading, spacing: 0) {
            Text(tube.name).look(.label).lineLimit(1).minimumScaleFactor(0.6).foregroundStyle(share > 0.86 ? ink : ground.ink)
            Spacer(minLength: 16)
            Text(tube.amount).look(.title).lineLimit(1).minimumScaleFactor(0.6).foregroundStyle(share > 0.34 ? ink : ground.ink)
            if let goal = tube.goal { Text(goal).look(.note).lineLimit(1).minimumScaleFactor(0.6).foregroundStyle(share > 0.16 ? ink.opacity(0.76) : ground.quiet) }
        }
        .padding(.horizontal, 14).padding(.vertical, 16)
        .frame(maxWidth: .infinity, minHeight: size.isAccessibilitySize ? 140 : 180, alignment: .leading)
        .background {
            Alive(share: share, order: index) { context, size, grown, share, _ in
                let high = size.height * min(max(share * grown, 0), 1)
                guard high > 1 else { return }
                context.fill(Path(roundedRect: CGRect(x: 0, y: size.height - high, width: size.width, height: high + 30), cornerRadius: 26), with: .color(pop))
            }
        }
        .background(ground.panel)
        .clipShape(RoundedRectangle(cornerRadius: 30, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tube.spoken)
    }
}

/// How far along something is. Beyond the goal the bar simply stays full; the text says by how much.
struct Meter: View {
    @Environment(\.ground) private var ground
    let value: Double
    let goal: Double
    let label: String
    var color: Color?

    var body: some View {
        let share = goal > 0 ? min(max(value / goal, 0), 1) : 0
        let color = color ?? ground.mark
        Alive(share: share) { context, size, grown, share, _ in
            let long = size.width * min(max(share * grown, 0), 1)
            guard long > 0.5 else { return }
            context.fill(Path(roundedRect: CGRect(x: min(0, long - size.height), y: 0, width: max(long, size.height), height: size.height), cornerRadius: size.height / 2), with: .color(color))
        }
        .frame(height: 16)
        .background(ground.panel)
        .clipShape(Capsule())
        .accessibilityElement()
        .accessibilityLabel(label)
        .accessibilityValue(share.formatted(.percent.precision(.fractionLength(0))))
        .accessibilityHidden(label.isEmpty)
    }
}

/// The week as a rhythm: one bar a day, as tall as the time spent moving. Today stands out.
struct WeekRhythm: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let days: [DayValue]
    let today: Day
    var height: CGFloat = 124

    var body: some View {
        let t = app.t
        let letters = t.weekdayLetters()
        let top = max(days.map(\.value).max() ?? 0, 45)
        HStack(alignment: .bottom, spacing: 8) {
            ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                let now = day.day == today
                let share = day.value > 0 ? 0.24 + 0.76 * day.value / top : 0.2
                let color = now ? ground.pop : day.value > 0 ? ground.mark : ground.panel
                VStack(spacing: 8) {
                    Alive(share: share, order: index) { context, size, grown, share, _ in
                        let tall = max(size.height * share * min(grown, 1.08), 6)
                        context.fill(block(CGRect(x: 0, y: size.height - tall, width: size.width, height: tall), 99), with: .color(color))
                    }
                    .frame(height: height)
                    Text(letters[index]).look(.label).foregroundStyle(now ? ground.ink : ground.quiet)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .frame(maxWidth: 460)
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(days.filter { $0.value > 0 }.map { "\(t.weekday(day: $0.day)) \(t.duration(minutes: Int32($0.value)))" }.joined(separator: ", ").nonEmpty ?? t[.nothingLoggedYet])
    }
}
