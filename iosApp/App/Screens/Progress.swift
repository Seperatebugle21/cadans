import CadansCore
import SwiftUI

private enum Seen: Hashable, CaseIterable {
    case overview, records, charts

    var name: T {
        switch self {
        case .overview: .progressAll
        case .records: .records
        case .charts: .charts
        }
    }
}

private struct ProgressData {
    let notes: [ProgressNote]?
    let month: [ReportFigure]
    let weeks: [WeekTotal]
    let trends: [ExerciseTrend]
    let girths: [GirthLine]?
    let records: [RecordCard]
    let charted: [RecordCard]

    init(_ core: AppCore) throws {
        let book = core.progress
        let figures = try core.reports.report(period: .month, back: 0).figures
        notes = try book.isCoached() ? book.notes() : nil
        month = [ReportKind.workouts, .trainingtime, .workingsets, .liftedweight].compactMap { kind in figures.first { $0.kind == kind } }
        weeks = try core.training.weeks(count: 12)
        trends = try book.trends()
        girths = try book.showsBody() ? book.girths() : nil
        records = try book.records()
        charted = try book.charted()
    }
}

/// Everything about getting better in one place: what the coach sees, the records and the charts.
struct ProgressScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.dynamicTypeSize) private var size
    @State private var data: ProgressData?
    @State private var view = Seen.overview
    @State private var party = Party()
    @State private var all = false
    @State private var charted: String?
    @State private var picking = false
    @State private var picked: Exercise?
    @State private var filling: Exercise?

    var body: some View {
        let t = app.t
        Page(title: t[.progress]) {
            Segments(items: Seen.allCases, selected: view, name: { t[$0.name] }) { view = $0 }
            if let data {
                switch view {
                case .overview: overview(data)
                case .records:
                    Go(t[.liftAdd], symbol: "plus") { picking = true }.padding(.vertical, 12)
                    RecordGrid(cards: data.records)
                case .charts: charts(data)
                }
            }
        }
        .reads($data) { try ProgressData($0) }
        .celebrates(party)
        .rests(while: picking || filling != nil)
        // The second sheet has to wait until the first one is gone.
        .sheet(isPresented: $picking) {
            filling = picked
            picked = nil
        } content: { ExercisePicker(title: t[.liftWhich]) { picked = $0 } }
        .sheet(isPresented: Binding { filling != nil } set: { if !$0 { filling = nil } }) {
            if let exercise = filling {
                FillRecord(exercise: exercise) { record in
                    filling = nil
                    // What is not the best is still kept, and stands on the page of the exercise.
                    if let record { party.begin(app.t.cheer(card: record)) } else { router.open(.record(exercise.id)) }
                }
            }
        }
    }

    // MARK: Overview

    @ViewBuilder
    private func overview(_ data: ProgressData) -> some View {
        let t = app.t
        CoachNotes(notes: data.notes).painted(.night).padding(.top, 14)
        if !data.month.isEmpty {
            Block(title: t[.monthAgainst]) {
                Quiet(t[.monthAgainstBody]).padding(.bottom, 10)
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: size.isAccessibilitySize ? 1 : 2), spacing: 12) {
                    ForEach(data.month, id: \.kind) { MonthTile(figure: $0) }
                }
            }
        }
        if data.weeks.contains(where: { $0.workouts > 0 }) {
            Block(title: t[.workoutsPerWeek]) {
                SeriesChart(
                    title: t[.workoutsPerWeek],
                    points: data.weeks.enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element.weekStart), value: Double($0.element.workouts)) },
                    format: { t.number(value: $0, decimals: 0) }, bars: true
                )
            }
        }
        if !data.trends.isEmpty {
            Block(title: t[.trends]) {
                Quiet(t[.trendsBody])
                Rows(all ? data.trends : Array(data.trends.prefix(6)), id: \.exerciseId) { trend in
                    NavigationLink(value: Route.record(trend.exerciseId)) { TrendRow(trend: trend) }.pressable()
                }
                if !all, data.trends.count > 6 { Button(t[.all]) { all = true }.flush() }
            }
        }
        if let girths = data.girths {
            let known = girths.compactMap { line in line.latest.map { "\(t.name(value: line.spot)) \(t.cm(value: $0.cm))" } }.joined(separator: " · ")
            LeadPanel(title: t[.girths], note: known.isEmpty ? t[.girthNone] : known) { router.open(.girths) }.padding(.top, 24)
        }
    }

    // MARK: Charts

    @ViewBuilder
    private func charts(_ data: ProgressData) -> some View {
        let t = app.t
        if let shown = data.charted.first(where: { $0.exerciseId == charted }) ?? data.charted.first {
            // More than fit next to each other. The order says which ones somebody most likely wants.
            ScrollView(.horizontal) {
                HStack(spacing: 8) {
                    ForEach(data.charted.prefix(24), id: \.exerciseId) { card in Choice(name: card.name, on: card.exerciseId == shown.exerciseId) { charted = card.exerciseId } }
                }
                .padding(.horizontal, pageEdge)
            }
            .scrollIndicators(.hidden)
            .padding(.horizontal, -pageEdge)
            .padding(.vertical, 12)
            ExerciseLine(id: shown.exerciseId).id(shown.exerciseId)
            LeadPanel(title: shown.name, note: "\(t[.records]) · \(t[.recordAll])") { router.open(.record(shown.exerciseId)) }.padding(.top, 18)
        } else { Quiet(t[.chartsNone]).padding(.top, 12) }
    }
}

