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

/// A chart of one series. Touching or dragging picks a point, whose value is shown above the plot.
/// A screen reader hears the picked point and steps through the others by swiping up and down.
struct SeriesChart: View {
    let title: String
    let points: [Point]
    let color: Color
    let format: (Double) -> String
    var bars = false
    var fromZero: Bool?
    var reference: Reference?

    @Environment(\.dynamicTypeSize) private var size
    @State private var picked: Double?
    @State private var touched: Double?

    private var known: [Point] { points.filter { $0.value != nil } }
    private var shown: Point? { known.first { $0.x == picked } ?? known.last }

    var body: some View {
        if let shown, let value = shown.value {
            VStack(alignment: .leading, spacing: 12) {
                HStack(alignment: .firstTextBaseline, spacing: 10) {
                    Text(format(value)).font(.figureMedium)
                    Quiet(shown.label)
                }
                if let reference {
                    HStack(spacing: 8) {
                        Path { $0.addLines([CGPoint(x: 0, y: 1), CGPoint(x: 22, y: 1)]) }.stroke(Palette.quiet, style: StrokeStyle(lineWidth: 1.5, dash: [6, 4])).frame(width: 22, height: 2)
                        Quiet(reference.label)
                    }
                }
                plot(shown)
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

    private func plot(_ shown: Point) -> some View {
        let values = known.compactMap(\.value) + [reference?.value].compactMap { $0 }
        let low = (fromZero ?? bars) ? 0 : values.min() ?? 0
        let ticks = Ticks.between(low, values.max() ?? 1)
        let first = points.first?.x ?? 0
        let last = points.last?.x ?? 1
        let edge = bars ? 0.5 : max((last - first) * 0.015, 0.01)
        return Chart {
            ForEach(known) { point in
                if bars {
                    // Not a BarMark: on an axis of numbers it has no step to take its width from, and draws nothing.
                    RectangleMark(xStart: .value("", point.x - 0.36), xEnd: .value("", point.x + 0.36), yStart: .value("", 0), yEnd: .value("", point.value ?? 0))
                        .foregroundStyle(point == shown ? color : color.opacity(0.45))
                        .cornerRadius(4)
                } else {
                    LineMark(x: .value("", point.x), y: .value("", point.value ?? 0))
                        .foregroundStyle(color)
                        .lineStyle(StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
                }
            }
            if !bars {
                RuleMark(x: .value("", shown.x)).foregroundStyle(Palette.rule).lineStyle(StrokeStyle(lineWidth: 1))
                PointMark(x: .value("", shown.x), y: .value("", shown.value ?? 0)).symbolSize(150).foregroundStyle(Palette.paper)
                PointMark(x: .value("", shown.x), y: .value("", shown.value ?? 0)).symbolSize(70).foregroundStyle(color)
            }
            if let reference {
                RuleMark(y: .value("", reference.value))
                    .foregroundStyle(Palette.quiet)
                    .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
            }
        }
        .chartXScale(domain: (first - edge)...(last + edge))
        .chartYScale(domain: ticks[0]...ticks[ticks.count - 1])
        .chartYAxis {
            AxisMarks(position: .trailing, values: ticks) { mark in
                AxisGridLine().foregroundStyle(Palette.rule)
                AxisValueLabel {
                    if let value = mark.as(Double.self) {
                        Text(format(value).split(separator: " ").first.map(String.init) ?? "").font(.caption2).foregroundStyle(Palette.quiet)
                    }
                }
            }
        }
        .chartXAxis {
            AxisMarks(values: named) { mark in
                AxisValueLabel(anchor: mark.index == 0 && !bars ? .topLeading : mark.index == named.count - 1 && !bars ? .topTrailing : .top) {
                    if let x = mark.as(Double.self), let point = points.first(where: { $0.x == x }) {
                        Text(point.label).font(.caption2).foregroundStyle(Palette.quiet).lineLimit(1).fixedSize()
                    }
                }
            }
        }
        .chartXSelection(value: $touched)
        .onChange(of: touched) { _, x in
            guard let x, let near = known.min(by: { abs($0.x - x) < abs($1.x - x) }), near.x != picked else { return }
            picked = near.x
            UISelectionFeedbackGenerator().selectionChanged()
        }
        .frame(height: 190)
    }

    /// Names only where they fit: the ends and a few between.
    private var named: [Double] {
        let room = size >= .xxxLarge ? 2 : 4
        guard points.count > room else { return points.map(\.x) }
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

/// The week as a rhythm: one stroke a day, as tall as the time spent moving.
struct WeekRhythm: View {
    @Environment(AppModel.self) private var app
    let days: [DayValue]
    let today: Day
    var onHero = false

    var body: some View {
        let t = app.t
        let letters = t.weekdayLetters()
        let top = max(days.map(\.value).max() ?? 0, 45)
        HStack(alignment: .bottom, spacing: 0) {
            ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                let moved = day.value > 0
                let isToday = day.day == today
                VStack(spacing: 6) {
                    RoundedRectangle(cornerRadius: 3)
                        .fill(moved ? Palette.train : onHero ? Palette.onHero.opacity(0.3) : Palette.rule)
                        .frame(width: 12, height: moved ? 10 + 46 * day.value / top : 4)
                        .frame(height: 56, alignment: .bottom)
                    Text(letters[index])
                        .font(.caption.weight(isToday ? .bold : .regular))
                        .foregroundStyle(isToday ? Palette.paper : onHero ? Palette.onHero : Palette.quiet)
                        .padding(.horizontal, 6).padding(.vertical, 1)
                        .background(isToday ? Palette.ink : .clear, in: RoundedRectangle(cornerRadius: 6))
                }
                .frame(maxWidth: .infinity)
            }
        }
        .frame(maxWidth: 420)
        .accessibilityElement()
        .accessibilityLabel(days.filter { $0.value > 0 }.map { "\(t.weekday(day: $0.day)) \(t.duration(minutes: Int32($0.value)))" }.joined(separator: ", ").nonEmpty ?? t[.nothingLoggedYet])
    }
}

/// A bar over the recommended range, which is drawn as a band behind it.
struct RangeBar: View {
    let label: String
    let value: Double
    let range: ClosedRange<Double>
    let amount: String
    let verdict: String

    var body: some View {
        let end = max(range.upperBound * 1.5, value)
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(label)
                Spacer()
                Text(amount).monospacedDigit()
            }
            GeometryReader { room in
                let scale = room.size.width / end
                RoundedRectangle(cornerRadius: 4).fill(Palette.rule)
                    .frame(width: (range.upperBound - range.lowerBound) * scale, height: 18).offset(x: range.lowerBound * scale)
                RoundedRectangle(cornerRadius: 4).fill(Palette.train).frame(width: value * scale, height: 8).offset(y: 5)
            }
            .frame(height: 18)
            Quiet(verdict)
        }
        .padding(.vertical, 12)
        .accessibilityElement(children: .combine)
    }
}
