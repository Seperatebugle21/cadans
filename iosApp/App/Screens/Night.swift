import CadansCore
import Charts
import SwiftUI

/// Everything about one night: the phases, the heart, and what else a watch measured, next to what is usual for this person.
struct NightScreen: View {
    private struct Shown {
        let report: NightReport?
        let note: CoachNote?
    }

    @Environment(AppModel.self) private var app
    let day: Day
    @State private var data: Shown?

    var body: some View {
        let t = app.t
        Page(title: t.nightOf(day: day)) {
            if let data {
                if let report = data.report { night(report, data.note) } else { Quiet(t[.sleepEmpty]) }
            }
        }
        .toolbar {
            if let night = data?.report?.night, night.source == .manual {
                ToolbarItem(placement: .topBarTrailing) { TrashButton(t.duration(minutes: night.asleepMinutes)) { app.core.health.deleteNight(night: night) } }
            }
        }
        .reads($data) { core in
            let report = try core.health.nightReport(day: day)
            return try Shown(report: report, note: report.flatMap { try core.talk.night(report: $0) })
        }
    }

    @ViewBuilder
    private func night(_ report: NightReport, _ note: CoachNote?) -> some View {
        let t = app.t
        NightHead(report: report)
        if let note { CoachSays(note: note).padding(.vertical, 12) }
        if report.spans.isEmpty { if report.parts.isEmpty { Quiet(t[.nightNoPhases]).padding(.top, 16) } } else {
            Block(title: t[.nightPhases]) { PhaseChart(report: report) }
        }
        if !report.parts.isEmpty {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(report.parts, id: \.phase) { part in
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(t.name(value: part.phase))
                            Spacer(minLength: 12)
                            Text(t.duration(minutes: part.minutes)).monospacedDigit()
                        }
                        .look(.name)
                        Meter(value: part.share, goal: 1, label: "")
                        Quiet(t.about(part: part))
                    }
                    .padding(.vertical, 10)
                    .accessibilityElement(children: .combine)
                }
                Quiet(t[.stagesNote])
            }
        }
        VStack(spacing: 0) {
            Rows(Array(t.figures(report: report).enumerated()), id: \.offset) { _, fact in Line(label: (fact.first as String?) ?? "", value: (fact.second as String?) ?? "") }
        }
        .padding(.top, 12)
        heart(report)
        vitals(report)
    }

    @ViewBuilder
    private func heart(_ report: NightReport) -> some View {
        let t = app.t
        if report.heart.filter({ $0.beats != nil }).count > 2 {
            Block(title: t[.nightHeart]) {
                SeriesChart(
                    title: t[.nightHeart], points: report.heart.map { Point(x: Double($0.atMs) / 60_000, label: t.time(epochMs: $0.atMs), value: $0.beats?.doubleValue) },
                    format: { t.vital(vital: .heartaverage, value: $0) }, fromZero: false
                )
            }
        }
    }

    private func vitals(_ report: NightReport) -> some View {
        let t = app.t
        return Block(title: t[.nightVitals]) {
            Rows(report.vitals, id: \.vital) { sign in Line(label: t.name(value: sign.vital), value: t.vital(vital: sign.vital, value: sign.value), note: t.about(sign: sign, report: report)) }
            if report.vitals.isEmpty { Quiet(t[.nightNoVitals]) } else {
                Quiet(t[report.vitals.contains { $0.state != nil } ? .vitalsNote : .vitalsLearning]).padding(.top, 6)
            }
            if HealthReader.available { ReadMore(label: .nightRead, empty: report.vitals.isEmpty) }
        }
    }
}

/// How long and from when to when, which is also the top of the page about sleep.
struct NightHead: View {
    @Environment(AppModel.self) private var app
    let report: NightReport

    var body: some View {
        let t = app.t
        let night = report.night
        let goal = t.with(key: .goalValue, first: t.duration(minutes: report.goalMinutes))
        VStack(alignment: .leading, spacing: 4) {
            Headline(t.duration(minutes: night.asleepMinutes))
            Quiet("\(t.time(epochMs: night.startMs)) – \(t.time(epochMs: night.endMs)) · \(t.name(value: night.source))")
            Meter(value: Double(night.asleepMinutes), goal: Double(report.goalMinutes), label: goal).padding(.top, 10)
            Quiet(goal)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 8)
    }
}

