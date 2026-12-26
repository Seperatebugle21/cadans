import CadansCore
import Charts
import SwiftUI

/// One point of a chart. `x` places it, `label` names it. Without a value it is a gap, not a zero.
struct Point: Identifiable, Equatable {
    let x: Double
    let label: String
    let value: Double?
    var id: Double { x }
}

struct Reference: Equatable {
    let value: Double
    let label: String
}

/// A chart of one series that draws itself. Touching or dragging picks a point, whose value is shown above the plot.
/// A screen reader hears the picked point and steps through the others by swiping up and down.
struct SeriesChart: View {
    let title: String
    let points: [Point]
    let format: (Double) -> String
    var bars = false
    var fromZero: Bool?
    var reference: Reference?

    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var picked: Double?
    @State private var touched = false
    @State private var grown = 0.0
    @State private var width: CGFloat = 320

    private var known: [Point] { points.filter { $0.value != nil } }
    private var shown: Point? { known.first { $0.x == picked } ?? known.last }

    var body: some View {
        if let shown, let value = shown.value {
            VStack(alignment: .leading, spacing: 0) {
                Rolling(format(value))
                Quiet(shown.label)
                if let reference {
                    HStack(spacing: 8) {
                        Path { $0.addLines([CGPoint(x: 0, y: 1), CGPoint(x: 22, y: 1)]) }.stroke(ground.quiet, style: StrokeStyle(lineWidth: 1.5, dash: [6, 4])).frame(width: 22, height: 2)
                        Quiet(reference.label)
                    }
                }
                plot(shown).padding(.top, 16)
            }
            .onAppear {
                guard grown == 0 else { return }
                if still { grown = 1 } else { withAnimation(.grow.delay(0.15)) { grown = 1 } }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel([title, reference.map { "\($0.label): \(format($0.value))" }].compactMap { $0 }.joined(separator: ". "))
            .accessibilityValue("\(shown.label): \(format(value))")
            .accessibilityAdjustableAction { direction in step(direction == .increment ? 1 : -1, from: shown) }
        }
    }

    private func step(_ by: Int, from shown: Point) {
        guard let at = known.firstIndex(of: shown), known.indices.contains(at + by) else { return }
        picked = known[at + by].x
    }

    /// The point that is nearest to the finger.
    private func pick(_ x: Double?) {
        guard let x, let near = known.min(by: { abs($0.x - x) < abs($1.x - x) }), near.x != picked else { return }
        picked = near.x
        Feel.tick()
    }

    private func plot(_ shown: Point) -> some View {
        let values = known.compactMap(\.value) + [reference?.value].compactMap { $0 }
        let low = (fromZero ?? bars) ? 0 : values.min() ?? 0
        let ticks = Ticks.between(low, values.max() ?? 1)
        let first = points.first?.x ?? 0
        let last = points.last?.x ?? 1
        let edge = bars ? 0.5 : max((last - first) * 0.03, 0.01)
        let from = first - edge
        let to = last + edge
        // Never wider than a finger, also when there are only two of them.
        let half = min(0.37, 17 * (to - from) / Double(max(width, 1)))
        return Chart {
            if !bars { RuleMark(x: .value("", shown.x)).foregroundStyle(ground.rule).lineStyle(StrokeStyle(lineWidth: 2)) }
            ForEach(known) { point in
                if bars {
                    // Not a BarMark: on an axis of numbers it has no step to take its width from, and draws nothing.
                    RectangleMark(xStart: .value("", point.x - half), xEnd: .value("", point.x + half), yStart: .value("", 0), yEnd: .value("", (point.value ?? 0) * grown))
                        .foregroundStyle(point == shown ? ground.pop : ground.mark)
                        .cornerRadius(9)
                } else {
                    LineMark(x: .value("", point.x), y: .value("", point.value ?? 0))
                        .interpolationMethod(.monotone)
                        .foregroundStyle(ground.mark)
                        .lineStyle(StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round))
                }
            }
            if !bars {
                PointMark(x: .value("", shown.x), y: .value("", shown.value ?? 0)).symbolSize(380).foregroundStyle(ground.mark)
                PointMark(x: .value("", shown.x), y: .value("", shown.value ?? 0)).symbolSize(110).foregroundStyle(ground.pop)
            }
            if let reference {
                RuleMark(y: .value("", reference.value))
                    .foregroundStyle(ground.quiet)
                    .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
            }
        }
        .chartXScale(domain: from...to)
        .chartYScale(domain: ticks[0]...ticks[ticks.count - 1])
        .chartPlotStyle { plot in
            // Uncovers the line from left to right. Reaches a little past the plot, or the dot at the end is cut in half.
            plot.mask(alignment: .leading) {
                GeometryReader { room in
                    Rectangle().frame(width: (room.size.width + 28) * (bars ? 1 : max(0, grown)), height: room.size.height + 28).offset(x: -14, y: -14)
                }
            }
                .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
        }
        .chartYAxis {
            AxisMarks(position: .trailing, values: ticks) { mark in
                AxisGridLine().foregroundStyle(ground.rule)
                AxisValueLabel {
                    if let value = mark.as(Double.self) {
                        Text(format(value).split(separator: " ").first.map(String.init) ?? "").look(.tiny).foregroundStyle(ground.quiet)
                    }
                }
            }
        }
        .chartXAxis {
            AxisMarks(values: named) { mark in
                AxisValueLabel(anchor: mark.index == 0 && !bars ? .topLeading : mark.index == named.count - 1 && !bars ? .topTrailing : .top) {
                    if let x = mark.as(Double.self), let point = points.first(where: { $0.x == x }) {
                        Text(point.label).look(.tiny).foregroundStyle(ground.quiet).lineLimit(1).fixedSize()
                    }
                }
            }
        }
        // Not chartXSelection: when somebody scrolls the page with a finger on the chart, that can stay behind and keep the next taps for itself.
        .chartOverlay { chart in
            GeometryReader { room in
                SideDrag { x in
                    touched = x != nil
                    if let x, let plot = chart.plotFrame { pick(chart.value(atX: x - room[plot].minX, as: Double.self)) }
                }
            }
        }
        // Under a finger it follows at once. A spring that starts again at every point seems to jump back.
        .animation(still || touched ? nil : .settle, value: picked)
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .frame(height: 220)
    }

