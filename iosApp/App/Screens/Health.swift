import CadansCore
import SwiftUI

private struct HealthData {
    let recovery: RecoveryEstimate?
    let night: SleepNight?
    let latest: [CadansCore.Measurement]
}

struct HealthScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var data: HealthData?
    @State private var adding = false

    var body: some View {
        let t = app.t
        Page(title: t[.tabHealth], large: true) {
            if let data {
                NavigationLink(value: Route.recovery) {
                    Block(title: t[.recoveryTitle], symbol: "waveform.path.ecg", tint: Palette.recover) {
                        if let estimate = data.recovery { RecoveryHead(estimate: estimate) } else { Quiet(t[.recoveryNone]) }
                    }
                }
                NavigationLink(value: Route.sleep) {
                    Block(title: t[.sleepTitle], symbol: "moon.zzz.fill", tint: Palette.recover) {
                        if let night = data.night { Text(t.duration(minutes: night.asleepMinutes)).font(.figureMedium) } else { Quiet(t[.sleepEmpty]) }
                    }
                }
                NavigationLink(value: Route.checkIn(app.core.today)) { Entry(title: t.name(value: HomeCard.checkin), symbol: "face.smiling", tint: Palette.recover) }
                NavigationLink(value: Route.activities) { Entry(title: t[.activities], symbol: "figure.run", tint: Palette.move) }
                NavigationLink(value: Route.milestones) { Entry(title: t.name(value: HomeCard.milestones), symbol: "flag.fill", tint: Palette.move) }
                NavigationLink(value: Route.links) { Entry(title: t[.linksTitle], symbol: "link") }
                NavigationLink(value: Route.report) { Entry(title: t[.reportTitle], symbol: "calendar") }
            }
        } side: {
            if let data {
                HStack {
                    Heading(title: t[.measurements], symbol: "scalemass.fill", tint: Palette.move)
                    IconButton(symbol: "plus", label: t[.addMeasurement]) { adding = true }
                }
                .padding(.top, 14)
                .listRowSeparator(.hidden)
                if data.latest.isEmpty { EmptyNote(text: t[.nothingLoggedYet], action: t[.addMeasurement]) { adding = true } }
                ForEach(data.latest, id: \.id) { item in
                    NavigationLink(value: Route.metric(item.metric)) {
                        Line(label: t.name(value: item.metric), value: t.metric(metric: item.metric, value: item.value), note: t.relative(day: item.day))
                    }
                }
            }
        }
        .reads($data) { core in
            HealthData(recovery: core.health.recovery(day: core.today), night: core.health.night(day: core.today), latest: Metric.entries.compactMap { core.health.latest(metric: $0) })
        }
        .sheet(isPresented: $adding) { MeasurementSheet(metric: nil) }
    }
}

