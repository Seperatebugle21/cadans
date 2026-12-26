import CadansCore
import SwiftUI

extension ActivityType {
    var symbol: String {
        switch self {
        case .running: "figure.run"
        case .walking: "figure.walk"
        case .cycling, .mountainbiking: "figure.outdoor.cycle"
        case .swimming: "figure.pool.swim"
        case .calisthenics: "figure.gymnastics"
        case .teamsport: "soccerball"
        case .racket: "tennis.racket"
        case .yoga, .mobility: "figure.yoga"
        case .hiking: "figure.hiking"
        case .rowing: "figure.rower"
        case .gym: "dumbbell.fill"
        default: "timer"
        }
    }
}

struct ActivitiesScreen: View {
    @Environment(AppModel.self) private var app
    @State private var list: [Movement]?
    @State private var adding = false

    var body: some View {
        let t = app.t
        Page(title: t[.activities]) {
            if let list {
                if list.isEmpty { EmptyNote(text: t[.activitiesEmpty], action: t[.addActivity]) { adding = true } }
                Rows(list, id: \.id) { movement in
                    if let workout = movement.workout {
                        Leads(.workout(workout.id, justFinished: false), workout.name, note: t.facts(workout: workout), symbol: ActivityType.gym.symbol)
                    }
                    if let activity = movement.activity {
                        Leads(.activity(activity.id), t.name(value: activity.type), note: facts(activity), symbol: activity.type.symbol)
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.addActivity], systemImage: "plus") { adding = true } } }
        .reads($list) { try $0.movements(until: $0.today, days: 366) }
        .sheet(isPresented: $adding) { ActivitySheet() }
    }

    private func facts(_ activity: CadansCore.Activity) -> String {
        let t = app.t
        let metres = activity.distanceM?.doubleValue
        let energy = activity.energyKcal.map { activity.energyEstimated ? t.with(key: .energyEstimated, first: t.number(value: $0.doubleValue, decimals: 0)) : t.kcal(value: $0.doubleValue) }
        return [
            t.relative(day: activity.day), t.duration(minutes: activity.minutes), metres.map { t.distance(metres: $0) },
            metres.flatMap { t.pace(type: activity.type, metres: $0, minutes: activity.minutes) }, energy,
        ].compactMap { $0 }.joined(separator: " · ")
    }
}

/// Everything about one activity: the way, what the coach thinks of it, the figures, and how speed, height and heart went.
struct ActivityScreen: View {
    private struct Shown {
        let report: ActivityReport?
        let note: CoachNote?
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var data: Shown?
    /// Only as long as this page is open. A way tells where somebody lives, so the app keeps it nowhere.
    @State private var track: ActivityTrack?
    @State private var turn = 0

    var body: some View {
        let t = app.t
        Page(title: data?.report.map { t.name(value: $0.activity.type) } ?? t[.activities]) {
            if let data { if let report = data.report { page(report, data.note) } else { Quiet(t[.activitiesEmpty]) } }
        }
        .toolbar {
            if let activity = data?.report?.activity {
                ToolbarItem(placement: .topBarTrailing) { TrashButton(t.name(value: activity.type)) {
                    router.back()
                    app.core.health.deleteActivity(id: activity.id)
                } }
            }
        }
        .reads($data, key: turn) { [track] core in
            let report = try core.health.activity(id: id).map { try core.health.activityReport(activity: $0, track: track) }
            return try Shown(report: report, note: report.flatMap { try core.talk.activity(report: $0) })
        }
        .task { await look() }
    }

    private func look() async {
        guard HealthReader.available, let activity = try? app.core.health.activity(id: id), let found = await HealthReader().track(activity) else { return }
        track = found
        turn += 1
    }

    @ViewBuilder
    private func page(_ report: ActivityReport, _ note: CoachNote?) -> some View {
        let t = app.t
        let activity = report.activity
        VStack(alignment: .leading, spacing: 4) {
            Headline(t.headline(report: report))
            Quiet("\(t.relative(day: activity.day)) · \(t.time(epochMs: activity.startMs)) · \(t.name(value: activity.source))")
        }
        .padding(.bottom, 8)
        if report.route.count > 1 { RouteMap(route: report.route, label: "\(t[.mapOfWay]). \(t.name(value: activity.type))").padding(.vertical, 8) }
        if let note { CoachSays(note: note).padding(.vertical, 8) }
        VStack(spacing: 0) { Rows(Array(t.measures(report: report).enumerated()), id: \.offset) { _, fact in Line(label: (fact.first as String?) ?? "", value: (fact.second as String?) ?? "") } }
        if !activity.note.isEmpty { Block(title: t[.noteLabel]) { Text(activity.note).fixedSize(horizontal: false, vertical: true) } }
        if report.laps.count > 1 { Block(title: t[.lapsTitle]) { Laps(report: report) } }
        charts(report)
        if !report.zones.isEmpty { Block(title: t[.zonesTitle]) { zones(report) } }
        if activity.source == .healthkit, HealthReader.available { ReadMore(label: .trackRead, empty: track == nil, onRead: look) }
        if track == nil { Quiet(t[activity.source == .manual ? .trackManual : .trackNone]).padding(.vertical, 12) }
    }