/// What the coach makes of it. Without permission it says so, and the rest of the page goes on.
private struct CoachNotes: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    let notes: [ProgressNote]?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 0) {
            Text(t[.tabCoach]).look(.title).accessibilityAddTraits(.isHeader).padding(.bottom, 4)
            if let notes {
                ForEach(Array(notes.enumerated()), id: \.offset) { index, note in
                    if index > 0 { RuleLine() }
                    if let route = route(note) { Button { router.open(route) } label: { row(note) }.pressable() } else { row(note) }
                }
            } else {
                Quiet(t[.progressOff]).padding(.bottom, 12)
                Button(t[.coachPermissions]) { router.open(.permissions) }.filled()
            }
        }
        .padding(.horizontal, 22).padding(.vertical, 18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
    }

    private func route(_ note: ProgressNote) -> Route? { note.exerciseId.map { .record($0) } ?? note.muscle.map { _ in .muscles(.done) } }

    private func symbol(_ kind: NoteKind) -> String {
        switch kind {
        case .better: "chart.line.uptrend.xyaxis"
        case .flat: "arrow.triangle.2.circlepath"
        case .behind: "figure.stand"
        case .often: "checkmark"
        case .seldom: "calendar"
        default: "lightbulb.fill"
        }
    }

    private func row(_ note: ProgressNote) -> some View {
        let good = note.kind == .better || note.kind == .often
        return HStack(alignment: .top, spacing: 14) {
            Image(systemName: symbol(note.kind)).font(.system(size: 17, weight: .bold)).foregroundStyle(good ? ground.onPop : ground.ink)
                .frame(width: 40, height: 40).background(good ? ground.pop : ground.panel, in: Circle()).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(note.title).look(.name).fixedSize(horizontal: false, vertical: true)
                Quiet(note.body)
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, 14)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

private struct MonthTile: View {
    @Environment(AppModel.self) private var app
    let figure: ReportFigure

    var body: some View {
        let t = app.t
        Panel {
            VStack(alignment: .leading, spacing: 4) {
                Text(t.name(value: figure.kind)).look(.label).lineLimit(2).minimumScaleFactor(0.7)
                Spacer(minLength: 4)
                Text(t.figure(kind: figure.kind, value: figure.value)).look(.small).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                if let before = figure.before { Quiet(t.with(key: .reportBefore, first: t.figure(kind: figure.kind, value: before.doubleValue))) }
            }
            .frame(maxHeight: .infinity, alignment: .topLeading)
        }
        .accessibilityElement(children: .combine)
    }
}

/// An exercise with its line of the last months and how much it changed.
private struct TrendRow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    let trend: ExerciseTrend

    var body: some View {
        let t = app.t
        let less = (trend.change?.doubleValue ?? 0) < -0.5
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(trend.name).look(.name).fixedSize(horizontal: false, vertical: true)
                Quiet(t.about(trend: trend))
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            if !size.isAccessibilitySize { Spark(values: trend.values.map(\.doubleValue), color: less ? ground.quiet : ground.mark).frame(width: 84, height: 40).accessibilityHidden(true) }
            Text(trend.change.map { t.change(percent: $0.doubleValue) } ?? "").look(.name).monospacedDigit().lineLimit(1).minimumScaleFactor(0.6).frame(width: 62, alignment: .trailing)
        }
        .padding(.vertical, 10)
        .frame(minHeight: 72)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// The line of one exercise, with the time to look back, what to see of it, and the records on it.
struct ExerciseLine: View {
    private struct Look: Hashable {
        let span: CadansCore.Span
        let measure: CadansCore.Measured?
    }

    @Environment(AppModel.self) private var app
    let id: String
    @State private var span = CadansCore.Span.quarter
    @State private var measure: CadansCore.Measured?
    @State private var chart: ExerciseChart?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 12) {
            Segments(items: CadansCore.Span.entries, selected: span, name: { t.name(value: $0) }) { span = $0 }
            if let chart {
                if chart.choices.count > 1 { Choices(items: chart.choices, isOn: { $0 == chart.measure }, name: { t.name(value: $0) }) { measure = $0 } }
                if chart.steps.isEmpty { Quiet(t[.chartNone]) } else {
                    line(chart)
                    if let change = t.change(chart: chart) { Text(change).look(.label) }
                }
            }
        }
        .reads($chart, key: Look(span: span, measure: measure)) { [span, measure] in try $0.progress.chart(exerciseId: id, span: span, measure: measure) }
    }

    private func line(_ chart: ExerciseChart) -> some View {
        let t = app.t
        let measure = chart.measure
        let points = chart.steps.map { step in
            Point(x: Double(step.day.toEpochDays()), label: t.date(day: step.day), value: step.value, marked: step.record, note: step.record ? t[.chartRecord] : nil)
        }
        return SeriesChart(
            title: "\(chart.name), \(t.name(value: measure))", points: points, format: { t.measured(measure: measure, value: $0) }, scale: measure.scale(),
            reference: chart.goal.map { Reference(value: $0.doubleValue, label: t.goal(chart: chart) ?? "") }
        )
    }
}

