import CadansCore
import SwiftUI

/// The three things to ask about muscles: how tired they are, what they did, and what they can do today.
enum MuscleView: Hashable, CaseIterable {
    case recovery, done, today

    var name: T {
        switch self {
        case .recovery: .mapRecovery
        case .done: .mapDone
        case .today: .today
        }
    }
}

struct MusclesScreen: View {
    private struct Known {
        let states: [MuscleState]
        let today: TrainToday
        let volumes: [MuscleVolume]
        let active: Bool
        let none: Bool
    }

    @Environment(AppModel.self) private var app
    @State private var view: MuscleView
    @State private var weeks: Int32 = 1
    @State private var chosen: Muscle?
    @State private var data: Known?
    @State private var work: [MuscleWork]?

    init(start: MuscleView) { _view = State(initialValue: start) }

    var body: some View {
        let t = app.t
        Page(title: t[.muscleMap]) {
            Segments(items: MuscleView.allCases, selected: view, name: { t[$0.name] }) { view = $0 }
            if let data, let work {
                switch view {
                case .recovery: Recovery(states: data.states, chosen: chosen, onPick: pick)
                case .done: done(data, work)
                case .today: MusclesToday(states: data.states, advice: data.today, active: data.active, none: data.none)
                }
            }
        }
        .reads($data) { core in
            try Known(
                states: core.training.muscles(), today: core.muscles.today(), volumes: core.training.muscleVolume(until: core.today),
                active: core.training.activeWorkout() != nil, none: core.training.routines().isEmpty
            )
        }
        .reads($work, key: weeks) { [weeks] in try $0.muscles.work(from: $0.muscles.since(weeks: weeks), to: $0.today) }
    }

    private func pick(_ muscle: Muscle) { chosen = chosen == muscle ? nil : muscle }

    @ViewBuilder
    private func done(_ data: Known, _ work: [MuscleWork]) -> some View {
        let t = app.t
        Segments(items: [Int32(1), 4], selected: weeks, name: { t[$0 == 1 ? .mapDays : .mapWeeks] }) { weeks = $0 }.padding(.top, 8)
        WorkMap(work: work, chosen: chosen, onPick: pick)
        WorkRows(work: work, chosen: chosen, onPick: pick)
        if weeks == 1 {
            let range = VolumeGuide.shared.range(experience: app.core.profiles.profile()?.experience ?? .beginner)
            Block(title: t[.muscleVolumeTitle]) {
                Quiet(t.with(key: .muscleVolumeBody, first: range.first, second: range.last)).padding(.bottom, 12)
                Rows(data.volumes.sorted { $0.sets > $1.sets }, id: \.muscle) { volume in
                    RangeBar(
                        label: t.name(value: volume.muscle), value: volume.sets, range: Double(range.first)...Double(range.last),
                        amount: t.with(key: .setCount, first: t.number(value: volume.sets, decimals: 1)), verdict: t.name(value: volume.verdict)
                    )
                }
            }
        }
    }
}

/// The two bodies with their names below them, not wider than is nice.
struct Mapped<Map: View>: View {
    @ViewBuilder let map: Map

    var body: some View {
        VStack(spacing: 8) {
            map.frame(maxWidth: 520).frame(maxWidth: .infinity)
            Sides().frame(maxWidth: 520).frame(maxWidth: .infinity)
        }
        .padding(.top, 8)
    }
}

private struct Recovery: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let states: [MuscleState]
    let chosen: Muscle?
    let onPick: (Muscle) -> Void

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 14) {
            Mapped { TiredBodies(states: states, chosen: chosen, onPick: onPick) }
            TiredLegend()
            Panel {
                if let state = states.first(where: { $0.muscle == chosen }) {
                    Text("\(t.name(value: state.muscle)): \(t.name(value: state.readiness).lowercasedFirst)").look(.name)
                    Quiet(t.about(state: state))
                } else { Text(t[.bodyTap]).fixedSize(horizontal: false, vertical: true) }
            }
        }
        .padding(.bottom, 8)
        Rows(states.sorted { $0.tired > $1.tired }, id: \.muscle) { state in
            MuscleRow(name: t.name(value: state.muscle), note: "\(t.name(value: state.readiness)) · \(t.about(state: state))", color: ground.of(state.readiness), on: state.muscle == chosen) { onPick(state.muscle) }
        }
        Quiet(t[.bodyHow]).padding(.vertical, 16)
    }
}