    /// Names only where they fit: the ends and a few between.
    private var named: [Double] {
        let room = size >= .xxxLarge ? 2 : 4
        guard points.count > (bars ? 8 : room) else { return points.map(\.x) }
        let every = Double(points.count - 1) / Double(room - 1)
        return (0..<room).map { points[Int((Double($0) * every).rounded())].x }
    }
}

enum Ticks {
    /// Round steps that cover the data: 0, 50, 100 instead of 0, 37, 74.
    static func between(_ low: Double, _ high: Double, count: Double = 3) -> [Double] {
        guard high > low else { return [low, low + 1] }
        let raw = (high - low) / count
        let power = pow(10, floor(log10(raw)))
        let step = ([1, 2, 2.5, 5, 10].first { $0 * power >= raw } ?? 10) * power
        var ticks = [floor(low / step) * step]
        while let last = ticks.last, last < high { ticks.append(last + step) }
        return ticks
    }
}

/// A bar over the recommended range, which is drawn as a band behind it.
struct RangeBar: View {
    @Environment(\.ground) private var ground
    let label: String
    let value: Double
    let range: ClosedRange<Double>
    let amount: String
    let verdict: String

    var body: some View {
        let end = max(range.upperBound * 1.5, value, 1)
        let (band, mark, range) = (ground.panel, ground.mark, range)
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(label)
                Spacer()
                Text(amount).monospacedDigit()
            }
            .look(.name)
            Alive(share: value / end) { context, size, grown, share, _ in
                let from = size.width * CGFloat(range.lowerBound / end)
                context.fill(Path(roundedRect: CGRect(x: from, y: 0, width: size.width * CGFloat(range.upperBound / end) - from, height: size.height), cornerRadius: 12), with: .color(band))
                guard share > 0 else { return }
                context.fill(Path(roundedRect: CGRect(x: 0, y: 7, width: max(size.width * share * grown, size.height - 14), height: size.height - 14), cornerRadius: (size.height - 14) / 2), with: .color(mark))
            }
            .frame(height: 28)
            Quiet(verdict)
        }
        .padding(.vertical, 14)
        .accessibilityElement(children: .combine)
    }
}

/// Tells where a finger is, from the left, and nil when it is gone. Sideways belongs to the drawing, up and down to the page.
/// UIKit's own gestures, because those of SwiftUI either hold the page or lose the finger halfway.
struct SideDrag: UIViewRepresentable {
    let onMove: (CGFloat?) -> Void

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.backgroundColor = .clear
        let drag = UIPanGestureRecognizer(target: context.coordinator, action: #selector(Hand.drag))
        drag.maximumNumberOfTouches = 1
        drag.delegate = context.coordinator
        view.addGestureRecognizer(drag)
        view.addGestureRecognizer(UITapGestureRecognizer(target: context.coordinator, action: #selector(Hand.tap)))
        return view
    }

    func updateUIView(_ view: UIView, context: Context) { context.coordinator.onMove = onMove }

    func makeCoordinator() -> Hand { Hand(onMove) }

    @MainActor
    final class Hand: NSObject, UIGestureRecognizerDelegate {
        var onMove: (CGFloat?) -> Void

        init(_ onMove: @escaping (CGFloat?) -> Void) { self.onMove = onMove }

        @objc func drag(_ gesture: UIPanGestureRecognizer) {
            switch gesture.state {
            case .began, .changed: onMove(gesture.location(in: gesture.view).x)
            default: onMove(nil)
            }
        }

        @objc func tap(_ gesture: UITapGestureRecognizer) {
            onMove(gesture.location(in: gesture.view).x)
            onMove(nil)
        }

        func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            guard let drag = gesture as? UIPanGestureRecognizer else { return true }
            let speed = drag.velocity(in: drag.view)
            return abs(speed.x) > abs(speed.y)
        }

        /// The page and the swipe back to the last screen wait until it is clear that the finger does not go along the drawing.
        func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool { other is UIPanGestureRecognizer }
    }
}