// MARK: Body measurements

/// How far it is around the waist, the arms and so on, with a line for each.
struct GirthsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var lines: [GirthLine]?
    @State private var spot: CadansCore.Spot?
    @State private var adding = false
    @State private var deleting: Girth?

    var body: some View {
        let t = app.t
        Page(title: t[.girths]) {
            Go(t[.girthAdd], symbol: "plus") { adding = true }
            if let lines {
                let known = lines.filter { !$0.marks.isEmpty }
                if let shown = known.first(where: { $0.spot == spot }) ?? known.first {
                    Choices(items: known.map(\.spot), isOn: { $0 == shown.spot }, name: { t.name(value: $0) }) { spot = $0 }.padding(.vertical, 18)
                    line(shown).id(shown.spot)
                    Heading(title: t[.recordAll])
                    Rows(shown.marks.reversed(), id: \.id) { mark in
                        HStack(spacing: 12) {
                            Line(label: t.cm(value: mark.cm), value: t.relative(day: mark.day))
                            IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.about(girth: mark))") { deleting = mark }
                        }
                    }
                } else { Quiet(t[.girthHow]).padding(.top, 18) }
            }
        }
        .reads($lines) { try $0.progress.girths() }
        .rests(while: adding)
        .sheet(isPresented: $adding) { MeasureSheet(lines: lines ?? []) { adding = false } }
        .confirm(
            "\(t[.delete_]): \(deleting.map { t.about(girth: $0) } ?? "")", t[.discardWorkoutBody], action: t[.delete_],
            shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }
        ) { if let id = deleting?.id { app.core.progress.deleteGirth(id: id) } }
    }

    @ViewBuilder
    private func line(_ shown: GirthLine) -> some View {
        let t = app.t
        SeriesChart(
            title: t.name(value: shown.spot), points: shown.marks.map { Point(x: Double($0.day.toEpochDays()), label: t.date(day: $0.day), value: $0.cm) },
            format: { t.cm(value: $0) }, scale: .tenths
        )
        if let change = shown.change?.doubleValue, abs(change) >= 0.05 { Text(t.about(girths: shown)).look(.label).padding(.top, 10) }
    }
}

private struct MeasureSheet: View {
    @Environment(AppModel.self) private var app
    let lines: [GirthLine]
    let onDone: () -> Void
    @State private var typed: [CadansCore.Spot: String] = [:]
    @State private var day = Date.now

    var body: some View {
        let t = app.t
        let book = app.core.progress
        let filled = typed.filter { !$0.value.trimmingCharacters(in: .whitespaces).isEmpty }.mapValues { t.parse(text: $0) }
        Drawer(detents: [.large]) {
            Headline(t[.girthAdd], .subhead)
            Quiet(t[.girthHow])
            ForEach(CadansCore.Spot.entries, id: \.self) { spot in
                let last = lines.first { $0.spot == spot }?.latest.map { t.cm(value: $0.cm) }
                let label = [t.name(value: spot), last].compactMap { $0 }.joined(separator: " · ")
                NumberField(label: label, text: Binding { typed[spot] ?? "" } set: { typed[spot] = $0 }, unit: "cm").framed()
            }
            DatePicker(t[.liftWhen], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
        } foot: {
            Go(t[.save], symbol: "checkmark") {
                for (spot, cm) in filled { if let cm { _ = book.measure(spot: spot, cm: cm.doubleValue, day: Day.from(day)) } }
                Feel.done()
                onDone()
            }
            .disabled(filled.isEmpty || !filled.values.allSatisfy { book.canMeasure(cm: $0) })
        }
        .onAppear { day = app.core.today.date }
    }
}