/// Asks for what was not asked before, and reads the last month again.
struct ReadMore: View {
    @Environment(AppModel.self) private var app
    let label: T
    /// Whether the button also stands there when everything was asked already.
    let empty: Bool
    var onRead: () async -> Void = {}
    @State private var asks = false
    @State private var busy = false
    @State private var message: String?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            if empty || asks {
                Button(t[busy ? .loading : label]) { Task { await read() } }.soft().disabled(busy).padding(.top, 10)
            }
            if let message { Text(message).look(.name) }
        }
        .task { asks = await HealthReader().hasMoreToAsk() }
    }

    private func read() async {
        let t = app.t
        busy = true
        defer { busy = false }
        do {
            try await HealthReader().ask()
            app.healthConnected = true
            let count = try await app.readHealth(all: false)
            message = count == 0 ? t[.healthNothingNew] : nil
            await onRead()
            asks = await HealthReader().hasMoreToAsk()
        } catch { message = t[.healthFailed] }
    }
}

/// Which phase somebody looks at. Only the parts that show it look at this, so that a moving finger does not draw the whole night anew.
@MainActor
@Observable
private final class PickedPhase {
    var index = 0
    /// Where the finger is, in minutes since the start of the night.
    var finger: Double?
}

/// The phases of a night from left to right, awake at the top and deep sleep at the bottom. Touching or dragging picks one.
/// A screen reader hears the picked phase and steps through the others by swiping up and down.
struct PhaseChart: View {
    @Environment(AppModel.self) private var app
    let report: NightReport
    @State private var picked = PickedPhase()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PhaseName(report: report, picked: picked)
            PhasePlot(report: report, picked: picked).padding(.top, 14)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(([app.t[.nightPhases]] + report.parts.map { "\(app.t.name(value: $0.phase)): \(app.t.duration(minutes: $0.minutes))" }).joined(separator: ". "))
        .modifier(PhaseSteps(report: report, picked: picked))
        .onChange(of: report.night, initial: true) {
            // It starts with the longest piece of deep sleep, or else with the longest one of all.
            let spans = report.spans
            let deep = spans.indices.filter { spans[$0].phase == .deep }
            picked.index = (deep.isEmpty ? Array(spans.indices) : deep).max { spans[$0].minutes < spans[$1].minutes } ?? 0
            picked.finger = nil
        }
    }
}

private struct PhaseSteps: ViewModifier {
    @Environment(AppModel.self) private var app
    let report: NightReport
    let picked: PickedPhase

    func body(content: Content) -> some View {
        let span = report.spans[min(picked.index, report.spans.count - 1)]
        content
            .accessibilityValue("\(app.t.name(value: span.phase)), \(app.t.at(span: span, report: report))")
            .accessibilityAdjustableAction { direction in
                let next = picked.index + (direction == .increment ? 1 : -1)
                if report.spans.indices.contains(next) { picked.index = next }
            }
    }
}

private struct PhaseName: View {
    @Environment(AppModel.self) private var app
    let report: NightReport
    let picked: PickedPhase

    var body: some View {
        let span = report.spans[min(picked.index, report.spans.count - 1)]
        // As high as two lines at any time. Otherwise the drawing below jumps when a text gets longer.
        VStack(alignment: .leading, spacing: 0) {
            Headline(app.t.name(value: span.phase), .subhead)
            Quiet(app.t.at(span: span, report: report))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .transaction { $0.animation = nil }
    }
}

/// The night itself, which stays as it is while a finger moves over it.
private struct PhasePlot: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let report: NightReport
    let picked: PickedPhase
    @State private var grown = 0.0

    private var spans: [PhaseSpan] { report.spans }

    /// Minutes since the start of the night.
    private func at(_ ms: Int64) -> Double { Double(ms - report.night.startMs) / 60_000 }
    private func row(_ phase: Phase) -> Double { Double(3 - phase.ordinal) + 0.5 }

    /// The deeper, the stronger.
    private func strength(_ phase: Phase) -> Double { 0.55 + Double(phase.ordinal) * 0.15 }

