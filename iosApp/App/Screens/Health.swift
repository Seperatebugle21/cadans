import CadansCore
import SwiftUI

private struct HealthData {
    let recovery: RecoveryEstimate?
    let scores: [Double]
    let night: SleepNight?
    let pulse: CadansCore.Measurement?
    let latest: [CadansCore.Measurement]
    let muscles: [MuscleState]
}

struct HealthScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var data: HealthData?
    @State private var adding = false

    var body: some View {
        let t = app.t
        Page(title: t[.tabHealth]) {
            if let data {
                NavigationLink(value: Route.recovery) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(t[.recoveryTitle]).look(.title)
                        if let estimate = data.recovery {
                            RecoveryHead(estimate: estimate)
                            if data.scores.count > 2 { Spark(values: data.scores).frame(height: 110).padding(.vertical, 16) }
                        } else { Quiet(t[.recoveryNone]).padding(.vertical, 8) }
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .pressable()
                Flow(spacing: 28) {
                    fact(data.night.map { t.duration(minutes: $0.asleepMinutes) } ?? "–", t[.sleepTitle], .sleep)
                    if let pulse = data.pulse { fact(t.metric(metric: pulse.metric, value: pulse.value), t.name(value: pulse.metric), .metric(pulse.metric)) }
                }
                .padding(.vertical, 8)
                NavigationLink(value: Route.muscles(.recovery)) { BodyCard(states: data.muscles) }.pressable()
                Leads(.checkIn(app.core.today), t[.howAreYou])
                Leads(.activities, t[.activities])
                Leads(.milestones, t.name(value: HomeCard.milestones))
                Leads(.links, t[.linksTitle])
                Leads(.week(0), t[.weekTitle])
                Leads(.report, t[.reportTitle])
            }
        } side: {
            if let data {
                HStack(alignment: .bottom) {
                    Heading(title: t[.measurements])
                    IconButton(symbol: "plus", label: t[.addMeasurement], strong: true) { adding = true }
                }
                if data.latest.isEmpty { EmptyNote(text: t[.nothingLoggedYet], action: t[.addMeasurement]) { adding = true } }
                Rows(data.latest, id: \.id) { item in
                    NavigationLink(value: Route.metric(item.metric)) {
                        Line(label: t.name(value: item.metric), value: t.metric(metric: item.metric, value: item.value), note: t.relative(day: item.day))
                    }
                    .pressable()
                }
            }
        }
        .reads($data) { core in
            let latest = try core.health.latest()
            let recoveries = try core.health.recoveries(until: core.today, days: 14)
            return try HealthData(
                recovery: recoveries.last.flatMap { $0.day == core.today ? $0 : nil },
                scores: recoveries.map { Double($0.score) },
                night: core.health.night(day: core.today), pulse: latest.first { $0.metric == .restingheartrate }, latest: latest,
                muscles: core.training.muscles()
            )
        }
        .sheet(isPresented: $adding) { MeasurementSheet(metric: nil) }
    }

    private func fact(_ value: String, _ name: String, _ route: Route) -> some View {
        NavigationLink(value: route) {
            VStack(alignment: .leading, spacing: 0) {
                Text(value).look(.medium).monospacedDigit()
                Quiet(name)
            }
            .frame(minHeight: 56).contentShape(Rectangle())
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(name)
            .accessibilityValue(value)
        }
        .pressable()
    }
}

private struct RecoveryHead: View {
    @Environment(AppModel.self) private var app
    let estimate: RecoveryEstimate

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Rolling("\(estimate.score)", .score)
                Quiet(t.outOfHundred(value: estimate.confidence))
            }
            Text(t.name(value: estimate.band)).look(.subhead)
        }
        .accessibilityElement(children: .combine)
    }
}