    @ViewBuilder
    private func charts(_ report: ActivityReport) -> some View {
        let t = app.t
        let type = report.activity.type
        let way = report.along
        if way.contains(where: { $0.metresPerSecond != nil }) {
            Block(title: t[.speedTitle]) {
                SeriesChart(
                    title: t[.speedTitle], points: way.map { Point(x: $0.metres, label: t.distance(metres: $0.metres), value: $0.metresPerSecond?.doubleValue) },
                    format: { t.pace(type: type, metresPerSecond: $0) }, scale: .tenths, fromZero: false
                )
            }
        }
        if way.contains(where: { $0.altitudeM != nil }), (report.ascentM?.intValue ?? 0) >= 10 {
            Block(title: t[.heightTitle]) {
                SeriesChart(
                    title: t[.heightTitle], points: way.map { Point(x: $0.metres, label: t.distance(metres: $0.metres), value: $0.altitudeM?.doubleValue) },
                    format: { "\(t.number(value: $0, decimals: 0)) m" }, fromZero: false
                )
            }
        }
        if report.beats.count > 2 {
            Block(title: t[.heartTitle]) {
                SeriesChart(
                    title: t[.heartTitle], points: report.beats.map { Point(x: Double($0.atMs) / 60_000, label: t.time(epochMs: $0.atMs), value: $0.beats?.doubleValue) },
                    format: { t.vital(vital: .heartaverage, value: $0) }, fromZero: false
                )
            }
        }
    }

    @ViewBuilder
    private func zones(_ report: ActivityReport) -> some View {
        let t = app.t
        ForEach(report.zones.reversed(), id: \.number) { zone in
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(t.name(zone: zone))
                    Spacer(minLength: 12)
                    Text(t.percent(value: zone.share * 100)).monospacedDigit()
                }
                .look(.name)
                Meter(value: zone.share, goal: 1, label: "")
                Quiet(t.about(zone: zone))
            }
            .padding(.vertical, 8)
            .accessibilityElement(children: .combine)
        }
        Quiet(t[.zonesNote])
    }
}

/// Every kilometre as a bar: the longer, the faster. The fastest one stands out.
private struct Laps: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let report: ActivityReport

    var body: some View {
        let t = app.t
        let type = report.activity.type
        let fastest = report.laps.map(\.metresPerSecond).max() ?? 1
        // A short piece at the end is often a sprint, so it does not count as the fastest.
        let best = report.laps.filter(\.whole).max { $0.metresPerSecond < $1.metresPerSecond }?.number
        VStack(spacing: 6) {
            ForEach(report.laps, id: \.number) { lap in
                let on = lap.number == best
                HStack(spacing: 12) {
                    Text(t.name(lap: lap, report: report)).look(.note).frame(width: 64, alignment: .leading).lineLimit(1).minimumScaleFactor(0.6)
                    Alive(share: lap.metresPerSecond / fastest) { context, size, grown, share, _ in
                        let color = on ? ground.pop : ground.mark
                        context.fill(Path(roundedRect: CGRect(x: 0, y: 0, width: max(size.width * share * grown, size.height), height: size.height), cornerRadius: size.height / 2), with: .color(color))
                    }
                    .frame(height: 26)
                    VStack(alignment: .trailing, spacing: 0) {
                        Text(t.pace(type: type, metresPerSecond: lap.metresPerSecond)).look(.name).monospacedDigit()
                        let more = t.about(lap: lap)
                        if !more.isEmpty { Quiet(more) }
                    }
                    .frame(width: 128, alignment: .trailing)
                }
                .frame(minHeight: 44)
                .accessibilityElement(children: .combine)
            }
        }
    }
}

private struct ActivitySheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var types: [ActivityType] = []
    @State private var type = ActivityType.running
    @State private var start = Date.now
    @State private var minutes = ""
    @State private var distance = ""
    @State private var effort: Int?
    @State private var note = ""

    private var length: Int? { Int(minutes).flatMap { (1...1440).contains($0) ? $0 : nil } }
    private var metres: Double? { app.t.parse(text: distance).map { $0.doubleValue * 1000 } }
    private var farOk: Bool { (metres ?? 0) <= 1_000_000 }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.addActivity], action: t[.save], enabled: length != nil && farOk, onAction: save) {
            Fields {
                Section { Choices(items: types, isOn: { $0 == type }, name: { t.name(value: $0) }) { type = $0 } }
                numbers
                Part(t[.howHard]) { EffortBars(value: $effort) }
                Words(optional(.noteLabel), text: $note, axis: .vertical)
            }
        }
        .onAppear {
            guard types.isEmpty else { return }
            let favourites = app.core.profiles.profile()?.activities ?? []
            types = favourites + ActivityType.entries.filter { !favourites.contains($0) }
            type = favourites.first { $0 != .gym } ?? .running
            start = Date(ms: app.core.nowMs)
        }
    }

    private func optional(_ label: T) -> String { "\(app.t[label]) (\(app.t[.optional]))" }

    private var numbers: some View {
        let t = app.t
        let wrong: String? = t[.checkNumber]
        let timeOk = minutes.isEmpty || length != nil
        let latest = Date(ms: app.core.nowMs)
        return Section {
            NumberField(label: t[.duration], text: $minutes, unit: "min", whole: true, problem: timeOk ? nil : wrong)
            NumberField(label: optional(.distance), text: $distance, unit: "km", problem: farOk ? nil : wrong)
            DatePicker(t[.startTime], selection: $start, in: ...latest)
        }
    }

    private func save() {
        guard let length else { return }
        let far = metres.flatMap { $0 > 0 ? $0.boxed : nil }
        _ = app.core.health.addActivity(type: type, day: Day.from(start), startMs: start.ms, minutes: Int32(length), distanceM: far, effort: effort?.boxed, note: note.trimmed)
        dismiss()
    }
}