    var body: some View {
        let t = app.t
        let end = max(at(report.night.endMs), 1)
        Chart {
            ForEach(Array(zip(spans, spans.dropFirst()).enumerated()), id: \.offset) { _, pair in
                // Only between phases that follow each other. Over a gap nobody knows what happened.
                if pair.0.endMs == pair.1.startMs {
                    RuleMark(x: .value("", at(pair.0.endMs)), yStart: .value("", row(pair.0.phase)), yEnd: .value("", row(pair.1.phase))).foregroundStyle(ground.outline).lineStyle(StrokeStyle(lineWidth: 1.5))
                }
            }
            ForEach(Array(spans.enumerated()), id: \.offset) { _, one in
                // First the colour of the page, so that no line shows through the softer ones.
                block(one, end).foregroundStyle(ground.field)
                block(one, end).foregroundStyle(ground.mark.opacity(strength(one.phase)))
            }
        }
        .chartXScale(domain: 0...end)
        .chartYScale(domain: 0...4)
        .chartPlotStyle { plot in plot.mask(alignment: .leading) { GeometryReader { room in Rectangle().frame(width: room.size.width * max(0, grown)) } } }
        .chartYAxis {
            AxisMarks(position: .leading, values: Phase.entries.map(row)) { mark in
                AxisGridLine().foregroundStyle(ground.rule)
                AxisValueLabel {
                    if let y = mark.as(Double.self), let phase = Phase.entries.first(where: { row($0) == y }) { Text(t.name(value: phase)).look(.tiny).foregroundStyle(ground.quiet) }
                }
            }
        }
        .chartXAxis {
            AxisMarks(values: hours) { mark in
                AxisGridLine().foregroundStyle(ground.rule)
                AxisValueLabel(anchor: .top) {
                    if let x = mark.as(Double.self) { Text(t.time(epochMs: report.night.startMs + Int64((x * 60_000).rounded()))).look(.tiny).foregroundStyle(ground.quiet).fixedSize() }
                }
            }
        }
        .chartBackground { chart in
            GeometryReader { room in
                if let plot = chart.plotFrame { PhaseColumn(spans: spans, start: report.night.startMs, end: end, picked: picked).placed(in: room[plot]).opacity(grown) }
            }
        }
        .chartOverlay { chart in
            GeometryReader { room in
                if let plot = chart.plotFrame { PhaseMark(spans: spans, start: report.night.startMs, end: end, picked: picked).placed(in: room[plot]).opacity(grown) }
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .frame(height: 220)
        .onAppear {
            guard grown == 0 else { return }
            if still { grown = 1 } else { withAnimation(.grow.delay(0.15)) { grown = 1 } }
        }
    }

    private func block(_ one: PhaseSpan, _ end: Double) -> some ChartContent {
        RectangleMark(xStart: .value("", at(one.startMs)), xEnd: .value("", max(at(one.endMs), at(one.startMs) + end / 160)), yStart: .value("", row(one.phase) - 0.3), yEnd: .value("", row(one.phase) + 0.3))
            .cornerRadius(5)
    }

    /// Whole hours on the clock, every second one of them, or every third in a long night.
    private var hours: [Double] {
        let first = Double((60 - app.core.store.now.minuteOfDay(epochMs: report.night.startMs) % 60) % 60)
        let end = at(report.night.endMs)
        let every = end > 600 ? 180.0 : 120.0
        return stride(from: first < 25 ? first + 60 : first, through: end - 20, by: every).map { $0 }
    }
}

private extension View {
    /// Lies exactly over the plot, without the names around it.
    func placed(in plot: CGRect) -> some View { frame(width: plot.width, height: plot.height).position(x: plot.midX, y: plot.midY) }
}

/// The time of the picked phase, behind the drawing.
private struct PhaseColumn: View {
    @Environment(\.ground) private var ground
    let spans: [PhaseSpan]
    let start: Int64
    let end: Double
    let picked: PickedPhase

    var body: some View {
        let span = spans[min(picked.index, spans.count - 1)]
        GeometryReader { room in
            let each: Double = room.size.width / end
            ground.panel
                .frame(width: max(Double(span.endMs - span.startMs) / 60_000 * each, 2), height: room.size.height)
                .offset(x: Double(span.startMs - start) / 60_000 * each)
        }
    }
}

/// The picked phase in its own colour, a line where the finger is, and the finger itself.
private struct PhaseMark: View {
    @Environment(\.ground) private var ground
    let spans: [PhaseSpan]
    let start: Int64
    let end: Double
    let picked: PickedPhase

    var body: some View {
        let span = spans[min(picked.index, spans.count - 1)]
        GeometryReader { room in
            let each: Double = room.size.width / end
            let row = room.size.height / 4
            RoundedRectangle(cornerRadius: 5).fill(ground.pop)
                .frame(width: max(Double(span.endMs - span.startMs) / 60_000, end / 160) * each, height: row * 0.6)
                .offset(x: Double(span.startMs - start) / 60_000 * each, y: (Double(span.phase.ordinal) + 0.2) * row)
            if let finger = picked.finger { Capsule().fill(ground.ink).frame(width: 2, height: room.size.height).offset(x: finger * each - 1) }
            SideDrag { x in pick(x.map { min(max(Double($0) / each, 0), end) }) }
        }
    }

    private func pick(_ minute: Double?) {
        picked.finger = minute
        guard let minute else { return }
        let ms = start + Int64(minute * 60_000)
        // The line and the name always belong to the same moment. Between two phases it stays with the nearest one.
        guard let near = spans.indices.min(by: { distance(spans[$0], ms) < distance(spans[$1], ms) }), near != picked.index else { return }
        picked.index = near
        Feel.tick()
    }

    private func distance(_ span: PhaseSpan, _ ms: Int64) -> Int64 { max(span.startMs - ms, ms - span.endMs + 1, 0) }
}