private struct RecoveryHead: View {
    @Environment(AppModel.self) private var app
    let estimate: RecoveryEstimate

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text("\(estimate.score)").font(.figureLarge)
                Quiet(t.outOfHundred(value: estimate.confidence))
            }
            Meter(value: Double(estimate.score), goal: 100, color: Palette.recover, label: "")
            Text(t.name(value: estimate.band)).font(.headline)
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
                    RecoveryHead(estimate: estimate).padding(.vertical, 8).listRowSeparator(.hidden)
                    Block(title: t[.recoveryHow]) { Quiet(t[.recoveryHowBody]) }
                    ForEach(estimate.parts, id: \.factor) { part in self.part(part) }
                } else {
                    EmptyNote(text: t[.recoveryNone], action: t.name(value: HomeCard.checkin)) { router.open(.checkIn(app.core.today)) }
                }
                if data.load.contains(where: { $0.today > 0 }) { load(data.load) }
                Quiet(t[.notMedical]).padding(.vertical, 16).listRowSeparator(.hidden)
            }
        }
        .reads($data) { ($0.health.recovery(day: $0.today), $0.health.load(until: $0.today, days: 42)) }
    }

    private func part(_ part: RecoveryPart) -> some View {
        let t = app.t
        let share = t.with(key: .countsFor, first: t.percent(value: part.share * 100))
        return VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(t.name(value: part.factor)).font(.headline)
                Spacer()
                Text(t.value(part: part)).monospacedDigit()
            }
            Meter(value: Double(part.score), goal: 100, color: Palette.recover, label: "")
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
                color: Palette.train, format: { t.number(value: $0, decimals: 0) }, fromZero: true,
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
                    chart(data)
                    if let night = data.nights.last(where: { $0.deepMinutes != nil || $0.remMinutes != nil }) { stages(night) }
                    Heading(title: t[.history]).padding(.top, 14).listRowSeparator(.hidden)
                    ForEach(data.nights.reversed(), id: \.id) { night in
                        Line(
                            label: t.relative(day: night.day), value: t.duration(minutes: night.asleepMinutes),
                            note: "\(t.time(epochMs: night.startMs)) – \(t.time(epochMs: night.endMs)) · \(t.name(value: night.source))"
                        )
                    }
                }
            }
        }
        .toolbar { Button(t[.addNight], systemImage: "plus") { adding = true } }
        .reads($data) { core in
            Shown(nights: core.health.nights(from: core.today.shifted(-13), to: core.today), average: core.health.sleepSummary(days: 7)?.averageMinutes, goal: core.health.sleepGoalMinutes())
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
                color: Palette.recover, format: { t.duration(minutes: Int32(($0 * 60).rounded())) }, bars: true,
                reference: Reference(value: Double(data.goal) / 60, label: t.with(key: .goalValue, first: t.duration(minutes: data.goal)))
            )
            if let average = data.average { Line(label: t[.sleepAverage], value: t.duration(minutes: average)) }
        }
        .padding(.vertical, 8)
        .listRowSeparator(.hidden)
    }

    private func stages(_ night: SleepNight) -> some View {
        let t = app.t
        let parts: [(T, KotlinInt?)] = [(.stageDeep, night.deepMinutes), (.stageRem, night.remMinutes), (.stageLight, night.lightMinutes), (.stageAwake, night.awakeMinutes)]
        return Block(title: t.relative(day: night.day)) {
            ForEach(parts, id: \.0) { label, minutes in
                if let minutes { Line(label: t[label], value: t.duration(minutes: minutes.int32Value)) }
            }
            Quiet(t[.stagesNote])
        }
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
            Form {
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
            Form {
                if metric == nil {
                    Picker(t[.measurements], selection: $kind) { ForEach(Metric.entries, id: \.self) { Text(t.name(value: $0)).tag($0) } }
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

    var body: some View {
        let t = app.t
        Page(title: t.name(value: metric)) {
            Picker(t.name(value: metric), selection: $span) { ForEach(Span.allCases, id: \.self) { Text(t[$0.label]).tag($0) } }
                .pickerStyle(.segmented).labelsHidden().padding(.vertical, 10).listRowSeparator(.hidden)
            if let data {
                if data.days.isEmpty { EmptyNote(text: t[.nothingLoggedYet], action: t[.addMeasurement]) { adding = true } } else {
                    chart(data.days).padding(.vertical, 8).listRowSeparator(.hidden)
                    Heading(title: t[.history]).padding(.top, 14).listRowSeparator(.hidden)
                    ForEach(data.entries, id: \.id) { item in
                        let amount = t.metric(metric: metric, value: item.value)
                        HStack(spacing: 0) {
                            Line(label: amount, value: t.relative(day: item.day), note: t.name(value: item.source))
                            if item.source == .manual {
                                IconButton(symbol: "trash", label: "\(t[.delete_]): \(amount)", tint: Palette.quiet) { app.core.health.delete(measurementId: item.id) }
                            }
                        }
                    }
                }
            }
        }
        .toolbar { Button(t[.addMeasurement], systemImage: "plus") { adding = true } }
        .reads($data, key: span) { core in
            let from = core.today.shifted(1 - span.rawValue)
            return (core.health.daily(metric: metric, from: from, to: core.today), Array(core.health.entries(metric: metric, from: from, to: core.today).reversed().prefix(30)))
        }
        .sheet(isPresented: $adding) { MeasurementSheet(metric: metric) }
    }

    private func chart(_ days: [DayValue]) -> some View {
        let t = app.t
        let total = [Metric.steps, .activeminutes, .activeenergy].contains(metric)
        let heart = [Metric.restingheartrate, .heartratevariability].contains(metric)
        return SeriesChart(
            title: t.name(value: metric), points: days.map { Point(x: Double($0.day.toEpochDays()), label: t.date(day: $0.day), value: $0.value) },
            color: heart ? Palette.recover : Palette.move, format: { t.metric(metric: metric, value: $0) }, fromZero: total
        )
    }
}

// MARK: Links and check-in

struct LinksScreen: View {
    private struct Found: Identifiable {
        let title: T
        let link: CadansCore.Link
        var id: T { title }
    }

    @Environment(AppModel.self) private var app
    @State private var links: [Found]?

    var body: some View {
        let t = app.t
        Page(title: t[.linksTitle]) {
            if let links {
                if links.isEmpty { Quiet(t[.linksEmpty]).padding(.vertical, 12).listRowSeparator(.hidden) }
                ForEach(links) { found in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(t[found.title]).font(.headline)
                        Text(t[found.link.positive ? .linkUp : .linkDown])
                        Quiet(t.with(key: .linkStrength, first: t.name(value: found.link.strength), second: found.link.days))
                    }
                    .padding(.vertical, 12)
                    .accessibilityElement(children: .combine)
                }
                if !links.isEmpty { Quiet(t[.linksNote]).padding(.vertical, 12).listRowSeparator(.hidden) }
            }
        }
        .reads($links) { core in
            [
                core.health.sleepAndEnergy().map { Found(title: .insightSleepAndEnergy, link: $0) },
                core.health.sleepAndTraining().map { Found(title: .insightSleepAndTraining, link: $0) },
            ].compactMap { $0 }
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
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                ForEach(questions.indices, id: \.self) { index in
                    let question = questions[index]
                    FiveSteps(title: t[question.title], low: t[question.low], high: t[question.high], value: $answers[index])
                }
                TextField("\(t[.noteLabel]) (\(t[.optional]))", text: $note, axis: .vertical).textFieldStyle(.roundedBorder)
                Button {
                    let boxed = answers.map { $0?.boxed }
                    app.core.health.saveCheckIn(day: day, energy: boxed[0], mood: boxed[1], freshness: boxed[2], calm: boxed[3], note: note.trimmed)
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                    dismiss()
                } label: { Text(t[.save]).frame(maxWidth: .infinity) }
                    .filled().controlSize(.large)
                    .disabled(answers.allSatisfy { $0 == nil })
            }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .frame(maxWidth: pageWidth)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Palette.paper.ignoresSafeArea())
        .navigationTitle(t[.howAreYou])
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            guard !loaded else { return }
            loaded = true
            guard let old = app.core.health.checkIn(day: day) else { return }
            answers = [old.energy, old.mood, old.freshness, old.calm].map { $0?.intValue }
            note = old.note
        }
    }
}

/// Five steps that grow like the strokes of the logo. Tapping the chosen one clears the answer.
private struct FiveSteps: View {
    @Environment(AppModel.self) private var app
    let title: String
    let low: String
    let high: String
    @Binding var value: Int?

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.headline).accessibilityAddTraits(.isHeader)
            HStack(alignment: .bottom, spacing: 8) {
                ForEach(1..<6) { step in
                    let on = step <= (value ?? 0)
                    Button {
                        value = value == step ? nil : step
                        UISelectionFeedbackGenerator().selectionChanged()
                    } label: {
                        RoundedRectangle(cornerRadius: 8).fill(on ? Palette.recover : Palette.rule)
                            .frame(height: 20 + CGFloat(step) * 8).frame(height: 60, alignment: .bottom).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(app.t.with(key: .answerOf, first: title, second: step))
                    .accessibilityAddTraits(value == step ? .isSelected : [])
                }
            }
            HStack {
                Quiet(low)
                Spacer()
                Quiet(high)
            }
        }
    }
}