struct RecoveryScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var data: (estimate: RecoveryEstimate?, load: [LoadState])?

    var body: some View {
        let t = app.t
        Page(title: t[.recoveryTitle]) {
            if let data {
                if let estimate = data.estimate {
                    RecoveryHead(estimate: estimate)
                    Block(title: t[.recoveryHow]) { Quiet(t[.recoveryHowBody]) }
                    Rows(estimate.parts, id: \.factor) { part in self.part(part) }
                } else {
                    EmptyNote(text: t[.recoveryNone], action: t.name(value: HomeCard.checkin)) { router.open(.checkIn(app.core.today)) }
                }
                if data.load.contains(where: { $0.today > 0 }) { load(data.load) }
                Quiet(t[.notMedical]).padding(.vertical, 16)
            }
        }
        .reads($data) { try ($0.health.recovery(day: $0.today), $0.health.load(until: $0.today, days: 42)) }
    }

    private func part(_ part: RecoveryPart) -> some View {
        let t = app.t
        let share = t.with(key: .countsFor, first: t.percent(value: part.share * 100))
        return VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(t.name(value: part.factor)).look(.name)
                Spacer()
                Text(t.value(part: part)).look(.name).monospacedDigit()
            }
            Meter(value: Double(part.score), goal: 100, label: "")
            Quiet([t.usual(part: part), share, t[part.factor.measured ? .measured : .estimate]].compactMap { $0 }.joined(separator: " · "))
        }
        .padding(.vertical, 12)
        .accessibilityElement(children: .combine)
    }

    private func load(_ load: [LoadState]) -> some View {
        let t = app.t
        return Block(title: t[.loadTitle]) {
            Quiet(t[.loadBody])
            SeriesChart(
                title: t[.loadTitle], points: load.enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element.day), value: $0.element.fatigue) },
                format: { t.number(value: $0, decimals: 0) }, fromZero: true,
                reference: load.last.flatMap { $0.fitness > 0 ? Reference(value: $0.fitness, label: t[.loadUsual]) : nil }
            )
            .padding(.top, 10)
        }
    }
}

// MARK: Sleep

struct SleepScreen: View {
    private struct Shown {
        let nights: [SleepNight]
        let last: NightReport?
        let note: CoachNote?
        let average: Int32?
        let goal: Int32
    }

    @Environment(AppModel.self) private var app
    @State private var data: Shown?
    @State private var adding = false

    var body: some View {
        let t = app.t
        Page(title: t[.sleepTitle]) {
            if let data {
                if data.nights.isEmpty { EmptyNote(text: t[.sleepEmpty], action: t[.addNight]) { adding = true } } else {
                    if let last = data.last {
                        Block(title: t.nightOf(day: last.night.day)) {
                            NightHead(report: last)
                            if let note = data.note { CoachSays(note: note).padding(.vertical, 8) }
                            if !last.spans.isEmpty { PhaseChart(report: last).padding(.top, 14) }
                            Leads(.night(last.night.day), t[.nightOpen])
                        }
                    }
                    Heading(title: t.length(period: .day, count: 14))
                    chart(data)
                    Heading(title: t[.history])
                    Rows(data.nights.reversed(), id: \.id) { night in
                        NavigationLink(value: Route.night(night.day)) {
                            Line(
                                label: t.relative(day: night.day), value: t.duration(minutes: night.asleepMinutes),
                                note: "\(t.time(epochMs: night.startMs)) – \(t.time(epochMs: night.endMs)) · \(t.name(value: night.source))"
                            )
                        }
                        .pressable()
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.addNight], systemImage: "plus") { adding = true } } }
        .reads($data) { core in
            let nights = try core.health.nights(from: core.today.shifted(-13), to: core.today)
            let last = try nights.last.flatMap { try core.health.nightReport(day: $0.day) }
            return try Shown(nights: nights, last: last, note: last.flatMap { try core.talk.night(report: $0) }, average: core.health.sleepSummary(days: 7)?.averageMinutes, goal: core.health.sleepGoalMinutes())
        }
        .sheet(isPresented: $adding) { NightSheet() }
    }

    private func chart(_ data: Shown) -> some View {
        let t = app.t
        let today = app.core.today
        let hours = Dictionary(data.nights.map { ($0.day.iso, Double($0.asleepMinutes) / 60) }, uniquingKeysWith: { first, _ in first })
        let days = (0..<14).map { today.shifted($0 - 13) }
        return VStack(alignment: .leading, spacing: 8) {
            SeriesChart(
                title: t[.sleepTitle], points: days.enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element), value: hours[$0.element.iso]) },
                format: { t.duration(minutes: Int32(($0 * 60).rounded())) }, scale: .hours, bars: true,
                reference: Reference(value: Double(data.goal) / 60, label: t.with(key: .goalValue, first: t.duration(minutes: data.goal)))
            )
            if let average = data.average { Line(label: t[.sleepAverage], value: t.duration(minutes: average)) }
        }
        .padding(.vertical, 8)
    }
}

