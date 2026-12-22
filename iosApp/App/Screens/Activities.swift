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
    @State private var list: [CadansCore.Activity]?
    @State private var adding = false
    @State private var deleting: CadansCore.Activity?

    var body: some View {
        let t = app.t
        let name = deleting.map { t.name(value: $0.type) } ?? ""
        Page(title: t[.activities]) {
            if let list {
                if list.isEmpty { EmptyNote(text: t[.activitiesEmpty], action: t[.addActivity]) { adding = true } }
                ForEach(list, id: \.id) { activity in
                    HStack(spacing: 0) {
                        Entry(title: t.name(value: activity.type), note: facts(activity), symbol: activity.type.symbol, tint: Palette.move)
                        IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.name(value: activity.type))", tint: Palette.quiet) { deleting = activity }
                    }
                }
            }
        }
        .toolbar { Button(t[.addActivity], systemImage: "plus") { adding = true } }
        .reads($list) { $0.health.activities(from: $0.today.shifted(-365), to: $0.today) }
        .sheet(isPresented: $adding) { ActivitySheet() }
        .confirm("\(t[.delete_]): \(name)", t[.discardWorkoutBody], action: t[.delete_], shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }) {
            if let id = deleting?.id { app.core.health.deleteActivity(id: id) }
        }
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

private struct ActivitySheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var types: [ActivityType] = []
    @State private var type = ActivityType.running
    @State private var start = Date.now
    @State private var minutes = ""
    @State private var distance = ""
    @State private var effort = 5
    @State private var note = ""

    private var length: Int? { Int(minutes).flatMap { (1...1440).contains($0) ? $0 : nil } }
    private var metres: Double? { app.t.parse(text: distance).map { $0.doubleValue * 1000 } }
    private var farOk: Bool { (metres ?? 0) <= 1_000_000 }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.addActivity], action: t[.save], enabled: length != nil && farOk, onAction: save) {
            Form {
                Section { Choices(items: types, isOn: { $0 == type }, name: { t.name(value: $0) }) { type = $0 } }
                numbers
                Section(t[.howHard]) { EffortSlider(value: $effort) }
                TextField(optional(.noteLabel), text: $note, axis: .vertical)
            }
            .scrollDismissesKeyboard(.interactively)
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
        _ = app.core.health.addActivity(type: type, day: Day.from(start), startMs: start.ms, minutes: Int32(length), distanceM: far, effort: effort.boxed, note: note.trimmed)
        dismiss()
    }
}