/// The map with how much every muscle did, and everything about the one that was touched.
struct WorkMap: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let work: [MuscleWork]
    let chosen: Muscle?
    let onPick: (Muscle) -> Void

    var body: some View {
        let by = Dictionary(work.map { ($0.muscle, $0.level) }, uniquingKeysWith: { first, _ in first })
        VStack(alignment: .leading, spacing: 14) {
            Mapped { Bodies(color: { ground.of(by[$0]) }, chosen: chosen.map { [$0] } ?? [], onPick: onPick) }
            WorkLegend()
            Panel { told }
        }
        .padding(.bottom, 8)
    }

    @ViewBuilder
    private var told: some View {
        let t = app.t
        if work.isEmpty { Text(t[.mapNone]).fixedSize(horizontal: false, vertical: true) } else if let chosen {
            if let mine = work.first(where: { $0.muscle == chosen }) {
                Text("\(t.name(value: chosen)): \(t.name(value: mine.level).lowercasedFirst)").look(.name)
                Quiet(t.about(work: mine))
                ForEach(Array(mine.parts.enumerated()), id: \.offset) { _, part in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(t.name(part: part)).look(.label)
                        if !mine.pointed { Quiet(t.about(exercise: part)) }
                    }
                    .padding(.top, 8)
                }
            } else { Text(t.with(key: .mapRested, first: t.name(value: chosen))).look(.name) }
        } else { Text(t[.mapTap]).fixedSize(horizontal: false, vertical: true) }
    }
}

/// The same in words, one row for each muscle that worked.
struct WorkRows: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let work: [MuscleWork]
    let chosen: Muscle?
    let onPick: (Muscle) -> Void

    var body: some View {
        let t = app.t
        Rows(work, id: \.muscle) { mine in
            MuscleRow(name: t.name(value: mine.muscle), note: "\(t.name(value: mine.level)) · \(t.about(work: mine))", color: ground.of(mine.level), on: mine.muscle == chosen) { onPick(mine.muscle) }
        }
    }
}

/// Which muscles are ready, and which routine fits them.
private struct MusclesToday: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let states: [MuscleState]
    let advice: TrainToday
    let active: Bool
    let none: Bool

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            Headline(advice.title, .headline)
            ForEach(advice.lines, id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) }
            if active { Go(t[.resumeWorkout]) { app.workoutOpen = true }.padding(.top, 10) } else if let routine = advice.routine {
                Go("\(t[.startWorkout]): \(routine.name)") { begin(routine) }.padding(.top, 10)
            }
        }
        .padding(.vertical, 12)
        VStack(alignment: .leading, spacing: 14) {
            Mapped { TiredBodies(states: states) }
            TiredLegend()
            Panel {
                if advice.tired.isEmpty { Text(t[.trainNoneTired]).fixedSize(horizontal: false, vertical: true) } else {
                    let ready = advice.ready.map { t.name(value: $0) }.joined(separator: ", ")
                    Text(t[.trainReady]).look(.name)
                    Quiet(ready.isEmpty ? "–" : ready)
                    Text(t[.trainRest]).look(.name).padding(.top, 10)
                    Quiet(advice.tired.map { t.name(value: $0.muscle) }.joined(separator: ", "))
                }
            }
        }
        if none { EmptyNote(text: t[.noRoutinesBody], action: t[.makePlan]) { router.open(.plan) }.padding(.top, 14) }
        if !advice.others.isEmpty {
            Heading(title: t[.trainOthers])
            Rows(advice.others, id: \.routine.id) { fit in
                HStack(spacing: 12) {
                    Leads(.routine(fit.routine.id), fit.routine.name, note: t.about(fit: fit), symbol: fit.ready ? "checkmark" : "bed.double.fill")
                    if !active { IconButton(symbol: "play.fill", label: "\(t[.startWorkout]): \(fit.routine.name)", strong: fit.ready) { begin(fit.routine) } }
                }
            }
        }
    }

    private func begin(_ routine: Routine) {
        if app.core.training.activeWorkout() == nil { _ = app.core.training.start(routine: routine, name: routine.name) }
        app.workoutOpen = true
    }
}