private struct NightSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var day = Date.now
    @State private var asleep = Date.at(minuteOfDay: 23 * 60)
    @State private var awake = Date.at(minuteOfDay: 7 * 60)

    private var minutes: Int { (awake.minuteOfDay - asleep.minuteOfDay + 1440) % 1440 }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.addNight], action: t[.save], enabled: (30...18 * 60).contains(minutes), onAction: save) {
            Fields {
                DatePicker(t[.dateLabel], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
                DatePicker(t[.fellAsleep], selection: $asleep, displayedComponents: .hourAndMinute)
                DatePicker(t[.wokeUp], selection: $awake, displayedComponents: .hourAndMinute)
                LabeledContent(t[.duration], value: t.duration(minutes: Int32(minutes)))
            }
        }
        .presentationDetents([.medium, .large])
        .onAppear { day = app.core.today.date }
    }

    private func save() {
        let woke = Day.from(day)
        // Falling asleep later than waking up means it was the evening before.
        let slept = asleep.minuteOfDay >= awake.minuteOfDay ? woke.shifted(-1) : woke
        let now = app.core.store.now
        _ = app.core.health.addNight(day: woke, startMs: now.at(day: slept, minuteOfDay: Int32(asleep.minuteOfDay)), endMs: now.at(day: woke, minuteOfDay: Int32(awake.minuteOfDay)))
        dismiss()
    }
}

// MARK: Measurements

/// Without a metric the user chooses what to enter.
private struct MeasurementSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let metric: Metric?
    @State private var kind = Metric.weight
    @State private var text = ""
    @State private var day = Date.now

    private var value: Double? {
        guard let value = app.t.parse(text: text)?.doubleValue, app.core.health.isSensible(metric: kind, value: value) else { return nil }
        return value
    }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.addMeasurement], action: t[.save], enabled: value != nil, onAction: save) {
            Fields {
                if metric == nil {
                    OneOf(title: t[.measurements], value: $kind, options: Metric.entries.map { (value: $0, name: t.name(value: $0)) })
                }
                NumberField(label: t.name(value: kind), text: $text, unit: kind.unit == "count" ? nil : kind.unit, problem: text.isEmpty || value != nil ? nil : t[.checkNumber])
                DatePicker(t[.dateLabel], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
            }
        }
        .presentationDetents([.medium, .large])
        .onAppear {
            kind = metric ?? kind
            day = app.core.today.date
        }
    }

    private func save() {
        guard let value else { return }
        _ = app.core.health.add(metric: kind, value: value, day: Day.from(day))
        dismiss()
    }
}

struct MetricScreen: View {
    private enum Span: Int, CaseIterable {
        case month = 30, quarter = 91, year = 365, all = 36_500
        var label: T {
            switch self {
            case .month: .month
            case .quarter: .threeMonths
            case .year: .year
            case .all: .allTime
            }
        }
    }

    @Environment(AppModel.self) private var app
    let metric: Metric
    @State private var span = Span.quarter
    @State private var data: (days: [DayValue], entries: [CadansCore.Measurement])?
    @State private var adding = false
    /// Years of steps are thousands of rows, so they come in parts.

    var body: some View {
        let t = app.t
        Page(title: t.name(value: metric)) {
            Segments(items: Span.allCases, selected: span, name: { t[$0.label] }) { span = $0 }
            if let data {
                if data.days.isEmpty { EmptyNote(text: t[.nothingLoggedYet], action: t[.addMeasurement]) { adding = true } } else {
                    chart(data.days).padding(.vertical, 12)
                    Heading(title: t[.history])
                    Rows(data.entries, id: \.id) { item in
                        let amount = t.metric(metric: metric, value: item.value)
                        HStack(spacing: 12) {
                            Line(label: amount, value: t.relative(day: item.day), note: t.name(value: item.source))
                            if item.source == .manual {
                                TrashButton(amount) { app.core.health.delete(measurementId: item.id) }
                            }
                        }
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.addMeasurement], systemImage: "plus") { adding = true } } }
        .reads($data, key: span) { core in
            let from = core.today.shifted(1 - span.rawValue)
            return try (core.health.daily(metric: metric, from: from, to: core.today), Array(core.health.entries(metric: metric, from: from, to: core.today).reversed()))
        }
        .sheet(isPresented: $adding) { MeasurementSheet(metric: metric) }
    }

    private func chart(_ days: [DayValue]) -> some View {
        let t = app.t
        let total = [Metric.steps, .activeminutes, .activeenergy].contains(metric)
        return SeriesChart(
            title: t.name(value: metric), points: days.map { Point(x: Double($0.day.toEpochDays()), label: t.date(day: $0.day), value: $0.value) },
            format: { t.metric(metric: metric, value: $0) }, scale: ChartScale.companion.of(metric: metric), fromZero: total
        )
    }
}

// MARK: Links and check-in

/// What goes together over the past year, and what was compared without showing anything.
struct LinksScreen: View {
    @Environment(AppModel.self) private var app
    @State private var all: [Comparison]?

