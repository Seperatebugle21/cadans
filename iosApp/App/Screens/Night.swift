import CadansCore
import Charts
import SwiftUI

/// Everything about one night: the phases, the heart, and what else a watch measured, next to what is usual for this person.
struct NightScreen: View {
    private struct Shown { let report: NightReport? }

    @Environment(AppModel.self) private var app
    let day: Day
    @State private var data: Shown?

    var body: some View {
        let t = app.t
        Page(title: t.nightOf(day: day)) {
            if let data {
                if let report = data.report { night(report) } else { Quiet(t[.sleepEmpty]) }
            }
        }
        .toolbar {
            if let night = data?.report?.night, night.source == .manual {
                ToolbarItem(placement: .topBarTrailing) { TrashButton(t.duration(minutes: night.asleepMinutes)) { app.core.health.deleteNight(night: night) } }
            }
        }
        .reads($data) { Shown(report: $0.health.nightReport(day: day)) }
    }

    @ViewBuilder
    private func night(_ report: NightReport) -> some View {
        let t = app.t
        NightHead(report: report)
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
            if HealthReader.available { ReadVitals(empty: report.vitals.isEmpty) }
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
private struct ReadVitals: View {
    @Environment(AppModel.self) private var app
    let empty: Bool
    @State private var asks = false
    @State private var busy = false
    @State private var message: String?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            if empty || asks {
                Button(t[busy ? .loading : .nightRead]) { Task { await read() } }.soft().disabled(busy).padding(.top, 10)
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
            asks = await HealthReader().hasMoreToAsk()
        } catch { message = t[.healthFailed] }
    }
}

/// The phases of a night from left to right, awake at the top and deep sleep at the bottom. Touching or dragging picks one.
/// A screen reader hears the picked phase and steps through the others by swiping up and down.
struct PhaseChart: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let report: NightReport
    @State private var picked: Int?
    @State private var touched: Double?
    @State private var grown = 0.0

    private var spans: [PhaseSpan] { report.spans }

    /// Without a choice it shows the longest piece of deep sleep, or else the longest one of all.
    private var shown: Int {
        if let picked, spans.indices.contains(picked) { return picked }
        let deep = spans.indices.filter { spans[$0].phase == .deep }
        return (deep.isEmpty ? Array(spans.indices) : deep).max { spans[$0].minutes < spans[$1].minutes } ?? 0
    }

    /// Minutes since the start of the night.
    private func at(_ ms: Int64) -> Double { Double(ms - report.night.startMs) / 60_000 }
    private func row(_ phase: Phase) -> Double { Double(3 - phase.ordinal) + 0.5 }

    /// The deeper, the stronger.
    private func strength(_ phase: Phase) -> Double { 0.55 + Double(phase.ordinal) * 0.15 }

    var body: some View {
        let t = app.t
        let span = spans[shown]
        VStack(alignment: .leading, spacing: 0) {
            Headline(t.name(value: span.phase), .subhead)
            Quiet(t.at(span: span, report: report))
            chart(span).padding(.top, 14)
        }
        .onAppear {
            guard grown == 0 else { return }
            if still { grown = 1 } else { withAnimation(.grow.delay(0.15)) { grown = 1 } }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(([t[.nightPhases]] + report.parts.map { "\(t.name(value: $0.phase)): \(t.duration(minutes: $0.minutes))" }).joined(separator: ". "))
        .accessibilityValue("\(t.name(value: span.phase)), \(t.at(span: span, report: report))")
        .accessibilityAdjustableAction { direction in
            let next = shown + (direction == .increment ? 1 : -1)
            if spans.indices.contains(next) { picked = next }
        }
    }

    private func chart(_ span: PhaseSpan) -> some View {
        let t = app.t
        let end = at(report.night.endMs)
        return Chart {
            RectangleMark(xStart: .value("", at(span.startMs)), xEnd: .value("", at(span.endMs)), yStart: .value("", 0), yEnd: .value("", 4)).foregroundStyle(ground.panel)
            ForEach(Array(zip(spans, spans.dropFirst()).enumerated()), id: \.offset) { _, pair in
                // Only between phases that follow each other. Over a gap nobody knows what happened.
                if pair.0.endMs == pair.1.startMs {
                    RuleMark(x: .value("", at(pair.0.endMs)), yStart: .value("", row(pair.0.phase)), yEnd: .value("", row(pair.1.phase))).foregroundStyle(ground.outline).lineStyle(StrokeStyle(lineWidth: 1.5))
                }
            }
            ForEach(Array(spans.enumerated()), id: \.offset) { index, one in
                // First the colour of the page, so that no line shows through the softer ones.
                block(one, end).foregroundStyle(ground.field)
                block(one, end).foregroundStyle(index == shown ? ground.pop : ground.mark.opacity(strength(one.phase)))
            }
        }
        .chartXScale(domain: 0...max(end, 1))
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
        .chartXSelection(value: $touched)
        .onChange(of: touched) { _, x in
            guard let x else { return }
            let near = spans.indices.min { distance(spans[$0], x) < distance(spans[$1], x) }
            guard let near, near != picked else { return }
            picked = near
            Feel.tick()
        }
        .animation(still ? nil : .settle, value: picked)
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .frame(height: 220)
    }

    private func block(_ one: PhaseSpan, _ end: Double) -> some ChartContent {
        RectangleMark(xStart: .value("", at(one.startMs)), xEnd: .value("", max(at(one.endMs), at(one.startMs) + end / 160)), yStart: .value("", row(one.phase) - 0.3), yEnd: .value("", row(one.phase) + 0.3))
            .cornerRadius(5)
    }

    private func distance(_ span: PhaseSpan, _ x: Double) -> Double { max(at(span.startMs) - x, x - at(span.endMs), 0) }

    /// Whole hours on the clock, every second one of them, or every third in a long night.
    private var hours: [Double] {
        let first = Double((60 - app.core.store.now.minuteOfDay(epochMs: report.night.startMs) % 60) % 60)
        let end = at(report.night.endMs)
        let every = end > 600 ? 180.0 : 120.0
        return stride(from: first < 25 ? first + 60 : first, through: end - 20, by: every).map { $0 }
    }
}