    var body: some View {
        let t = app.t
        Page(title: t[.linksTitle]) {
            if let all {
                let found = all.compactMap(\.pattern)
                let others = all.filter { $0.pattern == nil }
                Quiet(t[found.isEmpty ? .linksEmpty : .linksNote]).padding(.bottom, 4)
                VStack(spacing: 14) { ForEach(found, id: \.kind) { PatternCard(pattern: $0) } }.padding(.vertical, found.isEmpty ? 0 : 10)
                if !others.isEmpty {
                    Heading(title: t[.patternOthers])
                    Rows(others, id: \.kind) { Line(label: t.name(value: $0.kind), value: "", note: t.state(comparison: $0)) }
                }
            }
        }
        .reads($all) { try $0.patterns.comparisons() }
    }
}

/// A pattern in one sentence, with the two averages it comes from.
private struct PatternCard: View {
    @Environment(AppModel.self) private var app
    let pattern: CadansCore.Pattern

    var body: some View {
        let t = app.t
        Slab(hue: hue) {
            Text(t.name(value: pattern.kind)).look(.name)
            Headline(t.title(pattern: pattern), .small)
            HStack(alignment: .top, spacing: 16) {
                ForEach([false, true], id: \.self) { high in
                    VStack(alignment: .leading, spacing: 4) {
                        Headline(t.value(pattern: pattern, high: high), .headline)
                        Text(t.side(pattern: pattern, high: high)).look(.name)
                        Quiet(t.with(key: .patternDays, first: high ? pattern.highDays : pattern.lowDays))
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(.vertical, 6)
            Quiet(t.measured(kind: pattern.kind))
            Quiet(t.with(key: .linkStrength, first: t.name(value: pattern.link.strength), second: pattern.link.days))
        }
    }

    private var hue: Hue {
        switch pattern.kind {
        case .sleepandenergy: .friends
        case .sleepandfood: .food
        case .trainingandsleep: .sky
        default: .training
        }
    }
}

struct CheckInScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let day: Day
    @State private var answers: [Int?] = [nil, nil, nil, nil]
    @State private var note = ""
    @State private var loaded = false

    private let questions: [(title: T, low: T, high: T)] = [
        (.checkInEnergy, .checkInEnergyLow, .checkInEnergyHigh), (.checkInMood, .checkInMoodLow, .checkInMoodHigh),
        (.checkInFreshness, .checkInFreshnessLow, .checkInFreshnessHigh), (.checkInCalm, .checkInCalmLow, .checkInCalmHigh),
    ]

    var body: some View {
        let t = app.t
        Page(title: t[.howAreYou]) {
            ForEach(questions.indices, id: \.self) { index in
                let question = questions[index]
                FiveSteps(title: t[question.title], low: t[question.low], high: t[question.high], value: $answers[index])
            }
            Words("\(t[.noteLabel]) (\(t[.optional]))", text: $note, axis: .vertical).framed().padding(.vertical, 12)
            Go(t[.save], symbol: "checkmark") {
                let boxed = answers.map { $0?.boxed }
                app.core.health.saveCheckIn(day: day, energy: boxed[0], mood: boxed[1], freshness: boxed[2], calm: boxed[3], note: note.trimmed)
                Feel.done()
                dismiss()
            }
            .disabled(answers.allSatisfy { $0 == nil })
        }
        .onAppear {
            guard !loaded else { return }
            loaded = true
            guard let old = try? app.core.health.checkIn(day: day) else { return }
            answers = [old.energy, old.mood, old.freshness, old.calm].map { $0?.intValue }
            note = old.note
        }
    }
}

/// Five steps that grow like the strokes of the logo. Tapping the chosen one clears the answer.
private struct FiveSteps: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let title: String
    let low: String
    let high: String
    @Binding var value: Int?

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).look(.title).accessibilityAddTraits(.isHeader)
            HStack(alignment: .bottom, spacing: 8) {
                ForEach(1..<6) { step in
                    let on = step <= (value ?? 0)
                    Button {
                        value = value == step ? nil : step
                        Feel.tick()
                    } label: {
                        RoundedRectangle(cornerRadius: 24, style: .continuous).fill(on ? ground.action : ground.panel)
                            .frame(height: (28 + CGFloat(step) * 12) * (value == step ? 1.14 : 1))
                            .frame(maxWidth: .infinity).frame(height: 104, alignment: .bottom).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(app.t.with(key: .answerOf, first: title, second: step))
                    .accessibilityAddTraits(value == step ? .isSelected : [])
                }
            }
            .animation(still ? nil : .bounce, value: value)
            HStack {
                Quiet(low)
                Spacer()
                Quiet(high)
            }
        }
        .padding(.vertical, 14)
    }
}
